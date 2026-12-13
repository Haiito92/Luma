package com.example.luma.ui.followSos

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Sos
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.luma.R
import com.example.luma.data.local.map.route.Route
import com.example.luma.ui.app.LumaAppPreviewScaffold
import com.example.luma.ui.theme.LumaTheme
import com.example.luma.utils.formatDistance
import com.example.luma.utils.formatDuration
import com.example.luma.utils.toBoundingBox
import com.example.luma.utils.toGeoJson
import com.example.luma.utils.toPointGeoJson
import org.maplibre.compose.camera.CameraFit
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.expressions.dsl.image
import org.maplibre.compose.expressions.value.SymbolAnchor
import org.maplibre.compose.layers.CircleLayer
import org.maplibre.compose.layers.LineLayer
import org.maplibre.compose.layers.SymbolLayer
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.map.rememberMapState
import org.maplibre.compose.sources.GeoJsonData
import org.maplibre.compose.sources.rememberGeoJsonSource
import org.maplibre.compose.style.BaseStyle
import org.maplibre.compose.util.DpPadding

@Composable
fun FollowSosScreen(
    walkId: String,
    viewModel: FollowSosViewModel = viewModel(factory = FollowSosViewModelFactory)
) {

    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(walkId) {
        viewModel.observeWalk(walkId)
    }

    FollowSosContent(state)
}

@Composable
fun FollowSosContent(
    state: FollowSosUiState
) {

    val walk = state.walkOrNull()
    val mapLibreState =
        rememberMapState(baseStyle = BaseStyle.Uri("https://tiles.openfreemap.org/styles/liberty")
        ){
            if(walk != null){
                // Route layer
                val routeSource = rememberGeoJsonSource(
                    GeoJsonData.JsonString(walk.route.toGeoJson())
                )

                LineLayer(id = "route", source = routeSource,
                    width = const(4.dp), color = const(MaterialTheme.colorScheme.primary))

                // destination pin

                val destinationSource = rememberGeoJsonSource(
                    GeoJsonData.JsonString(walk.destination.latLng.toPointGeoJson())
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

                // user location dots
                val walkerSource = rememberGeoJsonSource(
                    GeoJsonData.JsonString(walk.walkerLocation.toPointGeoJson())
                )
                CircleLayer(id = "user-dot-outline", source = walkerSource,
                    radius = const(10.dp), color = const(MaterialTheme.colorScheme.background))
                CircleLayer(id = "user-dot", source = walkerSource,
                    radius = const(7.dp), color = const(MaterialTheme.colorScheme.primary))
            }
        }

    LaunchedEffect(mapLibreState, walk) {
        if (walk != null &&  walk.route.points.size >= 2) {
            mapLibreState.animateCameraToBounds(
                boundingBox = walk.route.toBoundingBox(),
                fit = CameraFit(
                    fitPadding = DpPadding(
                        left = 32.dp,
                        top = 120.dp,
                        right = 32.dp,
                        bottom = 220.dp
                    )
                )
            )
        }
    }

    MaplibreMap(state = mapLibreState,  modifier = Modifier
        .fillMaxWidth()
        .fillMaxHeight(),
    ){
        if (walk != null) {
            SosRouteCard(
                route = walk.route,
                walk.sosActive,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(16.dp)
            )
        }
    }
}

@Composable
fun SosRouteCard(
    route: Route,
    sosActive: Boolean,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if(sosActive){
                 // SOS status
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Sos,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )

                    Text(
                        text = "Emergency in progress",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                HorizontalDivider()
            }
//

            // Route distance
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Total route distance",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Text(
                        text = formatDistance(route.distanceMeters),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Icon(
                    imageVector = Icons.Default.Route,
                    contentDescription = null,
                    modifier = Modifier.size(32.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            HorizontalDivider()

            // Estimated duration
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Estimated travel time",
                    style = MaterialTheme.typography.bodyMedium
                )

                Text(
                    text = formatDuration(route.durationSeconds),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Preview
@Composable
fun FollowingCourseScreenPreview() {
    LumaTheme {
        LumaAppPreviewScaffold {
            FollowSosContent(state = FollowSosUiState.Loading)
        }
    }
}