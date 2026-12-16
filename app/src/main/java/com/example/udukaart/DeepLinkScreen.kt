package com.example.udukaart

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*

@Composable
fun DeepLinkScreen(
    result: DeepLinkResult,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (result) {
            is DeepLinkResult.Rejected -> {
                Text(
                    text = "Link lükati tagasi",
                    style = MaterialTheme.typography.headlineSmall
                )

                Text(
                    text = result.error.message,
                    color = MaterialTheme.colorScheme.error
                )
            }

            is DeepLinkResult.Success -> {
                when (val route = result.route) {
                    is DeepLinkRoute.Place -> {
                        Text(
                            text = "Jagatud koht",
                            style = MaterialTheme.typography.headlineSmall
                        )

                        Text("Laiuskraad: ${route.latitude}")
                        Text("Pikkuskraad: ${route.longitude}")

                        SharedPlaceMap(
                            route = route,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    }

                    is DeepLinkRoute.District -> {
                        Text(
                            text = route.city,
                            style = MaterialTheme.typography.headlineSmall
                        )

                        Text(route.district)
                    }
                }
            }
        }

        Button(onClick = onClose) {
            Text("Tagasi")
        }
    }
}

@Composable
private fun SharedPlaceMap(
    route: DeepLinkRoute.Place,
    modifier: Modifier = Modifier
) {
    val location = LatLng(
        route.latitude,
        route.longitude
    )

    val cameraState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(
            location,
            17f
        )
    }

    val markerState = remember {
        MarkerState(position = location)
    }

    var loaded by remember {
        mutableStateOf(false)
    }

    LaunchedEffect(location, loaded) {
        markerState.position = location

        if (loaded) {
            cameraState.move(
                CameraUpdateFactory.newLatLngZoom(
                    location,
                    17f
                )
            )
        }
    }

    GoogleMap(
        modifier = modifier,
        cameraPositionState = cameraState,
        onMapLoaded = {
            loaded = true
        }
    ) {
        Marker(
            state = markerState,
            title = "Jagatud koht"
        )
    }
}