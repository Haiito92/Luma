package com.example.luma.ui.map.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.luma.data.local.Place
import com.example.luma.data.local.Route
import com.example.luma.data.local.UserLocation
import com.example.luma.utils.toBoundingBox
import com.example.luma.utils.toGeoJson
import com.example.luma.utils.toPointGeoJson
import org.maplibre.compose.camera.CameraFit
import org.maplibre.compose.camera.CameraUpdate
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.layers.CircleLayer
import org.maplibre.compose.layers.LineLayer
import org.maplibre.compose.map.MapState
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.map.rememberMapState
import org.maplibre.compose.sources.GeoJsonData
import org.maplibre.compose.sources.rememberGeoJsonSource
import org.maplibre.compose.style.BaseStyle
import org.maplibre.compose.util.DpPadding
import org.maplibre.spatialk.geojson.Position

@Composable
fun LumaMap(
    route: Route?,
    destination: Place?,
    userLocation: UserLocation?,
    modifier: Modifier = Modifier,
    content: @Composable (MapState) -> Unit
) {
    val mapState = rememberMapState(
        baseStyle = BaseStyle.Uri(
            "https://tiles.openfreemap.org/styles/liberty"
        )
    ) {
        // Route layer
        val routeSource = rememberGeoJsonSource(
            GeoJsonData.JsonString(route.toGeoJson())
        )

        LineLayer(
            id = "route",
            source = routeSource,
            width = const(4.dp),
            color = const(MaterialTheme.colorScheme.primary)
        )

        // Destination marker
        val destinationSource = rememberGeoJsonSource(
            GeoJsonData.JsonString(destination?.latLng.toPointGeoJson())
        )

        CircleLayer(
            id = "destination-dot-outline",
            source = destinationSource,
            radius = const(10.dp),
            color = const(MaterialTheme.colorScheme.background)
        )

        CircleLayer(
            id = "destination-dot",
            source = destinationSource,
            radius = const(7.dp),
            color = const(MaterialTheme.colorScheme.tertiary)
        )

        // User location marker
        val userSource = rememberGeoJsonSource(
            GeoJsonData.JsonString(userLocation.toGeoJson())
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

    LaunchedEffect(mapState, route, hasLocation) {
        if (route != null && route.points.size >= 2) {
            mapState.animateCameraToBounds(
                boundingBox = route.toBoundingBox(),
                fit = CameraFit(
                    fitPadding = DpPadding(
                        left = 32.dp,
                        top = 120.dp,
                        right = 32.dp,
                        bottom = 220.dp
                    )
                )
            )
        } else {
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