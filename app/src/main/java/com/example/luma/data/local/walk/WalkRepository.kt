package com.example.luma.data.local.walk

import android.os.SystemClock
import android.util.Log
import com.example.luma.data.local.auth.AuthRepository
import com.example.luma.data.local.LatLng
import com.example.luma.data.local.LocationRepository
import com.example.luma.data.local.Place
import com.example.luma.data.local.Route
import com.example.luma.data.local.UserLocation
import com.example.luma.data.local.auth.AuthState
import com.example.luma.data.local.distanceMeters
import com.example.luma.data.local.guardian.GuardedResult
import com.example.luma.data.local.guardian.Guardian
import com.example.luma.data.local.guardian.GuardiansRepository
import com.example.luma.data.local.guardian.GuardiansResult
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.GeoPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class WalkRepository(
    private val authRepository: AuthRepository,
    private val locationRepository: LocationRepository,
    private val guardiansRepository: GuardiansRepository,
    private val appScope: CoroutineScope,
    private val db: FirebaseFirestore
) {

    private val walks by lazy { db.collection("walks") }

    private val _activeWalk = MutableStateFlow<Walk?>(null)
    val activeWalk : StateFlow<Walk?> = _activeWalk.asStateFlow()

    val walkActive : StateFlow<Boolean> = activeWalk
        .map { it != null }
        .stateIn(
            scope = appScope,
            started = SharingStarted.Eagerly,
            initialValue = false
        )

    private var publishJob: Job? = null

    suspend fun recoverActiveWalk(){
        val me = authRepository.currentUser.value ?: return

        try {
            val walkRef = walks
                .whereEqualTo("walkerId", me.documentId)
                .limit(1)
                .get()
                .await()

            if(walkRef.documents.isNotEmpty()){
                val walkDocument = walkRef.documents[0]

                val walk = walkFromDocument(walkDocument)

                _activeWalk.value = walk
                startPublishing(walk.id)
            }
        }
        catch (e: FirebaseFirestoreException){

        }
    }

    suspend fun startWalk(destination: Place, route: Route, selectedGuardians: List<Guardian>): StartWalkResult {
        val me = authRepository.currentUser.value ?: return StartWalkResult.NotSignedIn
        if (walkActive.value) return StartWalkResult.AlreadyInProgress
        if (route.points.size < 2 ) return StartWalkResult.InvalidRoute

        return try{

            val guardiansId = guardiansRepository.getGuardiansIds(selectedGuardians)
            val walkRef = walks.document()

            walkRef.set(
                mapOf(
                    "walkerId" to me.documentId,
                    "walkerFullName" to "${me.name} ${me.lastName}",
                    "guardiansIds" to guardiansId,
                    "status" to "active",
                    "sosActive" to false,
                    "sosAt" to -1,
                    "destination" to mapOf(
                        "name" to destination.name,
                        "location" to GeoPoint(destination.latLng.latitude, destination.latLng.longitude)
                    ),
                    "distance" to route.distanceMeters,
                    "duration" to route.durationSeconds,
                    "startedAt" to FieldValue.serverTimestamp(),
                    "heartBeatAt" to FieldValue.serverTimestamp(),
                    "route" to mapOf(
                        "points" to route.points.map { point ->
                            GeoPoint(point.latitude, point.longitude)
                        },
                        "distanceMeters" to route.distanceMeters,
                        "durationSeconds" to route.durationSeconds
                    )
                )
            ).await()

            val walk = Walk(walkRef.id, destination, route, route.points[0])
            _activeWalk.value = walk
            startPublishing(walk.id)
            return StartWalkResult.Started(walk)
        }
        catch (e: FirebaseFirestoreException){
            StartWalkResult.Failed
        }
    }

    private fun startPublishing(walkId: String){
        publishJob?.cancel()

        publishJob = appScope.launch {
            var lastSentAt = 0L
            var lastSent: LatLng? = null

            locationRepository.locationUpdates().collect { location ->
                val now = SystemClock.elapsedRealtime()
                val elapsed = now - lastSentAt
                val moved = lastSent?.let { it.distanceMeters(location.latLng) >= 10.0 } ?: true

                if((elapsed >= 15_000 && moved) || elapsed >= 60_000){
                    lastSentAt = now
                    lastSent = location.latLng
                    walks.document(walkId).update(
                        mapOf(
                            "position" to GeoPoint(location.latLng.latitude, location.latLng.longitude),
                            "positionAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
        }
    }

    private fun stopPublishing(){
        publishJob?.cancel()
        publishJob = null
    }

    fun clearActiveWalk(){
        stopPublishing()
        _activeWalk.value = null
    }

    suspend fun finishWalk() : FinishWalkResult {
        val walk = _activeWalk.value ?: return FinishWalkResult.NoActiveWalk
        clearActiveWalk()

        return try {

            walks.document(walk.id).delete().await()
            FinishWalkResult.Success
        }
        catch (e: FirebaseFirestoreException){
            FinishWalkResult.Failed
        }
    }

    suspend fun cancelWalk() : CancelWalkResult {
        val walk = _activeWalk.value ?: return CancelWalkResult.NoActiveWalk
        clearActiveWalk()

        return try {

            walks.document(walk.id).delete().await()
            CancelWalkResult.Success
        }
        catch (e: FirebaseFirestoreException){
            CancelWalkResult.Failed
        }
    }

    suspend fun sendSos() : SosResult {
        val walk = _activeWalk.value ?: return SosResult.NoActiveWalk

        return try {

            val walkRef = walks.document(walk.id)
                .get()
                .await()

            if (walkRef.getBoolean("sosActive") == true) {
                return SosResult.AlreadySent
            }

            walks.document(walk.id)
                .update("sosActive", true,
                "sosAt", FieldValue.serverTimestamp())
                .await()

            SosResult.Success
        }
        catch (e: FirebaseFirestoreException){
            Log.e("SOS", e.message, e)
            SosResult.Failed
        }
    }

    fun sosWalksUpdates(): Flow<SosWalksUpdateResult> =
        authRepository.currentUser.flatMapLatest { me ->
            if(me == null) {
                flowOf(SosWalksUpdateResult.NotSignedIn)
            }
            else {
                callbackFlow<SosWalksUpdateResult> {
                    val registration = walks
                        .whereArrayContains("guardiansIds", me.documentId)
                        .whereEqualTo("sosActive", true)
                        .addSnapshotListener { snapshot, exception ->
                            if (exception != null || snapshot == null) {
                                trySend(SosWalksUpdateResult.Failed)
                                return@addSnapshotListener
                            }

                            val sosWalks = snapshot.documents.map { doc ->
                                SosWalk(
                                    doc.id,
                                    doc.getString("walkerId").orEmpty()
                                )
                            }

                            trySend(SosWalksUpdateResult.Success(sosWalks))
                        }

                    awaitClose { registration.remove() }
                }
            }
        }

    fun observeWalk(walkId: String): Flow<ObserveWalkResult> = callbackFlow {

        val registration = walks
            .document(walkId)
            .addSnapshotListener { snapshot, exception ->
                if(exception != null || snapshot == null) {
                    trySend(ObserveWalkResult.Failed)
                    return@addSnapshotListener
                }

                if (!snapshot.exists()) {
                    trySend(ObserveWalkResult.WalkNotFound)
                    return@addSnapshotListener
                }

                val walk = walkFromDocument(snapshot)

                trySend(ObserveWalkResult.Success(walk))
            }
        awaitClose { registration.remove() }
    }

    private fun walkFromDocument(walkDocSnapshot: DocumentSnapshot) : Walk{
        val destinationData = walkDocSnapshot.get("destination") as Map<String, Any>
        val name = destinationData["name"] as String
        val location = destinationData["location"] as GeoPoint

        val routeData = walkDocSnapshot.get("route") as Map<String, Any>
        val pointsData = routeData["points"] as List<GeoPoint>
        val distanceMeters = routeData["distanceMeters"] as Double
        val durationSeconds = routeData["durationSeconds"] as Double

        val position = walkDocSnapshot.getGeoPoint("position")?: GeoPoint(0.0, 0.0)

        return Walk(
            id = walkDocSnapshot.id,
            destination = Place(
                name = name,
                latLng = LatLng(location.latitude, location.longitude)
            ),
            route = Route(
                points = pointsData.map { LatLng(it.latitude, it.longitude) },
                distanceMeters = distanceMeters,
                durationSeconds = durationSeconds
            ),
            LatLng(position.latitude, position.longitude)
        )
    }
}