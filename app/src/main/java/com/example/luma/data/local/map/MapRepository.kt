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
import com.example.luma.data.local.map.route.toStreetLampLocation
import com.example.luma.data.local.map.usecase.CalculateRouteLightingUseCase
import com.example.luma.data.remote.osmr.OsmrApi
import com.example.luma.data.remote.osmr.OsrmResponse
import com.example.luma.data.remote.overpass.OverpassApi
import com.example.luma.data.remote.overpass.OverpassResponse
import com.example.luma.data.remote.photon.PhotonApi
import com.example.luma.utils.buildCorridorBoundingBoxes
import com.example.luma.utils.computePerpendicularViaPoints
import com.example.luma.utils.distanceBetween
import com.example.luma.utils.hasBacktrackingSpur
import com.example.luma.utils.isDistinctRoute
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.IOException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import kotlin.time.Duration.Companion.milliseconds


class MapRepository(
    private val photonApi: PhotonApi,
    private val osmrApi: OsmrApi,
    private val overpassApi: OverpassApi,
    private val calculateRouteLightingUseCase: CalculateRouteLightingUseCase,
    private val locationRepository: LocationRepository)
{
    private data class LightingDataset(
        val roads: List<RoadLighting>,
        val streetLamps: List<LatLng>,
        val fetchedAtMs: Long
    )

    private val lightingCacheLock = Any()
    private val lightingCache = LinkedHashMap<String, LightingDataset>()
    private val overpassJson = Json { ignoreUnknownKeys = true }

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

    suspend fun route(from: LatLng, to: LatLng): RouteResult {
        val coordinates = "${from.longitude},${from.latitude};${to.longitude},${to.latitude}"

        return try {
            val response = osmrApi.route(coordinates)
            val routes = parseOsrmRoutes(from, to, response)
            val primaryRoute = routes.firstOrNull() ?: return RouteResult.NoRoute
            RouteResult.Success(
                route = primaryRoute,
                alternatives = routes.take(MAX_ALTERNATIVE_ROUTES)
            )
        } catch (e: IOException) {
            Log.e("Routing", e.message, e)
            RouteResult.NoConnection
        } catch (e: HttpException) {
            Log.e("Routing", e.message, e)
            RouteResult.ServiceUnavailable
        } catch (e: SerializationException) {
            Log.e("Routing", e.message, e)
            RouteResult.ServiceUnavailable
        } catch (e: Exception) {
            Log.e("Routing", e.message, e)
            RouteResult.ServiceUnavailable
        }
    }

    suspend fun routeCandidates(from: LatLng, to: LatLng): RouteResult {
        val directCoordinates = "${from.longitude},${from.latitude};${to.longitude},${to.latitude}"

        return try {
            val directResponse = osmrApi.route(directCoordinates, alternatives = true)
            val directRoutes = parseOsrmRoutes(from, to, directResponse)
            if (directRoutes.isEmpty()) return RouteResult.NoRoute

            val viaRoutes = if (distanceBetween(from, to) >= MIN_MULTI_ROUTE_DISTANCE_METERS) {
                val viaPoints = computePerpendicularViaPoints(from, to)
                if (viaPoints.isEmpty()) {
                    emptyList()
                } else {
                    val shortestDistance = directRoutes.minOf { it.distanceMeters }.coerceAtLeast(1.0)
                    coroutineScope {
                        viaPoints.map { via ->
                            val viaCoords = "${from.longitude},${from.latitude};${via.longitude},${via.latitude};${to.longitude},${to.latitude}"
                            async {
                                runCatching { osmrApi.route(viaCoords, alternatives = false) }.getOrNull()
                            }
                        }
                            .mapNotNull { it.await() }
                            .flatMap { parseOsrmRoutes(from, to, it) }
                            .filter { it.distanceMeters <= shortestDistance * 1.65 && !hasBacktrackingSpur(it.points) }
                    }
                }
            } else {
                emptyList()
            }

            val accepted = mutableListOf<Route>()
            val sortedPool = directRoutes.sortedBy { it.durationSeconds } +
                viaRoutes.sortedBy { it.durationSeconds }

            for (candidate in sortedPool) {
                if (accepted.size >= MAX_ALTERNATIVE_ROUTES) break
                if (isDistinctRoute(candidate, accepted)) {
                    accepted.add(candidate)
                }
            }

            val primaryRoute = accepted.firstOrNull() ?: directRoutes.first()
            RouteResult.Success(
                route = primaryRoute,
                alternatives = accepted.ifEmpty { listOf(primaryRoute) }
            )
        } catch (e: IOException) {
            Log.e("Routing", e.message, e)
            RouteResult.NoConnection
        } catch (e: HttpException) {
            Log.e("Routing", e.message, e)
            RouteResult.ServiceUnavailable
        } catch (e: SerializationException) {
            Log.e("Routing", e.message, e)
            RouteResult.ServiceUnavailable
        } catch (e: Exception) {
            Log.e("Routing", e.message, e)
            RouteResult.ServiceUnavailable
        }
    }

    private fun parseOsrmRoutes(
        from: LatLng,
        to: LatLng,
        response: OsrmResponse
    ): List<Route> {
        Log.d("Routing", "Received ${response.routes.size} routes")
        return response.routes.map { osrmRoute ->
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
    }

    suspend fun getLightingData(
        bounds: BoundingBox
    ): List<RoadLighting> {
        val bbox = "${bounds.south},${bounds.west},${bounds.north},${bounds.east}"

        val query = """
            [out:json][timeout:12];
            way["highway"]["lit"]($bbox);
            out geom;
        """.trimIndent()

        val centerLon = (bounds.west + bounds.east) / 2.0
        val response = queryOverpassWithFallback(query, centerLon)

        return response.elements.mapNotNull { element ->
            element.toRoadLighting()
        }
    }

    suspend fun computeLightingForRoutes(
        routes: List<Route>
    ): List<RouteWithLighting> {
        if (routes.isEmpty()) return emptyList()

        val dataset = try {
            getLightingDatasetForRoutes(routes)
        } catch (e: IOException) {
            Log.e("Routing", "Overpass connection failed", e)
            null
        } catch (e: HttpException) {
            Log.e("Routing", "Overpass HTTP error", e)
            null
        } catch (e: SerializationException) {
            Log.e("Routing", "Overpass response could not be parsed", e)
            null
        } catch (e: Exception) {
            Log.e("Routing", "Overpass unexpected failure", e)
            null
        } ?: return routes.map { RouteWithLighting(it, LightingResult.Unavailable) }

        return withContext(Dispatchers.Default) {
            routes.map { route ->
                val routeLighting = calculateRouteLightingUseCase.calculateRouteLighting(
                    route = route,
                    roads = dataset.roads,
                    streetLamps = dataset.streetLamps
                )
                RouteWithLighting(
                    route = route,
                    lightingResult = LightingResult.Available(routeLighting)
                )
            }
        }
    }

    suspend fun routeWithLighting(
        from: LatLng,
        to: LatLng
    ): RouteWithLightingResult {
        return when (val routeResult = route(from, to)) {
            is RouteResult.Success -> {
                val scored = computeLightingForRoutes(listOf(routeResult.route)).first()
                RouteWithLightingResult.Success(scored)
            }

            is RouteResult.NoRoute ->
                RouteWithLightingResult.NoRoute

            is RouteResult.NoConnection ->
                RouteWithLightingResult.NoConnection

            is RouteResult.ServiceUnavailable ->
                RouteWithLightingResult.ServiceUnavailable
        }
    }

    private suspend fun getLightingDatasetForRoutes(routes: List<Route>): LightingDataset {
        val boxes = routes
            .flatMap { buildCorridorBoundingBoxes(it.points, maxBoxes = 4) }
            .distinctBy {
                "${(it.south * 500).toInt()}_${(it.west * 500).toInt()}_${(it.north * 500).toInt()}_${(it.east * 500).toInt()}"
            }
            .take(MAX_QUERY_BOXES)

        val cacheKey = boxes
            .map { "${(it.south * 200).toInt()}:${(it.west * 200).toInt()}:${(it.north * 200).toInt()}:${(it.east * 200).toInt()}" }
            .sorted()
            .joinToString("|")

        val now = System.currentTimeMillis()
        synchronized(lightingCacheLock) {
            val cached = lightingCache[cacheKey]
            if (cached != null && now - cached.fetchedAtMs <= LIGHTING_CACHE_TTL_MS) {
                return cached
            }
        }

        val statements = boxes.joinToString("") { box ->
            val b = "${box.south},${box.west},${box.north},${box.east}"
            """way["highway"]["lit"]($b);node["highway"="street_lamp"]($b);node["man_made"="street_lamp"]($b);"""
        }
        val query = "[out:json][timeout:10];($statements);out geom;"

        val referenceLon = boxes.firstOrNull()?.west ?: 0.0
        val response = queryOverpassWithFallback(query, referenceLon)

        val dataset = withContext(Dispatchers.Default) {
            LightingDataset(
                roads = response.elements.mapNotNull { it.toRoadLighting() },
                streetLamps = response.elements.mapNotNull { it.toStreetLampLocation() },
                fetchedAtMs = System.currentTimeMillis()
            )
        }

        synchronized(lightingCacheLock) {
            if (lightingCache.size >= MAX_CACHE_ENTRIES) {
                val oldestKey = lightingCache.keys.firstOrNull()
                if (oldestKey != null) lightingCache.remove(oldestKey)
            }
            lightingCache[cacheKey] = dataset
        }

        return dataset
    }

    private suspend fun queryOverpassWithFallback(
        query: String,
        referenceLon: Double
    ): OverpassResponse {
        val mirrors = if (referenceLon > 60.0) {
            ASIA_OVERPASS_MIRRORS
        } else {
            DEFAULT_OVERPASS_MIRRORS
        }

        var lastException: Exception? = null
        for (mirrorUrl in mirrors) {
            try {
                val rawBody = overpassApi.query(url = mirrorUrl, query = query).use { it.string() }
                if (rawBody.trimStart().startsWith("<")) {
                    Log.w("Routing", "Overpass mirror returned XML ($mirrorUrl): ${rawBody.take(180)}")
                    lastException = IOException("Overpass XML response")
                    continue
                }
                return overpassJson.decodeFromString(OverpassResponse.serializer(), rawBody)
            } catch (e: IOException) {
                Log.w("Routing", "Overpass mirror failed ($mirrorUrl): ${e.message}")
                lastException = e
            } catch (e: HttpException) {
                Log.w("Routing", "Overpass mirror HTTP ${e.code()} ($mirrorUrl)")
                lastException = e
            } catch (e: SerializationException) {
                Log.w("Routing", "Overpass mirror returned non-JSON ($mirrorUrl): ${e.message}")
                lastException = e
            }
        }
        throw lastException ?: IOException("All Overpass mirrors failed")
    }

    private companion object {
        const val MAX_ALTERNATIVE_ROUTES = 3
        const val MAX_QUERY_BOXES = 6
        const val MIN_MULTI_ROUTE_DISTANCE_METERS = 180.0
        const val LIGHTING_CACHE_TTL_MS = 10 * 60 * 1000L
        const val MAX_CACHE_ENTRIES = 20
        val DEFAULT_OVERPASS_MIRRORS = listOf(
            "https://overpass.private.coffee/api/interpreter",
            "https://maps.mail.ru/osm/tools/overpass/api/interpreter",
            "https://maps.vk.com/osm/tools/overpass/api/interpreter",
            "https://overpass-api.de/api/interpreter"
        )
        val ASIA_OVERPASS_MIRRORS = listOf(
            "https://overpass.osm.jp/api/interpreter",
            "https://overpass.private.coffee/api/interpreter",
            "https://maps.mail.ru/osm/tools/overpass/api/interpreter",
            "https://overpass-api.de/api/interpreter"
        )
    }
}
