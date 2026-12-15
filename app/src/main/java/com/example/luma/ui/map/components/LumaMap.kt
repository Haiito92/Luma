package com.example.luma.ui.map.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.example.luma.R
import com.example.luma.data.local.map.route.LightingStatus
import com.example.luma.data.local.map.route.Route
import com.example.luma.data.local.map.route.RouteLighting
import com.example.luma.data.local.location.UserLocation
import com.example.luma.utils.segmentsToGeoJson
import com.example.luma.utils.toBoundingBox
import com.example.luma.utils.toCombinedBoundingBox
import com.example.luma.utils.toGeoJson
import com.example.luma.utils.toMultiRouteGeoJson
import com.example.luma.utils.toPointGeoJson
import org.maplibre.compose.camera.CameraFit
import org.maplibre.compose.camera.CameraUpdate
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.expressions.dsl.image
import org.maplibre.compose.expressions.value.SymbolAnchor
import org.maplibre.compose.layers.CircleLayer
import org.maplibre.compose.layers.FillLayer
import org.maplibre.compose.layers.LineLayer
import org.maplibre.compose.layers.SymbolLayer
import org.maplibre.compose.map.MapState
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.map.rememberMapState
import org.maplibre.compose.sources.GeoJsonData
import org.maplibre.compose.sources.rememberGeoJsonSource
import org.maplibre.compose.style.BaseStyle
import org.maplibre.compose.util.DpPadding
import org.maplibre.spatialk.geojson.Position
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun LumaMap(
    route: Route?,
    walkInProgress: Boolean,
    userLocation: UserLocation?,
    heading: Float?,
    modifier: Modifier = Modifier,
    alternativeRoutes: List<Route> = emptyList(),
    routeLighting: RouteLighting? = null,
    cameraCenterTrigger: Int = 0,
    content: @Composable (MapState) -> Unit
) {
    val roundedHeading = heading?.roundToInt()
    val headingConeData = remember(userLocation?.latLng, roundedHeading) {
        if (userLocation != null && roundedHeading != null) {
            createHeadingConeGeoJson(
                latitude = userLocation.latLng.latitude,
                longitude = userLocation.latLng.longitude,
                heading = roundedHeading.toFloat()
            )
        } else {
            """{"type":"FeatureCollection","features":[]}"""
        }
    }
    val alternativeRoutesGeoJson = remember(alternativeRoutes) { alternativeRoutes.toMultiRouteGeoJson() }
    val routeGeoJson = remember(route) { route.toGeoJson() }
    val litSegmentsGeoJson = remember(routeLighting) { routeLighting.segmentsToGeoJson(LightingStatus.LIT) }
    val unlitSegmentsGeoJson = remember(routeLighting) { routeLighting.segmentsToGeoJson(LightingStatus.UNLIT) }
    val startGeoJson = remember(route?.start) { route?.start.toPointGeoJson() }
    val destinationGeoJson = remember(route?.destination) { route?.destination.toPointGeoJson() }
    val userGeoJson = remember(userLocation) { userLocation.toGeoJson() }

    val mapState = rememberMapState(
        baseStyle = BaseStyle.Uri(
            "https://tiles.openfreemap.org/styles/liberty"
        )
    ) {
        val alternativeRoutesSource = rememberGeoJsonSource(
            GeoJsonData.JsonString(alternativeRoutesGeoJson)
        )

        LineLayer(
            id = "alternative-routes",
            source = alternativeRoutesSource,
            width = const(4.dp),
            color = const(MaterialTheme.colorScheme.outline),
            opacity = const(0.6f)
        )

        val routeSource = rememberGeoJsonSource(
            GeoJsonData.JsonString(routeGeoJson)
        )

        LineLayer(
            id = "route",
            source = routeSource,
            width = const(5.dp),
            color = const(MaterialTheme.colorScheme.primary)
        )

        val litSource = rememberGeoJsonSource(
            GeoJsonData.JsonString(litSegmentsGeoJson)
        )

        LineLayer(
            id = "route-lit",
            source = litSource,
            width = const(5.dp),
            color = const(MaterialTheme.colorScheme.tertiary)
        )

        val unlitSource = rememberGeoJsonSource(
            GeoJsonData.JsonString(unlitSegmentsGeoJson)
        )

        LineLayer(
            id = "route-unlit",
            source = unlitSource,
            width = const(5.dp),
            color = const(MaterialTheme.colorScheme.error)
        )

        val startSource = rememberGeoJsonSource(
            GeoJsonData.JsonString(startGeoJson)
        )

        if(!walkInProgress){
            SymbolLayer(
                id = "start-pin",
                source = startSource,
                iconImage = image(
                    painterResource(R.drawable.ic_map_pin),
                    size = DpSize(36.dp, 44.dp),
                    drawAsSdf = true
                ),
                iconColor = const(MaterialTheme.colorScheme.primary),
                iconAnchor = const(SymbolAnchor.Bottom),
                iconAllowOverlap = const(true),
                iconIgnorePlacement = const(true)
            )
        }

        val destinationSource = rememberGeoJsonSource(
            GeoJsonData.JsonString(destinationGeoJson)
        )

        SymbolLayer(
            id = "destination-pin",
            source = destinationSource,
            iconImage = image(
                painterResource(R.drawable.ic_map_pin),
                size = DpSize(36.dp, 44.dp),
                drawAsSdf = true
            ),
            iconColor = const(MaterialTheme.colorScheme.tertiary),
            iconAnchor = const(SymbolAnchor.Bottom),
            iconAllowOverlap = const(true),
            iconIgnorePlacement = const(true)
        )

        val headingConeSource = rememberGeoJsonSource(
            GeoJsonData.JsonString(headingConeData)
        )

        FillLayer(
            id = "user-heading-cone",
            source = headingConeSource,
            color = const(MaterialTheme.colorScheme.primary),
            opacity = const(0.25f)
        )

        val userSource = rememberGeoJsonSource(
            GeoJsonData.JsonString(userGeoJson)
        )

        CircleLayer(
            id = "user-dot-outline",
            source = userSource,
            radius = const(10.dp),
            color = const(MaterialTheme.colorScheme.background)
        )

        CircleLayer(
            id = "user-dot",
            source = userSource,
            radius = const(7.dp),
            color = const(MaterialTheme.colorScheme.primary)
        )
    }

    val hasLocation = userLocation != null

    LaunchedEffect(mapState, route, alternativeRoutes.size, hasLocation, walkInProgress, cameraCenterTrigger) {
        if (!walkInProgress && route != null && route.points.size >= 2) {
            val combinedBounds = (listOf(route) + alternativeRoutes).toCombinedBoundingBox()
                ?: route.toBoundingBox()
            mapState.animateCameraToBounds(
                boundingBox = combinedBounds,
                fit = CameraFit(
                    fitPadding = DpPadding(
                        left = 64.dp,
                        top = 120.dp,
                        right = 64.dp,
                        bottom = 320.dp
                    )
                )
            )
        } else if (route == null) {
            userLocation?.let {
                mapState.animateCamera(
                    update = CameraUpdate(
                        center = Position(
                            latitude = it.latLng.latitude,
                            longitude = it.latLng.longitude
                        ),
                        zoom = 15.0
                    )
                )
            }
        }
    }

    MaplibreMap(
        state = mapState,
        modifier = modifier.fillMaxSize()
    ) {
        content(mapState)
    }
}

