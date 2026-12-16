package com.example.udukaart

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.example.udukaart.ui.theme.UdukaartTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val walkDetection by lazy { RealWalkDetection(applicationContext) }

    private var sharedText by mutableStateOf<String?>(null)

    private var deepLinkResult by
    mutableStateOf<DeepLinkResult?>(null)

    private var shortcutAlbum by mutableStateOf(false)

    private fun importSharedPhotos(intent: Intent) {
        when (val result = readSharedImages(intent)) {
            is ShareResult.Rejected -> {
                Toast.makeText(
                    this,
                    "Vigane jagamine: ${result.error.name}",
                    Toast.LENGTH_LONG
                ).show()
            }

            is ShareResult.Success -> {
                val app =
                    application as UdukaartApplication

                lifecycleScope.launch {
                    val importer = SharedPhotoImport(
                        applicationContext,
                        app.container.photoLibrary
                    )

                    val summary =
                        importer.importPhotos(result)

                    shortcutAlbum = true
                    deepLinkResult = null

                    Toast.makeText(
                        this@MainActivity,
                        "Salvestatud: ${summary.saved}, tagasi lükatud: ${summary.rejected}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        sharedText = readSharedText(intent)
        shortcutAlbum = false
        deepLinkResult = null

        if (intent == null) return

        if (
            intent.action == Intent.ACTION_SEND_MULTIPLE ||
            (
                    intent.action == Intent.ACTION_SEND &&
                            intent.type != "text/plain"
                    )
        ) {
            importSharedPhotos(intent)
            return
        }

        if (intent.action != Intent.ACTION_VIEW) {
            return
        }

        when (intent.data?.toString()) {
            "udukaart://album" -> {
                shortcutAlbum = true
                return
            }

            "udukaart://kaart",
            "udukaart://shared" -> {
                return
            }
        }

        deepLinkResult = parseDeepLink(
            intent.data?.toString().orEmpty()
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (BuildConfig.DEBUG) {
            Log.d("Udukaart", "onCreate")
        }

        if (savedInstanceState == null) {
            handleIncomingIntent(intent)
        } else {
            shortcutAlbum = savedInstanceState
                .getBoolean("shortcutAlbum")

            sharedText = savedInstanceState
                .getString("sharedText")

            deepLinkResult = savedInstanceState
                .getString("deepLink")
                ?.let { parseDeepLink(it) }
        }

        runCatching {
            updateAppShortcuts(this)
        }

        enableEdgeToEdge()

        setContent {
            UdukaartTheme {
                var discoveryEnabled by rememberSaveable {
                    mutableStateOf(getSharedPreferences("discovery_settings", MODE_PRIVATE).getBoolean("enabled", false))
                }

                var minAccuracy by rememberSaveable {
                    mutableFloatStateOf(15f)
                }

                LaunchedEffect(
                    discoveryEnabled,
                    minAccuracy
                ) {
                    if (BuildConfig.DEBUG) {
                        Log.d(
                            "Udukaart",
                            "Discovery settings changed"
                        )
                    }
                }

                LaunchedEffect(discoveryEnabled) {
                    onDiscoverySwitch(
                        discoveryEnabled,
                        discoveryActions(
                            applicationContext,
                            subscribeAction = {
                                walkDetection.subscribe {}
                            },
                            unsubscribeAction = {
                                walkDetection.unsubscribe()
                            }
                        )
                    )
                }

                BackHandler(
                    enabled =
                        deepLinkResult != null ||
                                shortcutAlbum
                ) {
                    deepLinkResult = null
                    shortcutAlbum = false
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize()
                ) { innerPadding ->
                    val result = deepLinkResult

                    if (shortcutAlbum) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            Button(
                                onClick = {
                                    shortcutAlbum = false
                                }
                            ) {
                                Text("Tagasi")
                            }

                            AlbumScreenRoute(
                                onOpenPhoto = {},
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else if (result != null) {
                        DeepLinkScreen(
                            result = result,
                            onClose = {
                                deepLinkResult = null
                            },
                            modifier = Modifier.padding(
                                innerPadding
                            )
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (BuildConfig.DIAGNOSTICS) {
                                SharedTextPanel(
                                    text = sharedText
                                )
                            }

                            UdukaartNavigation(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) { cityName, onCityPickerClick ->
                                Column(
                                    modifier = Modifier
                                        .verticalScroll(
                                            rememberScrollState()
                                        )
                                ) {
                                    MapRoute(
                                        cityName = cityName,
                                        onCityPickerClick =
                                            onCityPickerClick
                                    )

                                    DiscoverySettings(
                                        enabled = discoveryEnabled,
                                        onEnabledChange = {
                                            discoveryEnabled = it
                                        },
                                        minAccuracy = minAccuracy,
                                        onMinAccuracyChange = {
                                            minAccuracy = it
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        outState.putBoolean(
            "shortcutAlbum",
            shortcutAlbum
        )

        outState.putString(
            "sharedText",
            sharedText
        )

        if (deepLinkResult != null) {
            outState.putString(
                "deepLink",
                intent.data?.toString()
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)

        handleIncomingIntent(intent)

        if (BuildConfig.DEBUG) {
            Log.d("Udukaart", "onNewIntent")
        }
    }

    override fun onStart() {
        super.onStart()

        if (BuildConfig.DEBUG) {
            Log.d("Udukaart", "onStart")
        }
    }

    override fun onRestart() {
        super.onRestart()

        if (BuildConfig.DEBUG) {
            Log.d("Udukaart", "onRestart")
        }
    }

    override fun onResume() {
        super.onResume()

        if (BuildConfig.DEBUG) {
            Log.d("Udukaart", "onResume")
        }
    }

    override fun onPause() {
        super.onPause()

        if (BuildConfig.DEBUG) {
            Log.d("Udukaart", "onPause")
        }
    }

    override fun onStop() {
        super.onStop()

        if (BuildConfig.DEBUG) {
            Log.d("Udukaart", "onStop")
        }
    }

    override fun onDestroy() {
        super.onDestroy()

        if (BuildConfig.DEBUG) {
            Log.d("Udukaart", "onDestroy")
        }
    }
}

@Composable
private fun SharedTextPanel(
    text: String?
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Text(
            text = "Saadud tekst",
            style = MaterialTheme.typography.titleMedium
        )

        Text(
            text = text ?: "Jagatud teksti ei ole.",
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 160.dp)
                .verticalScroll(
                    rememberScrollState()
                ),
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun MainScreenPreview() {
    UdukaartTheme {
        Column {
            MapRoute()

            DiscoverySettings(
                enabled = true,
                onEnabledChange = {},
                minAccuracy = 15f,
                onMinAccuracyChange = {}
            )
        }
    }
}