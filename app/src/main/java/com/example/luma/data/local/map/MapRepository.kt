package com.example.luma.data.local.map

import android.location.Location
import android.util.Log
import com.example.luma.data.local.location.LatLng
import com.example.luma.data.local.location.LocationRepository
import com.example.luma.data.local.map.route.RoadLighting
import com.example.luma.data.local.map.route.Route
import com.example.luma.data.local.map.route.RouteLighting
import com.example.luma.data.local.map.route.RouteStep
import com.example.luma.data.local.map.route.RouteWithLighting
import com.example.luma.data.local.map.route.toRoadLighting
import com.example.luma.data.local.map.usecase.CalculateRouteLightingUseCase
import com.example.luma.data.remote.osmr.OsmrApi
import com.example.luma.data.remote.overpass.OverpassApi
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
    private val overpassApi: OverpassApi,
    private val calculateRouteLightingUseCase: CalculateRouteLightingUseCase,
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

            Log.d(
                "Routing",
                "Received ${response.routes.size} routes"
            )

            response.routes.forEachIndexed { index, route ->
                Log.d(
                    "Routing",
                    "Route $index: distance=${route.distance}, duration=${route.duration}"
                )
            }

            val routes = response.routes.map { osrmRoute ->
                val steps = osrmRoute.legs.flatMap { leg ->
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

                Route(
                    start = from,
                    destination = to,
                    points = osrmRoute.geometry.coordinates.map {
                        LatLng(
                            latitude = it[1],
                            longitude = it[0]
                        )
                    },
                    distanceMeters = osrmRoute.distance,
                    durationSeconds = osrmRoute.duration,
                    steps = steps
                )
            }

            val route = routes.firstOrNull()
                ?: return RouteResult.NoRoute

            return RouteResult.Success(route)

        } catch (e: IOException) {
            Log.e("Routing", e.message, e)
            RouteResult.NoConnection
        } catch (e: HttpException) {
            Log.e("Routing", e.message, e)
            RouteResult.ServiceUnavailable
        } catch (e: SerializationException) {
            Log.e("Routing", e.message, e)
            RouteResult.ServiceUnavailable
        }  catch (e: Exception){
            Log.e("Routing", e.message, e)
            RouteResult.ServiceUnavailable
        }

    }

    suspend fun getLightingData(
        bounds: BoundingBox
    ): List<RoadLighting> {
        val bbox = "${bounds.south},${bounds.west},${bounds.north},${bounds.east}"

        val query = """
    [out:json][timeout:60];
    way["highway"]($bbox);
    out geom;
""".trimIndent()

        val response = overpassApi.query(query)

        return response.elements.mapNotNull { element ->
            element.toRoadLighting()
        }
//
    }

    suspend fun routeWithLighting(
        from: LatLng,
        to: LatLng
    ): RouteWithLightingResult {

        return when (val routeResult = route(from, to)) {

            is RouteResult.Success -> {
                val route = routeResult.route

                val lightingResult = try {
                    val bounds = BoundingBox.fromPoints(route.points)
                    val roads = getLightingData(bounds)

                    LightingResult.Available(
                        calculateRouteLightingUseCase.calculateRouteLighting(
                            route = route,
                            roads = roads
                        )
                    )

                } catch (e: IOException) {
                    Log.e("Routing", "Overpass connection failed", e)
                    LightingResult.Unavailable

                } catch (e: HttpException) {
                    Log.e("Routing", "Overpass HTTP error", e)
                    LightingResult.Unavailable

                } catch (e: SerializationException) {
                    Log.e("Routing", "Overpass response could not be parsed", e)
                    LightingResult.Unavailable
                }

                RouteWithLightingResult.Success(
                    RouteWithLighting(
                        route = route,
                        lightingResult = lightingResult
                    )
                )
            }

            is RouteResult.NoRoute ->
                RouteWithLightingResult.NoRoute

            is RouteResult.NoConnection ->
                RouteWithLightingResult.NoConnection

            is RouteResult.ServiceUnavailable ->
                RouteWithLightingResult.ServiceUnavailable
        }
    }

    private fun unknownLighting(route: Route): RouteLighting {
        return RouteLighting(
            litDistanceMeters = 0.0,
            unlitDistanceMeters = 0.0,
            unknownDistanceMeters = route.distanceMeters
        )
    }
}