private fun createHeadingConeGeoJson(
    latitude: Double,
    longitude: Double,
    heading: Float,
    radiusMeters: Double = 25.0,
    halfAngleDegrees: Double = 30.0,
    segments: Int = 24
): String {
    val earthRadius = 6_371_000.0

    val lat1 = Math.toRadians(latitude)
    val lon1 = Math.toRadians(longitude)
    val angularDistance = radiusMeters / earthRadius

    fun destinationPoint(bearingDegrees: Double): Pair<Double, Double> {
        val bearing = Math.toRadians(bearingDegrees)

        val lat2 = asin(
            sin(lat1) * cos(angularDistance) +
                    cos(lat1) * sin(angularDistance) * cos(bearing)
        )

        val lon2 = lon1 + atan2(
            sin(bearing) * sin(angularDistance) * cos(lat1),
            cos(angularDistance) - sin(lat1) * sin(lat2)
        )

        return Math.toDegrees(lon2) to Math.toDegrees(lat2)
    }

    val coordinates = buildList {
        add(longitude to latitude)

        for (i in 0..segments) {
            val angle = heading - halfAngleDegrees +
                    (2.0 * halfAngleDegrees * i / segments)

            add(destinationPoint(angle))
        }

        add(longitude to latitude)
    }

    val coordinateJson = coordinates.joinToString(",") { (lon, lat) ->
        "[$lon,$lat]"
    }

    return """
        {
          "type": "Feature",
          "geometry": {
            "type": "Polygon",
            "coordinates": [[
              $coordinateJson
            ]]
          },
          "properties": {}
        }
    """.trimIndent()
}