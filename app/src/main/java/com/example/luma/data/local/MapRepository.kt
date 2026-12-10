package com.example.luma.data.local

import android.location.Location
import android.util.Log
import com.example.luma.data.local.location.LatLng
import com.example.luma.data.local.location.LocationRepository
import com.example.luma.data.remote.osmr.OsmrApi
import com.example.luma.data.remote.photon.PhotonApi
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.IOException
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import kotlin.time.Duration.Companion.milliseconds


class MapRepository(
    private val photonApi: PhotonApi,
    private val osmrApi: OsmrApi,
    private val locationRepository: LocationRepository)
{

    fun isSearchable(query: String): Boolean = query.trim().length >= 1

    suspend fun search(query: String): SearchResult {
        if (!isSearchable(query)) return SearchResult.Success(emptyList())

        return try {
            val userLocation = withTimeoutOrNull(3_000.milliseconds) {
                locationRepository.userLocation
                    .filterNotNull()
                    .first()
            }

            if (userLocation == null) {
                return SearchResult.NoUserLocation
            }

            val trimmed = query.trim()
            val response = photonApi.search(
                trimmed,
                lat = userLocation.latLng.latitude,
                lon = userLocation.latLng.longitude
            )

            val filtered = response.features.mapNotNull { feature ->
                val name = feature.properties.name ?: return@mapNotNull null

                val label = listOfNotNull(name, feature.properties.city, feature.properties.country)
                    .joinToString(", ")

                Place(
                    name = label,
                    latLng = LatLng(
                        feature.geometry.coordinates[1],
                        feature.geometry.coordinates[0]
                    )
                )
            }

            val currentLocation = Location("").apply {
                latitude = userLocation.latLng.latitude
                longitude = userLocation.latLng.longitude
            }

            val sorted = filtered
                .sortedBy { place ->
                    val resultsLocation = Location("").apply {
                        latitude = place.latLng.latitude
                        longitude = place.latLng.longitude
                    }

                    currentLocation.distanceTo(resultsLocation)
                }

            SearchResult.Success(sorted)

        } catch (e: IOException) {
            Log.e("Search", "No connection", e)
            SearchResult.NoConnection
        } catch (e: HttpException) {
            val body = e.response()?.errorBody()?.string()
            Log.e("Search", "HTTP ${e.code()}: $body", e)
            SearchResult.ServiceUnavailable
        } catch (e: SerializationException) {
            Log.e("Search", "Bad JSON", e)
            SearchResult.ServiceUnavailable
        }
    }

    suspend fun route(from: LatLng, to: LatLng): RouteResult{
        val coordinates = "${from.longitude},${from.latitude};${to.longitude},${to.latitude}"

        return try {
            val response = osmrApi.route(coordinates)
            val best = response.routes.firstOrNull() ?: return RouteResult.NoRoute

            val steps = best.legs.flatMap { leg ->
                leg.steps.map { step ->
                    RouteStep(
                        distanceMeters = step.distance,
                        durationSeconds = step.duration,
                        streetName = step.name,
                        maneuverType = step.maneuver.type,
                        maneuverModifier = step.maneuver.modifier,
                        location = LatLng(
                            step.maneuver.location[1],
                            step.maneuver.location[0]
                        )
                    )
                }
            }

            return RouteResult.Success(Route(
                start = from,
                destination = to,
                points = best.geometry.coordinates.map {
                    LatLng(
                        latitude = it[1],
                        longitude = it[0]
                    )
                },
                distanceMeters = best.distance,
                durationSeconds = best.duration,
                steps = steps
            ))

        } catch (e: IOException) {
            RouteResult.NoConnection
        } catch (e: HttpException) {
            RouteResult.ServiceUnavailable
        } catch (e: SerializationException) {
            RouteResult.ServiceUnavailable
        }

    }
}