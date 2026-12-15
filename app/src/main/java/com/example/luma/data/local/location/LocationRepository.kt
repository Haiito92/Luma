package com.example.luma.data.local.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UserLocation(
    val latLng: LatLng,
    val accuracy: Float
)

data class DebugLocationPreset(
    val label: String,
    val latLng: LatLng
)

class LocationRepository(private val context: Context, private val appScope: CoroutineScope) {

    private val client = LocationServices.getFusedLocationProviderClient(context)

    val berlinDebugPreset = DebugLocationPreset("Berlin (Tiergarten)", LatLng(52.5163, 13.3777))

    private val _gpsLocation = MutableStateFlow<UserLocation?>(null)

    private val _debugLocation = MutableStateFlow<DebugLocationPreset?>(null)
    val debugLocation: StateFlow<DebugLocationPreset?> = _debugLocation.asStateFlow()

    private val _debugLocationVersion = MutableStateFlow(0)
    val debugLocationVersion: StateFlow<Int> = _debugLocationVersion.asStateFlow()

    val userLocation: StateFlow<UserLocation?> = combine(_gpsLocation, _debugLocation) { gps, debug ->
        debug?.let { UserLocation(it.latLng, accuracy = 5.0f) } ?: gps
    }.stateIn(
        scope = appScope,
        started = SharingStarted.Eagerly,
        initialValue = null
    )

    init {
        appScope.launch {
            locationUpdates().collect { location ->
                _gpsLocation.value = location
            }
        }
    }

    fun enableBerlinDebugLocation() {
        _debugLocation.value = berlinDebugPreset
        _debugLocationVersion.update { it + 1 }
    }

    fun clearDebugLocation() {
        _debugLocation.value = null
        _debugLocationVersion.update { it + 1 }
    }

    private fun locationUpdates(): Flow<UserLocation> = callbackFlow {

        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED

        if(!granted) { close(); return@callbackFlow }

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5_000).build()
        val callback = object : LocationCallback(){
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { trySend(UserLocation(LatLng(it.latitude, it.longitude), it.accuracy)) }
            }
        }

        client.requestLocationUpdates(request, callback, Looper.getMainLooper())
        awaitClose { client.removeLocationUpdates(callback) }
    }
}