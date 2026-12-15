package com.example.luma.utils

import com.example.luma.data.local.location.LatLng
import com.example.luma.data.local.map.LightingResult
import com.example.luma.data.local.map.route.LightingStatus
import com.example.luma.data.local.map.route.RoadLighting
import com.example.luma.data.local.map.route.RoadMatchResult
import com.example.luma.data.local.map.route.Route
import com.example.luma.data.local.map.route.RouteLighting
import com.example.luma.data.local.map.route.RouteWithLighting
import com.example.luma.data.local.map.route.toRoadLighting
import com.example.luma.data.local.map.route.toStreetLampLocation
import com.example.luma.data.local.map.usecase.CalculateRouteLightingUseCase
import com.example.luma.data.remote.overpass.OverpassCoordinate
import com.example.luma.data.remote.overpass.OverpassElement
import com.example.luma.ui.map.findRecommendedLitRouteIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoUtilsTest {
    private val calculateRouteLightingUseCase = CalculateRouteLightingUseCase()

    @Test
    fun pointOnSegment_returnsZero() {
        val start = LatLng(48.4, -71.1)
        val end = LatLng(48.4, -71.099)

        val point = LatLng(48.4, -71.0995)

        val distance = distanceToSegment(point, start, end)

        assertEquals(0.0, distance, 0.1)
    }

    @Test
    fun pointBesideSegment_returnsExpectedDistance() {
        val start = LatLng(48.4, -71.1)
        val end = LatLng(48.4, -71.099)

        val point = LatLng(48.4001, -71.0995)

        val distance = distanceToSegment(point, start, end)

        assertEquals(11.12, distance, 0.5)
    }

    @Test
    fun pointBeyondEndpoint_returnsDistanceToEndpoint() {
        val start = LatLng(48.4, -71.1)
        val end = LatLng(48.4, -71.099)

        val point = LatLng(48.4, -71.0989)

        val distance = distanceToSegment(point, start, end)

        assertEquals(7.43, distance, 0.5)
    }

    @Test
    fun findClosestRoad_returnsLitRoad() {
        val road = RoadLighting(
            id = 1L,
            status = LightingStatus.LIT,
            points = listOf(
                LatLng(48.4, -71.1),
                LatLng(48.4, -71.099)
            )
        )

        val result = findClosestRoad(
            point = LatLng(48.4, -71.0995),
            roads = listOf(road)
        )

        assertTrue(result is RoadMatchResult.Found)

        result as RoadMatchResult.Found

        assertEquals(LightingStatus.LIT, result.status)
        assertEquals(0.0, result.distanceMeters, 0.1)
    }

    @Test
    fun findClosestRoad_returnsClosestRoad() {
        val litRoad = RoadLighting(
            id = 1L,
            status = LightingStatus.LIT,
            points = listOf(
                LatLng(48.4, -71.1),
                LatLng(48.4, -71.099)
            )
        )

        val unlitRoad = RoadLighting(
            id = 2L,
            status = LightingStatus.UNLIT,
            points = listOf(
                LatLng(48.4001, -71.1),
                LatLng(48.4001, -71.099)
            )
        )

        val result = findClosestRoad(
            point = LatLng(48.4001, -71.0995),
            roads = listOf(litRoad, unlitRoad)
        )

        assertTrue(result is RoadMatchResult.Found)

        result as RoadMatchResult.Found

        assertEquals(LightingStatus.UNLIT, result.status)
        assertEquals(0.0, result.distanceMeters, 0.1)
    }

    @Test
    fun findClosestRoad_returnsNotFoundWhenNoRoadsExist() {
        val result = findClosestRoad(
            point = LatLng(48.4, -71.1),
            roads = emptyList()
        )

        assertEquals(RoadMatchResult.NotFound, result)
    }

    @Test
    fun `calculateRouteLighting returns all distance as lit when route matches lit road`() {
        // Arrange
        val start = LatLng(48.4000, -71.1000)
        val end = LatLng(48.4000, -71.09864)

        val route = Route(
            start = start,
            destination = end,
            points = listOf(start, end),
            distanceMeters = 100.0,
            durationSeconds = 60.0,
            steps = emptyList()
        )

        val roads = listOf(
            RoadLighting(
                id = 1L,
                status = LightingStatus.LIT,
                points = listOf(start, end)
            )
        )

        val result = calculateRouteLightingUseCase.calculateRouteLighting(route, roads)

        assertTrue(result.litDistanceMeters > 0.0)
        assertEquals(0.0, result.unlitDistanceMeters, 0.01)
        assertEquals(0.0, result.unknownDistanceMeters, 0.01)

        assertEquals(
            100.0,
            result.litPercentage,
            0.1
        )
    }

    @Test
    fun `calculateRouteLighting correctly identifies lit and unlit sections`() {
        val start = LatLng(48.4000, -71.1000)
        val middle = LatLng(48.4000, -71.09932)
        val end = LatLng(48.4000, -71.09864)

        val route = Route(
            start = start,
            destination = end,
            points = listOf(start, middle, end),
            distanceMeters = 100.0,
            durationSeconds = 60.0,
            steps = emptyList()
        )

        val roads = listOf(
            RoadLighting(
                id = 1L,
                status = LightingStatus.LIT,
                points = listOf(start, middle)
            ),
            RoadLighting(
                id = 2L,
                status = LightingStatus.UNLIT,
                points = listOf(middle, end)
            )
        )

        val result = calculateRouteLightingUseCase.calculateRouteLighting(route, roads)

        assertTrue(result.litDistanceMeters > 0.0)
        assertTrue(result.unlitDistanceMeters > 0.0)

        assertEquals(0.0, result.unknownDistanceMeters, 0.01)

        assertEquals(50.0, result.litPercentage, 1.0)
        assertEquals(50.0, result.unlitPercentage, 1.0)
        assertEquals(listOf(LightingStatus.LIT, LightingStatus.UNLIT), result.segments.map { it.status })
    }

    @Test
    fun `calculateRouteLighting marks unknown sections near active street lamps as lit`() {
        val start = LatLng(48.4000, -71.1000)
        val end = LatLng(48.4000, -71.0994)

        val route = Route(
            start = start,
            destination = end,
            points = listOf(start, end),
            distanceMeters = 45.0,
            durationSeconds = 30.0,
            steps = emptyList()
        )

        val lamps = listOf(
            LatLng(48.40005, -71.0998),
            LatLng(48.40005, -71.0995)
        )

        val result = calculateRouteLightingUseCase.calculateRouteLighting(
            route = route,
            roads = emptyList(),
            streetLamps = lamps
        )

        assertTrue(result.litPercentage > 95.0)
        assertEquals(0.0, result.unlitDistanceMeters, 0.01)
    }

    @Test
    fun `overpassMappers handle extended lit tags and active street lamps`() {
        val geometry = listOf(
            OverpassCoordinate(48.4, -71.1),
            OverpassCoordinate(48.401, -71.1)
        )

        assertEquals(
            LightingStatus.LIT,
            OverpassElement("way", 1L, tags = mapOf("lit" to "sunset-sunrise"), geometry = geometry)
                .toRoadLighting()?.status
        )
        assertEquals(
            LightingStatus.LIT,
            OverpassElement("way", 2L, tags = mapOf("lit" to "24/7"), geometry = geometry)
                .toRoadLighting()?.status
        )
        assertEquals(
            LightingStatus.LIT,
            OverpassElement("way", 3L, tags = mapOf("lit" to "automatic"), geometry = geometry)
                .toRoadLighting()?.status
        )
        assertEquals(
            LightingStatus.UNLIT,
            OverpassElement("way", 4L, tags = mapOf("lit" to "disused"), geometry = geometry)
                .toRoadLighting()?.status
        )

        val activeLamp = OverpassElement(
            type = "node",
            id = 10L,
            lat = 48.4,
            lon = -71.1,
            tags = mapOf("highway" to "street_lamp")
        ).toStreetLampLocation()
        assertEquals(LatLng(48.4, -71.1), activeLamp)

        val brokenLamp = OverpassElement(
            type = "node",
            id = 11L,
            lat = 48.4,
            lon = -71.1,
            tags = mapOf("highway" to "street_lamp", "disused" to "yes")
        ).toStreetLampLocation()
        assertNull(brokenLamp)
    }

    @Test
    fun `isOffRoute detects deviation beyond threshold`() {
        val routePoints = listOf(
            LatLng(48.4000, -71.1000),
            LatLng(48.4000, -71.0980)
        )

        assertFalse(isOffRoute(LatLng(48.4001, -71.0990), routePoints, thresholdMeters = 35.0))
        assertTrue(isOffRoute(LatLng(48.4006, -71.0990), routePoints, thresholdMeters = 35.0))
    }

    @Test
    fun `buildCorridorBoundingBoxes covers route with compact padded boxes`() {
        val start = LatLng(48.4214, -71.0511)
        val end = LatLng(48.4205, -71.0451)
        val boxes = buildCorridorBoundingBoxes(listOf(start, end), maxBoxes = 4, paddingMeters = 45.0)

        assertTrue(boxes.isNotEmpty())
        assertTrue(boxes.any { start.latitude in it.south..it.north && start.longitude in it.west..it.east })
        assertTrue(boxes.any { end.latitude in it.south..it.north && end.longitude in it.west..it.east })
    }

    @Test
    fun `computePerpendicularViaPoints returns two opposite points for 800m trip and empty for short trip`() {
        val from = LatLng(48.4214, -71.0511)
        val far = LatLng(48.4205, -71.0451)
        val viaPoints = computePerpendicularViaPoints(from, far)

        assertEquals(2, viaPoints.size)
        assertTrue(distanceBetween(viaPoints[0], viaPoints[1]) > 200.0)

        val close = LatLng(48.4214, -71.0508)
        assertTrue(computePerpendicularViaPoints(from, close).isEmpty())
    }

    @Test
    fun `isDistinctRoute accepts parallel offset route and rejects duplicate`() {
        val start = LatLng(48.4214, -71.0511)
        val end = LatLng(48.4214, -71.0430)
        val base = Route(start, end, listOf(start, end), 600.0, 450.0, emptyList())
        val parallelMid = LatLng(48.4222, -71.0470)
        val parallel = Route(start, end, listOf(start, parallelMid, end), 680.0, 510.0, emptyList())

        assertFalse(isDistinctRoute(base, listOf(base)))
        assertTrue(isDistinctRoute(parallel, listOf(base)))
    }

    @Test
    fun `findRecommendedLitRouteIndex prefers better lit path when data is available`() {
        val start = LatLng(48.42, -71.05)
        val end = LatLng(48.42, -71.04)
        val fastRoute = Route(start, end, listOf(start, end), 700.0, 500.0, emptyList())
        val litRoute = Route(start, end, listOf(start, end), 850.0, 620.0, emptyList())

        val knownCandidates = listOf(
            RouteWithLighting(fastRoute, LightingResult.Available(RouteLighting(100.0, 600.0, 0.0))),
            RouteWithLighting(litRoute, LightingResult.Available(RouteLighting(750.0, 100.0, 0.0)))
        )
        assertEquals(1, findRecommendedLitRouteIndex(knownCandidates))

        val unknownCandidates = listOf(
            RouteWithLighting(fastRoute, LightingResult.Available(RouteLighting(0.0, 0.0, 700.0))),
            RouteWithLighting(litRoute, LightingResult.Available(RouteLighting(0.0, 0.0, 850.0)))
        )
        assertEquals(0, findRecommendedLitRouteIndex(unknownCandidates))
    }
}