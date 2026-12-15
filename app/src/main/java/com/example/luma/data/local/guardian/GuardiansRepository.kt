package com.example.luma.data.local.guardian

import android.content.Context
import android.util.Log
import com.example.luma.data.local.auth.AuthRepository
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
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
    private val appScope: CoroutineScope,
    context: Context
) {

    private val users by lazy { db.collection("user") }
    private val links by lazy { db.collection("links") }
    private val notificationHelper = InvitationNotificationHelper(context)

    private val _latestInvitationAlert = MutableStateFlow<InvitationAlert?>(null)
    val latestInvitationAlert: StateFlow<InvitationAlert?> = _latestInvitationAlert.asStateFlow()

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

    fun dismissInvitationAlert() {
        _latestInvitationAlert.value = null
    }

    suspend fun setFavorite(linkId: String, isWalkerSide: Boolean, isFavorite: Boolean) {
        val field = if (isWalkerSide) FIELD_FAVORITE_FOR_WALKER else FIELD_FAVORITE_FOR_GUARDIAN
        try {
            links.document(linkId).update(field, isFavorite).await()
        } catch (e: Exception) {
            Log.e("Guardian Favorite", "Failed to update favorite for $linkId", e)
        }
    }

    suspend fun addGuardianRequest(guardianEmail: String): AddGuardianResult {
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
            Log.e("Add Guardian", "No Connection", e)
            AddGuardianResult.NoConnection
        } catch (e: FirebaseFirestoreException) {
            Log.e("Add Guardian", "Failed", e)
            AddGuardianResult.Failed
        }
    }

    private fun pendingRequestsUpdates(): Flow<PendingRequestsResult> =
        authRepository.currentUser
            .distinctUntilChangedBy { it?.documentId }
            .flatMapLatest { me ->
            if (me == null) {
                flowOf(PendingRequestsResult.NotSignIn)
            } else {
                callbackFlow<PendingRequestsResult> {
                    val registration = links
                        .whereEqualTo("guardianId", me.documentId)
                        .whereEqualTo("status", "pending")
                        .addSnapshotListener { snapshot, exception ->
                            if (exception != null || snapshot == null) {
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

                            notificationHelper.onPendingRequestsSnapshot(me.documentId, requests)?.let { alert ->
                                _latestInvitationAlert.value = alert
                            }

                            trySend(PendingRequestsResult.Success(requests))
                        }

                    awaitClose { registration.remove() }
                }
            }
        }

    suspend fun acceptGuardianRequest(linkId: String) {
        val linkDoc = links.document(linkId)
        if (!linkDoc.get().await().exists()) return

        try {
            linkDoc.update("status", "accepted").await()
        } catch (e: Exception) {
            Log.e("Accept Guardian", "Failed to accept request $linkId", e)
        }
    }

    suspend fun declineGuardianRequest(linkId: String) {
        val linkDoc = links.document(linkId)
        if (!linkDoc.get().await().exists()) return

        try {
            linkDoc.delete().await()
        } catch (e: Exception) {
            Log.e("Decline Guardian", "Failed to decline request $linkId", e)
        }
    }

    suspend fun removeGuardianLink(linkId: String): Result<Unit> {
        return try {
            val linkDoc = links.document(linkId)
            if (linkDoc.get().await().exists()) {
                notificationHelper.markLinkRemovedLocally(linkId)
                linkDoc.delete().await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            notificationHelper.unmarkLinkRemovedLocally(linkId)
            Log.e("Remove Guardian", "Failed to remove link $linkId", e)
            Result.failure(e)
        }
    }

    private fun guardiansUpdates(): Flow<GuardiansResult> =
        authRepository.currentUser
            .distinctUntilChangedBy { it?.documentId }
            .flatMapLatest { me ->
                if (me == null) {
                    flowOf(GuardiansResult.NotSignIn)
                } else {
                    val remoteFlow = callbackFlow<Result<List<Guardian>>> {
                        val registration = links
                            .whereEqualTo("walkerId", me.documentId)
                            .whereEqualTo("status", "accepted")
                            .addSnapshotListener { snapshot, exception ->
                                if (exception != null || snapshot == null) {
                                    trySend(Result.failure(exception ?: IllegalStateException("Snapshot null")))
                                    return@addSnapshotListener
                                }

                                val rawGuardians = snapshot.documents.map { doc ->
                                    Guardian(
                                        fullName = doc.getString("guardianFullName").orEmpty(),
                                        id = doc.getString("guardianId").orEmpty(),
                                        linkId = doc.id,
                                        isFavorite = doc.getBoolean(FIELD_FAVORITE_FOR_WALKER) ?: false
                                    )
                                }

                                trySend(Result.success(rawGuardians))
                            }

                        awaitClose { registration.remove() }
                    }

                    remoteFlow.flatMapLatest { remoteResult ->
                        remoteResult.fold(
                            onSuccess = { rawGuardians ->
                                if (rawGuardians.isEmpty()) {
                                    flowOf(GuardiansResult.Success(emptyList()))
                                } else {
                                    observeUserPhotos(rawGuardians.map { it.id }).map { photos ->
                                        val resolved = sortWithFavoritesFirst(
                                            items = rawGuardians.map { guardian ->
                                                guardian.copy(photoBase64 = photos[guardian.id].orEmpty())
                                            },
                                            isFavorite = { it.isFavorite },
                                            name = { it.fullName }
                                        )
                                        GuardiansResult.Success(resolved)
                                    }
                                }
                            },
                            onFailure = { flowOf(GuardiansResult.Failed) }
                        )
                    }
                }
            }

    private fun guardedUpdates(): Flow<GuardedResult> =
        authRepository.currentUser
            .distinctUntilChangedBy { it?.documentId }
            .flatMapLatest { me ->
                if (me == null) {
                    flowOf(GuardedResult.NotSignIn)
                } else {
                    val remoteFlow = callbackFlow<Result<List<Guarded>>> {
                        val registration = links
                            .whereEqualTo("guardianId", me.documentId)
                            .whereEqualTo("status", "accepted")
                            .addSnapshotListener { snapshot, exception ->
                                if (exception != null || snapshot == null) {
                                    trySend(Result.failure(exception ?: IllegalStateException("Snapshot null")))
                                    return@addSnapshotListener
                                }

                                val rawGuarded = snapshot.documents.map { doc ->
                                    Guarded(
                                        walkerId = doc.getString("walkerId").orEmpty(),
                                        fullName = doc.getString("walkerFullName").orEmpty(),
                                        linkId = doc.id,
                                        isFavorite = doc.getBoolean(FIELD_FAVORITE_FOR_GUARDIAN) ?: false
                                    )
                                }

                                notificationHelper.onAcceptedGuardedSnapshot(me.documentId, rawGuarded)?.let { alert ->
                                    _latestInvitationAlert.value = alert
                                }

                                trySend(Result.success(rawGuarded))
                            }

                        awaitClose { registration.remove() }
                    }

                    remoteFlow.flatMapLatest { remoteResult ->
                        remoteResult.fold(
                            onSuccess = { rawGuarded ->
                                if (rawGuarded.isEmpty()) {
                                    flowOf(GuardedResult.Success(emptyList()))
                                } else {
                                    observeUserPhotos(rawGuarded.map { it.walkerId }).map { photos ->
                                        val resolved = sortWithFavoritesFirst(
                                            items = rawGuarded.map { guarded ->
                                                guarded.copy(photoBase64 = photos[guarded.walkerId].orEmpty())
                                            },
                                            isFavorite = { it.isFavorite },
                                            name = { it.fullName }
                                        )
                                        GuardedResult.Success(resolved)
                                    }
                                }
                            },
                            onFailure = { flowOf(GuardedResult.Failed) }
                        )
                    }
                }
            }

    private fun observeUserPhotos(userIds: List<String>): Flow<Map<String, String>> {
        val distinctIds = userIds.filter { it.isNotBlank() }.distinct()
        if (distinctIds.isEmpty()) return flowOf(emptyMap())

        val chunkFlows = distinctIds.chunked(FIRESTORE_WHERE_IN_LIMIT).map { chunk ->
            callbackFlow<Map<String, String>> {
                val registration = users
                    .whereIn(FieldPath.documentId(), chunk)
                    .addSnapshotListener { snapshot, exception ->
                        if (exception != null || snapshot == null) {
                            trySend(emptyMap())
                            return@addSnapshotListener
                        }
                        val chunkPhotos = snapshot.documents.associate { doc ->
                            doc.id to doc.getString("photoBase64").orEmpty()
                        }
                        trySend(chunkPhotos)
                    }
                awaitClose { registration.remove() }
            }
        }

        return if (chunkFlows.size == 1) {
            chunkFlows.first()
        } else {
            combine(chunkFlows) { maps ->
                maps.fold(emptyMap()) { acc, next -> acc + next }
            }
        }
    }

    suspend fun getAllGuardiansIds(): List<String> {
        val me = authRepository.currentUser.value ?: return emptyList()

        return links
            .whereEqualTo("walkerId", me.documentId)
            .whereEqualTo("status", "accepted")
            .get()
            .await()
            .documents
            .mapNotNull { it.getString("guardianId") }
    }

    suspend fun getGuardiansIds(guardians: List<Guardian>): List<String> {
        val me = authRepository.currentUser.value ?: return emptyList()

        if (guardians.isEmpty()) return emptyList()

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
        const val FIRESTORE_WHERE_IN_LIMIT = 10
    }
}
