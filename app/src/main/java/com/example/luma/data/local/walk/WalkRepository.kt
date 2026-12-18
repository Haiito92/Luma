package com.example.luma.data.local.walk

import android.os.SystemClock
import android.util.Log
import com.example.luma.data.local.map.MapRepository
import com.example.luma.data.local.auth.AuthRepository
import com.example.luma.data.local.location.LatLng
import com.example.luma.data.local.location.LocationRepository
import com.example.luma.data.local.map.Place
import com.example.luma.data.local.map.route.Route
import com.example.luma.data.local.map.RouteResult
import com.example.luma.data.local.map.route.RouteStep
import com.example.luma.data.local.location.distanceMeters
import com.example.luma.data.local.guardian.Guardian
import com.example.luma.data.local.guardian.GuardiansRepository
import com.example.luma.data.remote.osmr.OsmrApi
import com.example.luma.utils.distanceToSegment
import com.example.luma.utils.isOffRoute
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.GeoPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlin.collections.map

class WalkRepository(
    private val authRepository: AuthRepository,
    private val locationRepository: LocationRepository,
    private val guardiansRepository: GuardiansRepository,
    private val mapRepository: MapRepository,
    private val appScope: CoroutineScope,
    private val db: FirebaseFirestore,
    private val osmrApi: OsmrApi
) {

    private val walks by lazy { db.collection("walks") }

    private val _activeWalk = MutableStateFlow<Walk?>(null)
    val activeWalk : StateFlow<Walk?> = _activeWalk.asStateFlow()

    private val _guardedWalksResult = MutableStateFlow<WalksUpdateResult>(WalksUpdateResult.NotSignedIn)
    val guardedWalksResult: StateFlow<WalksUpdateResult> = _guardedWalksResult.asStateFlow()

    val walkActive : StateFlow<Boolean> = activeWalk
        .map { it != null }
        .stateIn(
            scope = appScope,
            started = SharingStarted.Eagerly,
            initialValue = false
        )

    private var publishJob: Job? = null

    init {
        appScope.launch {
            guardedWalksUpdates().collect {
                _guardedWalksResult.value = it
            }
        }
    }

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
                    "startLocation" to GeoPoint(route.start.latitude, route.start.longitude),
                    "destinationName" to destination.name,
                    "destinationLocation" to GeoPoint(destination.latLng.latitude, destination.latLng.longitude),
                    "distance" to route.distanceMeters,
                    "duration" to route.durationSeconds,
                    "startedAt" to FieldValue.serverTimestamp(),
                    "heartBeatAt" to FieldValue.serverTimestamp(),
                    "points" to route.points.map { point ->
                        GeoPoint(point.latitude, point.longitude)
                    },
                    "steps" to route.steps.map { step ->
                        mapOf(
                            "distanceMeters" to step.distanceMeters,
                            "durationSeconds" to step.durationSeconds,
                            "streetName" to step.streetName,
                            "maneuverType" to step.maneuverType,
                            "maneuverModifier" to (step.maneuverModifier ?: ""),
                            "location" to GeoPoint(
                                step.location.latitude,
                                step.location.longitude
                            )
                        )
                    }
                )
            ).await()

            val walk = Walk(walkRef.id, destination, route, route.points[0], me.documentId,false)
            _activeWalk.value = walk
            startPublishing(walk.id)
            return StartWalkResult.Started(walk)
        }
        catch (e: FirebaseFirestoreException){
            StartWalkResult.Failed
        }
    }

    private fun startPublishing(walkId: String) {
        publishJob?.cancel()

        publishJob = appScope.launch {
            var lastSentAt = 0L
            var lastSent: LatLng? = null
            var lastRerouteAt = 0L

            // Keep the complete route for off-route detection.
            var navigationRoute = _activeWalk.value?.route ?: return@launch
            var lastProgressMeters = 0.0

            locationRepository.userLocation.filterNotNull().collect { location ->
                val now = SystemClock.elapsedRealtime()
                val currentWalk = _activeWalk.value ?: return@collect

                // 1. Check whether the user is still following the complete route.
                val offRoute = isOffRoute(
                    location.latLng,
                    navigationRoute.points,
                    thresholdMeters = OFF_ROUTE_THRESHOLD_METERS
                )

                if (!offRoute) {
                    // 2. Update the remaining route locally.
                    val progress = updateRouteProgress(
                        navigationRoute,
                        location.latLng,
                        lastProgressMeters
                    )

                    if (progress != null) {
                        val (remainingRoute, newProgressMeters) = progress
                        lastProgressMeters = newProgressMeters

                        _activeWalk.update {
                            it?.copy(
                                route = remainingRoute,
                                walkerLocation = location.latLng
                            )
                        }
                    }
                } else if (now - lastRerouteAt >= MIN_REROUTE_INTERVAL_MS) {
                    // 3. Only request a new route if the user is off-route.
                    lastRerouteAt = now

                    val routeResult = mapRepository.route(
                        location.latLng,
                        currentWalk.destination.latLng
                    )

                    if (routeResult is RouteResult.Success) {
                        navigationRoute = routeResult.route
                        lastProgressMeters = 0.0

                        _activeWalk.update {
                            it?.copy(
                                route = navigationRoute,
                                walkerLocation = location.latLng
                            )
                        }

                        // Keep your existing Firestore route update here.
                    }
                }

                // 4. Keep your existing throttled Firestore position publishing.
                val elapsed = now - lastSentAt
                val moved = lastSent?.let {
                    it.distanceMeters(location.latLng) >= 10.0
                } ?: true

                if ((elapsed >= 5_000 && moved) || elapsed >= 60_000) {
                    lastSentAt = now
                    lastSent = location.latLng

                    // Your existing Firestore position update goes here.
                }
            }
        }
    }

    private fun updateRouteProgress(
        route: Route,
        location: LatLng,
        previousProgressMeters: Double
    ): Pair<Route, Double>? {

        if (route.points.size < 2) return null

        var closestDistance = Double.MAX_VALUE
        var closestIndex = 0
        var closestProgress = 0.0
        var totalDistance = 0.0

        for (i in 0 until route.points.lastIndex) {
            val start = route.points[i]
            val end = route.points[i + 1]

            val segmentDistance = start.distanceMeters(end)

            val distance = distanceToSegment(location, start, end)

            if (distance < closestDistance) {
                closestDistance = distance
                closestIndex = i

                // Approximate progress along the route.
                val progressOnSegment = start.distanceMeters(location)
                    .coerceIn(0.0, segmentDistance)

                closestProgress = totalDistance + progressOnSegment
            }

            totalDistance += segmentDistance
        }

        // Prevent progress from going backwards because of GPS noise.
        val progress = maxOf(previousProgressMeters, closestProgress)

        val remainingRatio =
            (1.0 - progress / totalDistance).coerceIn(0.0, 1.0)

        val remainingPoints = listOf(location) +
                route.points.drop(closestIndex + 1)

        val remainingSteps = route.steps.filter {
            it.location.distanceMeters(location) > 10.0
        }

        val updatedRoute = route.copy(
            start = location,
            points = remainingPoints,
            distanceMeters = route.distanceMeters * remainingRatio,
            durationSeconds = route.durationSeconds * remainingRatio,
            steps = remainingSteps
        )

        return updatedRoute to progress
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

    suspend fun sendSos() : SendSosResult {
        val walk = _activeWalk.value ?: return SendSosResult.NoActiveWalk

        return try {

            val walkRef = walks.document(walk.id)
                .get()
                .await()

            if (walkRef.getBoolean("sosActive") == true) {
                _activeWalk.update { it?.copy(sosActive = true) }
                return SendSosResult.AlreadySent
            }

            walks.document(walk.id)
                .update("sosActive", true,
                "sosAt", FieldValue.serverTimestamp())
                .await()

            _activeWalk.update { it?.copy(sosActive = true) }

            SendSosResult.Success
        }
        catch (e: FirebaseFirestoreException){
            Log.e("SOS", e.message, e)
            SendSosResult.Failed
        }
    }

    suspend fun cancelSos() : CancelSosResult{
        val walk = _activeWalk.value ?: return CancelSosResult.NoActiveWalk

        return try {

            val walkRef = walks.document(walk.id)
                .get()
                .await()

            if (walkRef.getBoolean("sosActive") == false) {
                _activeWalk.update { it?.copy(sosActive = false) }
                return CancelSosResult.SosNotActive
            }

            walks.document(walk.id)
                .update("sosActive", false,
                    "sosAt", FieldValue.serverTimestamp())
                .await()

            _activeWalk.update { it?.copy(sosActive = false) }

            CancelSosResult.Success
        }
        catch (e: FirebaseFirestoreException){
            Log.e("SOS", e.message, e)
            CancelSosResult.Failed
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun guardedWalksUpdates(): Flow<WalksUpdateResult> =
        authRepository.currentUser
            .distinctUntilChangedBy { it?.documentId }
            .flatMapLatest { me ->
            if(me == null) {
                flowOf(WalksUpdateResult.NotSignedIn)
            }
            else {
                callbackFlow<WalksUpdateResult> {
                    val registration = walks
                        .whereArrayContains("guardiansIds", me.documentId)
                        .addSnapshotListener { snapshot, exception ->
                            if (exception != null || snapshot == null) {
                                trySend(WalksUpdateResult.Failed)
                                return@addSnapshotListener
                            }

                            val walks = snapshot.documents.map { doc ->
                                walkFromDocument(doc)
                            }

                            trySend(WalksUpdateResult.Success(walks))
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
        val name = walkDocSnapshot.get("destinationName") as String
        val startLocation = walkDocSnapshot.get("startLocation") as GeoPoint
        val destinationLocation = walkDocSnapshot.get("destinationLocation") as GeoPoint
        val walkerId = walkDocSnapshot.get("walkerId") as String
        val sosActive = walkDocSnapshot.get("sosActive") as Boolean


        val pointsData = walkDocSnapshot.get("points") as List<GeoPoint>
        val distanceMeters = walkDocSnapshot.get("distance") as Double
        val durationSeconds = walkDocSnapshot.get("duration") as Double

        val position = walkDocSnapshot.getGeoPoint("position")?: GeoPoint(0.0, 0.0)


        val steps = walkDocSnapshot.get("steps")
                as? List<Map<String, Any>>
            ?: emptyList()

        val routeSteps = steps.mapNotNull { step ->
            val location = step["location"] as? GeoPoint
                ?: return@mapNotNull null

            RouteStep(
                distanceMeters = step["distanceMeters"] as Double,
                durationSeconds = step["durationSeconds"] as Double,
                streetName = step["streetName"] as String,
                maneuverType = step["maneuverType"] as String,
                maneuverModifier = step["maneuverModifier"] as String,
                location = LatLng(location.latitude, location.longitude)
            )
        }


        return Walk(
            id = walkDocSnapshot.id,
            destination = Place(
                name = name,
                latLng = LatLng(destinationLocation.latitude, destinationLocation.longitude)
            ),
            route = Route(
                start = LatLng(startLocation.latitude, startLocation.longitude),
                destination = LatLng(destinationLocation.latitude, destinationLocation.longitude),
                points = pointsData.map { LatLng(it.latitude, it.longitude) },
                distanceMeters = distanceMeters,
                durationSeconds = durationSeconds,
                steps = routeSteps
            ),
            LatLng(position.latitude, position.longitude),
            walkerId = walkerId,
            sosActive = sosActive
        )
    }

    private companion object {
        const val OFF_ROUTE_THRESHOLD_METERS = 35.0
        const val MIN_REROUTE_INTERVAL_MS = 15_000L
    }
}