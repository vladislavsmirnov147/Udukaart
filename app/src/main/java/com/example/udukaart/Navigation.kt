package com.example.udukaart

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navDeepLink
import androidx.navigation.toRoute
import kotlinx.serialization.Serializable

@Serializable
data class CityRoute(val cityName: String)

@Serializable
object MapGraph

@Serializable
object AlbumGraph

@Serializable
object HomeRoute

@Serializable
object StreetListRoute

@Serializable
data class StreetDetailRoute(val streetId: Long)

@Serializable
object AlbumRoute

@Serializable
data class AlbumPhotoRoute(val photoId: Int)

@Serializable
object SurvivalRoute

@Serializable
object SearchRoute

@Serializable
object IntentsRoute

@Serializable
object StorageRoute

@Composable
fun UdukaartNavigation(
    modifier: Modifier = Modifier,
    homeContent: @Composable (String, () -> Unit) -> Unit
) {
    val navController = rememberNavController()

    Column(modifier = modifier) {
        NavHost(
            navController = navController,
            startDestination = MapGraph,
            modifier = Modifier.weight(1f)
        ) {
            navigation<MapGraph>(
                startDestination = HomeRoute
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

                        homeContent("Tartu") {
                            navController.navigate(CityPickerDestination)
                        }
                    }
                }

                composable<CityPickerDestination> {
                    CityPickerRoute(
                        onCitySelected = { cityName ->
                            navController.navigate(CityRoute(cityName)) {
                                popUpTo<CityPickerDestination> {
                                    inclusive = true
                                }
                            }
                        }
                    )
                }

                composable<CityRoute> { entry ->
                    val route = entry.toRoute<CityRoute>()

                    homeContent(route.cityName) {
                        navController.navigate(CityPickerDestination)
                    }
                }

                composable<SharedMapRoute>(
                    deepLinks = listOf(
                        navDeepLink<SharedMapRoute>(
                            basePath = "udukaart://shared"
                        )
                    )
                ) { entry ->
                    val route = entry.toRoute<SharedMapRoute>()

                    BackHandler {
                        if (!navController.popBackStack<HomeRoute>(
                                inclusive = false
                            )
                        ) {
                            navController.navigate(HomeRoute) {
                                popUpTo<MapGraph> {
                                    inclusive = false
                                }
                                launchSingleTop = true
                            }
                        }
                    }

                    SharedMapContent(
                        route = route,
                        onCityPickerClick = {
                            navController.navigate(CityPickerDestination)
                        }
                    )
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

                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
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

            navigation<AlbumGraph>(
                startDestination = AlbumRoute
            ) {
                composable<AlbumRoute> {
                    AlbumScreenRoute(
                        onOpenPhoto = { photoId ->
                            navController.navigate(
                                AlbumPhotoRoute(photoId)
                            )
                        }
                    )
                }

                composable<AlbumPhotoRoute> { entry ->
                    val route = entry.toRoute<AlbumPhotoRoute>()

                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text("Foto ${route.photoId}")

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

            composable<StorageRoute> {
                StorageSettingsRoute()
            }

            if (BuildConfig.DIAGNOSTICS) {
                composable<SurvivalRoute> {
                    BrokenLifecycleScreen()
                }

                composable<SearchRoute> {
                    SearchRouteContent()
                }

                composable<IntentsRoute> {
                    IntentsScreen(
                        onOpenMap = { cityName ->
                            navController.navigate(CityRoute(cityName)) {
                                launchSingleTop = true
                            }
                        }
                    )
                }
            }
        }

        Row(
            modifier = Modifier.horizontalScroll(
                rememberScrollState()
            )
        ) {
            Button(
                onClick = {
                    navController.navigate(MapGraph) {
                        popUpTo(
                            navController.graph.findStartDestination().id
                        ) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            ) {
                Text("Kaart")
            }

            Button(
                onClick = {
                    navController.navigate(AlbumGraph) {
                        popUpTo(
                            navController.graph.findStartDestination().id
                        ) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            ) {
                Text("Album")
            }

            Button(
                onClick = {
                    navController.navigate(StorageRoute) {
                        popUpTo(
                            navController.graph.findStartDestination().id
                        ) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            ) {
                Text("Salvestusruum")
            }

            if (BuildConfig.DIAGNOSTICS) {
                Button(
                    onClick = {
                        navController.navigate(SurvivalRoute) {
                            popUpTo(
                                navController.graph.findStartDestination().id
                            ) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                ) {
                    Text("Ellujäämine")
                }

                Button(
                    onClick = {
                        navController.navigate(SearchRoute) {
                            popUpTo(
                                navController.graph.findStartDestination().id
                            ) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                ) {
                    Text("Otsing")
                }

                Button(
                    onClick = {
                        navController.navigate(IntentsRoute) {
                            popUpTo(
                                navController.graph.findStartDestination().id
                            ) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                ) {
                    Text("Kavatsused")
                }
            }
        }
    }
}