package com.example.luma.data

import android.content.Context
import com.example.luma.data.local.auth.AuthRepository
import com.example.luma.data.local.guardian.GuardiansRepository
import com.example.luma.data.local.location.LocationRepository
import com.example.luma.data.local.MapRepository
import com.example.luma.data.local.SettingsRepository
import com.example.luma.data.local.auth.AuthState
import com.example.luma.data.local.heading.HeadingRepository
import com.example.luma.data.local.walk.WalkRepository
import com.example.luma.data.remote.messaging.FcmRepository
import com.example.luma.data.remote.messaging.FcmResult
import com.example.luma.data.remote.osmr.OsmrApi
import com.example.luma.data.remote.photon.PhotonApi
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class AppContainer(context: Context) {

    // Scope to launch coroutine where there is no predifined scopes
    val appScope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Main) }

    private val db by lazy { FirebaseFirestore.getInstance() }
    private val auth by lazy { FirebaseAuth.getInstance() }

    private val messaging by lazy { FirebaseMessaging.getInstance() }

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor { chain ->
                chain.proceed(
                    chain.request().newBuilder()
                        .header(
                            "User-Agent",
                            "Luma/1.0 (student project; hannaantoine2002@gmail.com)"
                        )
                        .build()
                )
            }
            .build()
    }


    private val photonApi: PhotonApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://photon.komoot.io/")
            .client(httpClient)
            .addConverterFactory(
                Json {
                    ignoreUnknownKeys = true
                }.asConverterFactory("application/json".toMediaType())
            )
            .build()
            .create(PhotonApi::class.java)
    }

    private val osmrApi: OsmrApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://routing.openstreetmap.de/")
            .client(httpClient)
            .addConverterFactory(
                Json {
                    ignoreUnknownKeys = true
                }.asConverterFactory("application/json".toMediaType())
            )
            .build()
            .create(OsmrApi::class.java)
    }


    val locationRepository by lazy { LocationRepository(context.applicationContext, appScope) }

    val headingRepository by lazy { HeadingRepository(context.applicationContext) }

    val mapRepository by lazy { MapRepository(photonApi, osmrApi, locationRepository) }

    val authRepository by lazy {  AuthRepository(db, auth) }

    val guardiansRepository by lazy { GuardiansRepository(db, authRepository, appScope, context.applicationContext) }

    val walkRepository by lazy {  WalkRepository(authRepository, locationRepository, guardiansRepository, mapRepository, appScope, db, osmrApi) }

    val settingsRepository by lazy { SettingsRepository(context.applicationContext) }

    val fcmRepository by lazy { FcmRepository(authRepository, db, messaging) }

    fun initialize(){
        appScope.launch {
            authRepository.authState.collect { authState ->
                when (authState) {
                    is AuthState.Authenticated -> {
                        walkRepository.recoverActiveWalk()
                    }

                    is AuthState.Unauthenticated -> {
                        walkRepository.clearActiveWalk()
                    }

                    is AuthState.Loading -> {
                        // Wait for authentication to resolve
                    }

                    is AuthState.Error -> {
                        // Wait for authentication to resolve
                    }
                }
            }
        }

        appScope.launch {
            fcmRepository.registerDeviceUpdates().collect { result ->
                when(result){
                    is FcmResult.Success -> {

                    }
                    is FcmResult.Failed -> {

                    }
                    is FcmResult.NotSignedIn -> {

                    }
                }
            }
        }
    }
}
