package com.example.udukaart

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import kotlinx.serialization.Serializable

@Serializable
object HomeRoute

@Serializable
object StreetListRoute

@Serializable
data class StreetDetailRoute(val streetId: Long)

@Composable
fun UdukaartNavigation(
    modifier: Modifier = Modifier,
    homeContent: @Composable () -> Unit
) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = HomeRoute,
        modifier = modifier
    ) {
        composable<HomeRoute> {
            Column {
                Button(
                    onClick = {
                        navController.navigate(StreetListRoute)
                    }
                ) {
                    Text("Tänavate edenemine")
                }

                homeContent()
            }
        }

        composable<StreetListRoute> {
            BrokenProgressRoute(
                onOpenStreet = { streetId ->
                    navController.navigate(
                        StreetDetailRoute(streetId)
                    )
                }
            )
        }

        composable<StreetDetailRoute> { entry ->
            val route = entry.toRoute<StreetDetailRoute>()

            Column(modifier = Modifier.padding(16.dp)) {
                Text("Tänava ID: ${route.streetId}")

                Button(
                    onClick = {
                        navController.popBackStack()
                    }
                ) {
                    Text("Tagasi")
                }
            }
        }
    }
}