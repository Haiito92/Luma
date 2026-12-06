package com.example.luma.data.remote.messaging

import com.example.luma.data.local.auth.AuthRepository
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await

class FcmRepository (
    private val authRepository: AuthRepository,
    private val firestore: FirebaseFirestore,
    private val messaging: FirebaseMessaging
){

    fun registerDeviceUpdates(): Flow<FcmResult> =
        authRepository.currentUser
            .distinctUntilChangedBy { it?.documentId}
            .flatMapLatest { user ->

                if (user == null){
                    flowOf(FcmResult.NotSignedIn)
                }
                else{
                    flow<FcmResult> {
                        try {
                            val token = messaging.token.await()

                            emit(registerToken(token))
                        }
                        catch (e: Exception){
                            emit(FcmResult.Failed)
                        }
                    }
                }
            }

    suspend fun registerToken(token: String): FcmResult {
        val user = authRepository.currentUser.first()
            ?: return FcmResult.NotSignedIn

        return try {
            firestore.collection("user")
                .document(user.documentId)
                .collection("fcmTokens")
                .document(token)
                .set(
                    mapOf(
                        "token" to token,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()

            FcmResult.Success
        } catch (e: Exception) {
            FcmResult.Failed
        }
    }
}