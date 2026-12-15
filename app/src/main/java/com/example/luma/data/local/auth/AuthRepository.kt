package com.example.luma.data.local.auth

import android.app.Activity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

sealed interface DeleteAccountResult {
    data object Success : DeleteAccountResult
    data object RequiresRecentLogin : DeleteAccountResult
    data object NotSignedIn : DeleteAccountResult
    data class Failed(val message: String) : DeleteAccountResult
}

enum class OAuthProviderType(
    val providerId: String,
    val displayName: String,
    val scopes: List<String>
) {
    Google("google.com", "Google", listOf("email", "profile"))
}

internal fun splitDisplayName(displayName: String?): Pair<String, String> {
    val trimmed = displayName?.trim().orEmpty()
    if (trimmed.isEmpty()) return "" to ""
    val parts = trimmed.split(Regex("\\s+"), limit = 2)
    return parts[0] to parts.getOrElse(1) { "" }
}

class AuthRepository (
    val db: FirebaseFirestore,
    val auth: FirebaseAuth
){
    private val usersCollection by lazy {
        db.collection("user")
    }

    private val _currentUser = MutableStateFlow<LumaUser?>(null)
    val currentUser: StateFlow<LumaUser?> = _currentUser.asStateFlow()

    private val _authState = MutableStateFlow<AuthState>(AuthState.Loading)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    @Volatile
    private var pendingProfileCreation = false

    private val authStateListener = FirebaseAuth.AuthStateListener { auth ->
        val firebaseUser = auth.currentUser

        if (firebaseUser == null) {
            _currentUser.value = null
            _authState.value = AuthState.Unauthenticated
        } else {
            loadUserProfile(firebaseUser)
        }
    }

    init {
        auth.addAuthStateListener(authStateListener)
    }

    private fun loadUserProfile(firebaseUser: FirebaseUser) {
        _authState.value = AuthState.Loading

        usersCollection.document(firebaseUser.uid)
            .get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    val user = document.toLumaUser(document.id)
                    _currentUser.value = user
                    _authState.value = AuthState.Authenticated(user)
                } else if (!pendingProfileCreation) {
                    createOrLoadOAuthProfile(
                        firebaseUser = firebaseUser,
                        fallbackEmail = firebaseUser.email.orEmpty(),
                        onResult = {}
                    )
                }
            }
            .addOnFailureListener {
                _authState.value = AuthState.Unauthenticated
            }
    }

    fun login(
        email: String,
        password: String,
        onResult: (Result<LumaUser>) -> Unit
    ) {
        auth.signInWithEmailAndPassword(
            email.trim(),
            password
        ).addOnSuccessListener { result ->
            val firebaseUser = result.user

            if (firebaseUser == null){
                onResult(Result.failure(Exception("Authentication failed.")))
                return@addOnSuccessListener
            }

            usersCollection.document(firebaseUser.uid)
                .get()
                .addOnSuccessListener { document ->
                    if(!document.exists()){
                        onResult(Result.failure(Exception("User profile not found.")))
                        return@addOnSuccessListener

                    }

                    val user = document.toLumaUser(firebaseUser.uid)
                    _currentUser.value = user
                    _authState.value = AuthState.Authenticated(user)

                    onResult(Result.success(user))
                }
                .addOnFailureListener { exception ->
                    onResult(Result.failure(exception))
                }

        }.addOnFailureListener { exception ->
            onResult(Result.failure(exception))
        }
    }

    fun signUp(
        name: String,
        lastName: String,
        email: String,
        password: String,
        onResult: (Result<LumaUser>) -> Unit
    ) {
        pendingProfileCreation = true
        auth.createUserWithEmailAndPassword(
            email.trim(),
            password
        ).addOnSuccessListener { result ->
            val firebaseUser = result.user

            if (firebaseUser == null) {
                pendingProfileCreation = false
                onResult(Result.failure(Exception("Account creation failed.")))
                return@addOnSuccessListener
            }

            val user = LumaUser(
                documentId = firebaseUser.uid,
                id = 0L,
                name = name.trim(),
                lastName = lastName.trim(),
                email = email.trim().lowercase()
            )

            val profile = hashMapOf(
                "id" to user.id,
                "name" to user.name,
                "last name" to user.lastName,
                "email" to user.email,
                "photoBase64" to user.photoBase64
            )

            usersCollection.document(firebaseUser.uid)
                .set(profile)
                .addOnSuccessListener {
                    pendingProfileCreation = false
                    _currentUser.value = user
                    _authState.value = AuthState.Authenticated(user)
                    onResult(Result.success(user))
                }
                .addOnFailureListener { exception ->
                    pendingProfileCreation = false
                    onResult(Result.failure(exception))
                }

        }.addOnFailureListener { exception ->
            pendingProfileCreation = false
            onResult(Result.failure(exception))
        }
    }

    fun loginWithOAuth(
        activity: Activity,
        providerType: OAuthProviderType,
        onResult: (Result<LumaUser>) -> Unit
    ) {
        val provider = OAuthProvider.newBuilder(providerType.providerId).apply {
            setScopes(providerType.scopes)
            addCustomParameters(mapOf("prompt" to "select_account"))
        }.build()

        pendingProfileCreation = true
        val task = auth.pendingAuthResult ?: auth.startActivityForSignInWithProvider(activity, provider)

        task.addOnSuccessListener { authResult ->
            val firebaseUser = authResult.user
            if (firebaseUser == null) {
                pendingProfileCreation = false
                onResult(Result.failure(Exception("Authentication failed.")))
                return@addOnSuccessListener
            }

            val profileEmail = authResult.additionalUserInfo?.profile?.get("email") as? String
            val fallbackEmail = (firebaseUser.email ?: profileEmail)?.trim()?.lowercase().orEmpty()
            createOrLoadOAuthProfile(firebaseUser, fallbackEmail, onResult)
        }.addOnFailureListener { exception ->
            pendingProfileCreation = false
            onResult(Result.failure(exception))
        }
    }

    private fun createOrLoadOAuthProfile(
        firebaseUser: FirebaseUser,
        fallbackEmail: String,
        onResult: (Result<LumaUser>) -> Unit
    ) {
        usersCollection.document(firebaseUser.uid)
            .get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    pendingProfileCreation = false
                    val user = document.toLumaUser(firebaseUser.uid)
                    _currentUser.value = user
                    _authState.value = AuthState.Authenticated(user)
                    onResult(Result.success(user))
                    return@addOnSuccessListener
                }

                val (firstName, lastName) = splitDisplayName(firebaseUser.displayName)
                val user = LumaUser(
                    documentId = firebaseUser.uid,
                    id = 0L,
                    name = firstName,
                    lastName = lastName,
                    email = fallbackEmail.trim().lowercase()
                )
                val profile = hashMapOf(
                    "id" to user.id,
                    "name" to user.name,
                    "last name" to user.lastName,
                    "email" to user.email,
                    "photoBase64" to user.photoBase64
                )

                usersCollection.document(firebaseUser.uid)
                    .set(profile)
                    .addOnSuccessListener {
                        pendingProfileCreation = false
                        _currentUser.value = user
                        _authState.value = AuthState.Authenticated(user)
                        onResult(Result.success(user))
                    }
                    .addOnFailureListener { exception ->
                        pendingProfileCreation = false
                        _authState.value = AuthState.Unauthenticated
                        onResult(Result.failure(exception))
                    }
            }
            .addOnFailureListener { exception ->
                pendingProfileCreation = false
                _authState.value = AuthState.Unauthenticated
                onResult(Result.failure(exception))
            }
    }

    suspend fun updateProfilePhoto(photoBase64: String): Result<Unit> {
        val firebaseUser = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in."))
        return try {
            usersCollection.document(firebaseUser.uid)
                .set(mapOf("photoBase64" to photoBase64), SetOptions.merge())
                .await()

            val updated = (_currentUser.value ?: LumaUser(documentId = firebaseUser.uid))
                .copy(photoBase64 = photoBase64)
            _currentUser.value = updated
            _authState.value = AuthState.Authenticated(updated)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun logout() {
        auth.signOut()
    }

    suspend fun deleteCurrentAccount(): DeleteAccountResult {
        val firebaseUser = auth.currentUser ?: return DeleteAccountResult.NotSignedIn
        val uid = firebaseUser.uid

        return try {
            val linksCollection = db.collection("links")
            val walkerLinks = linksCollection.whereEqualTo("walkerId", uid).get().await()
            val guardianLinks = linksCollection.whereEqualTo("guardianId", uid).get().await()

            val batch = db.batch()
            val deletedLinkIds = HashSet<String>()
            (walkerLinks.documents + guardianLinks.documents).forEach { doc ->
                if (deletedLinkIds.add(doc.id)) {
                    batch.delete(doc.reference)
                }
            }
            batch.delete(usersCollection.document(uid))
            batch.commit().await()

            firebaseUser.delete().await()

            _currentUser.value = null
            _authState.value = AuthState.Unauthenticated
            DeleteAccountResult.Success
        } catch (e: FirebaseAuthRecentLoginRequiredException) {
            DeleteAccountResult.RequiresRecentLogin
        } catch (e: Exception) {
            DeleteAccountResult.Failed(e.message ?: "Failed to delete account.")
        }
    }

    private fun com.google.firebase.firestore.DocumentSnapshot.toLumaUser(
        uid: String
    ): LumaUser {
        return LumaUser(
            documentId = uid,
            id = getLong("id") ?: 0L,
            name = getString("name") ?: "",
            lastName = getString("last name") ?: "",
            email = getString("email") ?: "",
            photoBase64 = getString("photoBase64") ?: ""
        )
    }
}
