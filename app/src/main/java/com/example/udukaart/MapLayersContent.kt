package com.example.udukaart

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.CameraPosition
import com.google.maps.android.compose.*

@Composable
fun UdukaartLayerMap(
    fogState: FogState,
    todayRoute: List<GeoPoint>,
    districtSegments: List<SegmentEntity>,
    modifier: Modifier = Modifier
) {
    val cameraState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(
            LatLng(59.4370, 24.7536),
            15f
        )
    }

    val provider = remember(fogState) {
        SimpleFogProvider(fogState)
    }

    val overlayState = remember {
        TileOverlayState()
    }

    val generation = fogState.version()

    LaunchedEffect(generation) {
        overlayState.clearTileCache()
    }

    val zoom = cameraState.position.zoom

    val simplified = remember(todayRoute, zoom) {
        simplifyRoute(
            todayRoute,
            routeTolerance(zoom)
        ).map {
            LatLng(it.latitude, it.longitude)
        }
    }

    val district = remember(districtSegments) {
        districtHull(districtSegments).map {
            LatLng(it.latitude, it.longitude)
        }
    }

    GoogleMap(
        modifier = modifier,
        cameraPositionState = cameraState
    ) {
        TileOverlay(
            tileProvider = provider,
            state = overlayState,
            zIndex = FOG_Z_INDEX
        )

        if (district.size >= 3) {
            Polygon(
                points = district,
                fillColor = Color(0x334CAF50),
                strokeColor = Color(0xFF388E3C),
                strokeWidth = 3f,
                zIndex = DISTRICT_Z_INDEX
            )
        }

        if (
            simplified.size >= 2 &&
            routeLayerType(todayRoute.size) ==
            MapLayerType.POLYLINE
        ) {
            Polyline(
                points = simplified,
                color = Color(0xFF1565C0),
                width = 8f,
                zIndex = ROUTE_Z_INDEX
            )
        }
    }
}