package com.example.udukaart

import org.junit.Assert.*
import org.junit.Test

class MapLayersTest {

    @Test
    fun emptyRoute() {
        assertTrue(
            simplifyRoute(emptyList(), 2.0).isEmpty()
        )
    }

    @Test
    fun singlePoint() {
        val points = listOf(
            GeoPoint(59.0, 24.0)
        )

        assertEquals(
            points,
            simplifyRoute(points, 2.0)
        )
    }

    @Test
    fun straightRouteIsSimplified() {
        val points = listOf(
            GeoPoint(59.0, 24.0),
            GeoPoint(59.001, 24.0),
            GeoPoint(59.002, 24.0)
        )

        assertEquals(
            listOf(points.first(), points.last()),
            simplifyRoute(points, 2.0)
        )
    }

    @Test
    fun cornerIsPreserved() {
        val points = listOf(
            GeoPoint(59.0, 24.0),
            GeoPoint(59.001, 24.001),
            GeoPoint(59.002, 24.0)
        )

        assertEquals(
            points,
            simplifyRoute(points, 2.0)
        )
    }

    @Test
    fun toleranceDependsOnZoom() {
        assertTrue(
            routeTolerance(12f) >
                    routeTolerance(18f)
        )
    }

    @Test
    fun smallRouteUsesPolyline() {
        assertEquals(
            MapLayerType.POLYLINE,
            routeLayerType(10000)
        )
    }

    @Test
    fun largeRouteUsesTiles() {
        assertEquals(
            MapLayerType.TILE,
            routeLayerType(10001)
        )
    }

    @Test
    fun fogIsBelowOtherLayers() {
        assertTrue(
            FOG_Z_INDEX < DISTRICT_Z_INDEX
        )

        assertTrue(
            FOG_Z_INDEX < ROUTE_Z_INDEX
        )
    }

    @Test
    fun emptyDistrict() {
        assertTrue(
            districtHull(emptyList()).isEmpty()
        )
    }

    @Test
    fun districtHullHasFourCorners() {
        val segments = listOf(
            SegmentEntity(
                id = 1L,
                wayId = 1L,
                lengthMeters = 100.0,
                startLat = 59.0,
                startLon = 24.0,
                endLat = 59.0,
                endLon = 24.001
            ),
            SegmentEntity(
                id = 2L,
                wayId = 1L,
                lengthMeters = 100.0,
                startLat = 59.001,
                startLon = 24.0,
                endLat = 59.001,
                endLon = 24.001
            )
        )

        assertEquals(
            4,
            districtHull(segments).size
        )
    }
}