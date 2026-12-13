package com.example.luma.utils

import com.example.luma.data.local.location.LatLng
import com.example.luma.data.local.map.route.LightingStatus
import com.example.luma.data.local.map.route.RoadLighting
import com.example.luma.data.local.map.route.RoadMatchResult
import com.example.luma.data.local.map.route.Route
import com.example.luma.data.local.map.usecase.CalculateRouteLightingUseCase
import org.junit.Assert.assertEquals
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

        // Approximately 11 metres north of the road.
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

        // Act
        val result = calculateRouteLightingUseCase.calculateRouteLighting(route, roads)

        // Assert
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
        // Arrange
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

        // Act
        val result = calculateRouteLightingUseCase.calculateRouteLighting(route, roads)

        // Assert
        assertTrue(result.litDistanceMeters > 0.0)
        assertTrue(result.unlitDistanceMeters > 0.0)

        assertEquals(0.0, result.unknownDistanceMeters, 0.01)

        assertEquals(50.0, result.litPercentage, 1.0)
        assertEquals(50.0, result.unlitPercentage, 1.0)
    }
}