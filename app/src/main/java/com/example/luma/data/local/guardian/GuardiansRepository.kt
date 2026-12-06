package com.example.luma.data.local.guardian

import android.util.Log
import com.example.luma.data.local.auth.AuthRepository
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

internal fun <T> sortWithFavoritesFirst(
    items: List<T>,
    isFavorite: (T) -> Boolean,
    name: (T) -> String
): List<T> = items.sortedWith(
    compareByDescending(isFavorite).thenBy { name(it).lowercase() }
)

data class FollowedPerson(
    val id: String,
    val name: String,
    val remainingMinutes: Int,
    val isSosActive: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class GuardiansRepository(
    private val db: FirebaseFirestore,
    private val authRepository: AuthRepository,
    private val appScope : CoroutineScope
) {

    private val users by lazy { db.collection("user") }
    private val links by lazy { db.collection("links") }

    private val _guardiansResult = MutableStateFlow<GuardiansResult>(GuardiansResult.NotSignIn)
    val guardiansResult: StateFlow<GuardiansResult> = _guardiansResult.asStateFlow()

    private val _guardedResult = MutableStateFlow<GuardedResult>(GuardedResult.NotSignIn)
    val guardedResult: StateFlow<GuardedResult> = _guardedResult.asStateFlow()

    private val _pendingRequestsResult = MutableStateFlow<PendingRequestsResult>(PendingRequestsResult.NotSignIn)
    val pendingRequestsResult: StateFlow<PendingRequestsResult> = _pendingRequestsResult.asStateFlow()

    init {
        appScope.launch {
            guardiansUpdates().collect {
                _guardiansResult.value = it
            }
        }

        appScope.launch {
            guardedUpdates().collect {
                _guardedResult.value = it
            }
        }

        appScope.launch {
            pendingRequestsUpdates().collect {
                _pendingRequestsResult.value = it
            }
        }
    }

    suspend fun setFavorite(linkId: String, isWalkerSide: Boolean, isFavorite: Boolean) {
        val field = if (isWalkerSide) FIELD_FAVORITE_FOR_WALKER else FIELD_FAVORITE_FOR_GUARDIAN
        try {
            links.document(linkId).update(field, isFavorite).await()
        } catch (e: Exception) {
            Log.e("Guardian Favorite", "Failed to update favorite for $linkId", e)
        }
    }

    suspend fun addGuardianRequest(guardianEmail: String) : AddGuardianResult {
        val me = authRepository.currentUser.value ?: return AddGuardianResult.NotSignedIn
        val email = guardianEmail.trim().lowercase()
        if (email == me.email.trim().lowercase()) return AddGuardianResult.CannotAddSelf

        return try {
            val guardianDoc = users.whereEqualTo("email", email).limit(1).get().await()
                .documents.firstOrNull() ?: return AddGuardianResult.UserNotFound

            val linkRef = links.document("${me.documentId}_${guardianDoc.id}")
            if (linkRef.get().await().exists()) return AddGuardianResult.AlreadyAdded

            linkRef.set(
                mapOf(
                    "walkerId" to me.documentId,
                    "guardianId" to guardianDoc.id,
                    "status" to "pending",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "walkerFullName" to "${me.name} ${me.lastName}".trim(),
                    "walkerEmail" to me.email.trim().lowercase(),
                    "guardianFullName" to "${guardianDoc.getString("name").orEmpty()} ${guardianDoc.getString("last name").orEmpty()}".trim(),
                    FIELD_FAVORITE_FOR_WALKER to false,
                    FIELD_FAVORITE_FOR_GUARDIAN to false,
                )
            ).await()

            AddGuardianResult.Sent
        } catch (e: FirebaseNetworkException) {
            Log.e("Add Guardian", "No Connection" ,e)
            AddGuardianResult.NoConnection
        } catch (e: FirebaseFirestoreException) {
            Log.e("Add Guardian", "Failed" ,e)
            AddGuardianResult.Failed
        }
    }

    private fun pendingRequestsUpdates() : Flow<PendingRequestsResult> =
        authRepository.currentUser.flatMapLatest { me ->

            if (me == null){
                flowOf(PendingRequestsResult.NotSignIn)
            }
            else {
                callbackFlow<PendingRequestsResult> {
                    val registration = links
                        .whereEqualTo("guardianId", me.documentId)
                        .whereEqualTo("status", "pending")
                        .addSnapshotListener { snapshot, exception ->
                            if(exception != null || snapshot == null) {
                                trySend(PendingRequestsResult.Failed)
                                return@addSnapshotListener
                            }

                            val requests = snapshot.documents.map { doc ->
                                GuardianRequest(
                                    linkId = doc.id,
                                    walkerFullName = doc.getString("walkerFullName") ?: "Unknown",
                                    walkerEmail = doc.getString("walkerEmail").orEmpty(),
                        createdAtMillis = doc.getTimestamp("createdAt")?.toDate()?.time ?: Long.MAX_VALUE
                                )
                            }.sortedByDescending { it.createdAtMillis }

                            trySend(PendingRequestsResult.Success(requests))
                        }

                    awaitClose { registration.remove() }
                }
            }
        }

    suspend fun acceptGuardianRequest(linkId: String){
        val linkDoc = links.document(linkId)
        if (!linkDoc.get().await().exists()) return

        linkDoc.update("status", "accepted")
            .addOnSuccessListener {
                /* TODO handle success */
            }
            .addOnFailureListener {
                /* TODO handle failure */
            }
    }

    suspend fun declineGuardianRequest(linkId: String){
        val linkDoc = links.document(linkId)
        if (!linkDoc.get().await().exists()) return

        linkDoc.delete()
            .addOnSuccessListener {
                /* TODO handle success */
            }
            .addOnFailureListener {
                /* TODO handle failure */
            }
    }

    suspend fun removeGuardianLink(linkId: String): Result<Unit> {
        return try {
            val linkDoc = links.document(linkId)
            if (linkDoc.get().await().exists()) {
                linkDoc.delete().await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("Remove Guardian", "Failed to remove link $linkId", e)
            Result.failure(e)
        }
    }

    private fun guardiansUpdates() : Flow<GuardiansResult> =
        authRepository.currentUser.flatMapLatest { me ->

            if(me == null) {
                flowOf(GuardiansResult.NotSignIn)
            }
            else {
                callbackFlow<GuardiansResult> {
                    val registration = links
                        .whereEqualTo("walkerId", me.documentId)
                        .whereEqualTo("status", "accepted")
                        .addSnapshotListener { snapshot, exception ->
                            if(exception != null || snapshot == null) {
                                trySend(GuardiansResult.Failed)
                                return@addSnapshotListener
                            }

                            val guardians = sortWithFavoritesFirst(
                                items = snapshot.documents.map { doc ->
                                    Guardian(
                                        fullName = doc.getString("guardianFullName").orEmpty(),
                                        id = doc.getString("guardianId").orEmpty(),
                                        linkId = doc.id,
                                        isFavorite = doc.getBoolean(FIELD_FAVORITE_FOR_WALKER) ?: false
                                    )
                                },
                                isFavorite = { it.isFavorite },
                                name = { it.fullName }
                            )

                            trySend(GuardiansResult.Success(guardians))
                        }

                    awaitClose { registration.remove() }
                }
            }
        }

    private fun guardedUpdates() : Flow<GuardedResult> =
        authRepository.currentUser.flatMapLatest { me ->
            if(me == null){
                flowOf(GuardedResult.NotSignIn)
            }
            else{
                callbackFlow<GuardedResult> {
                    val registration = links
                        .whereEqualTo("guardianId", me.documentId)
                        .whereEqualTo("status", "accepted")
                        .addSnapshotListener { snapshot, exception ->
                            if(exception != null || snapshot == null) {
                                trySend(GuardedResult.Failed)
                                return@addSnapshotListener
                            }

                val guarded = sortWithFavoritesFirst(
                    items = snapshot.documents.map { doc ->
                        Guarded(
                            walkerId = doc.getString("walkerId").orEmpty(),
                            fullName = doc.getString("walkerFullName").orEmpty(),
                            linkId = doc.id,
                            isFavorite = doc.getBoolean(FIELD_FAVORITE_FOR_GUARDIAN) ?: false
                        )
                    },
                    isFavorite = { it.isFavorite },
                    name = { it.fullName }
                )

                            trySend(GuardedResult.Success(guarded))
                        }

                    awaitClose { registration.remove() }
                }
            }
        }



    suspend fun getAllGuardiansIds() : List<String>{
        val me = authRepository.currentUser.value ?: return emptyList()

        return links
            .whereEqualTo("walkerId", me.documentId)
            .whereEqualTo("status", "accepted")
            .get()
            .await()
            .documents
            .mapNotNull { it.getString("guardianId") }
    }

    suspend fun getGuardiansIds(guardians: List<Guardian>) : List<String>{
        val me = authRepository.currentUser.value ?: return emptyList()

        if(guardians.isEmpty()) return emptyList()

        return links
            .whereEqualTo("walkerId", me.documentId)
            .whereEqualTo("status", "accepted")
            .whereIn("guardianId", guardians.map { it.id })
            .get()
            .await()
            .documents
            .mapNotNull { it.getString("guardianId") }
    }

    private companion object {
        const val FIELD_FAVORITE_FOR_WALKER = "isFavoriteForWalker"
        const val FIELD_FAVORITE_FOR_GUARDIAN = "isFavoriteForGuardian"
    }
}
