package com.example.udukaart

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.udukaart.ui.theme.UdukaartTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.File

class CollageActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            UdukaartTheme {
                Scaffold { padding ->
                    CollageScreen(
                        onBack = { finish() },
                        modifier = Modifier.padding(padding)
                    )
                }
            }
        }
    }
}

fun shareCollageImage(
    context: Context,
    file: File
) {
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.collages",
        file
    )

    val intent = Intent(
        Intent.ACTION_SEND
    ).apply {
        type = "image/jpeg"

        putExtra(
            Intent.EXTRA_STREAM,
            uri
        )

        clipData = ClipData.newRawUri(
            "Kollaaž",
            uri
        )

        addFlags(
            Intent.FLAG_GRANT_READ_URI_PERMISSION
        )
    }

    context.startActivity(
        Intent.createChooser(
            intent,
            "Jaga kollaaži"
        )
    )
}

@Composable
fun CollageScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val scope = rememberCoroutineScope()

    val renderer = remember {
        CollageRenderer(
            context.applicationContext
        )
    }

    var sources by remember {
        mutableStateOf<List<Uri>>(emptyList())
    }

    var city by remember {
        mutableStateOf("Tartu")
    }

    var percent by remember {
        mutableStateOf("0")
    }

    var result by remember {
        mutableStateOf<CollageImage?>(null)
    }

    var busy by remember {
        mutableStateOf(false)
    }

    var progress by remember {
        mutableStateOf(
            CollageProgress(0, 0)
        )
    }

    var message by remember {
        mutableStateOf("")
    }

    val picker = rememberLauncherForActivityResult(
        contract =
            ActivityResultContracts.PickMultipleVisualMedia(9)
    ) { selected ->
        if (selected.isNotEmpty()) {
            sources = selected.take(9)
            result = null
            message = ""
        }
    }

    val coverage = percent
        .replace(',', '.')
        .toDoubleOrNull()

    val validCoverage =
        coverage != null &&
                coverage in 0.0..100.0

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(
                rememberScrollState()
            )
            .padding(16.dp),
        verticalArrangement =
            Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Fotokollaaž",
            style =
                MaterialTheme.typography.headlineSmall
        )

        Button(
            onClick = {
                picker.launch(
                    PickVisualMediaRequest(
                        ActivityResultContracts
                            .PickVisualMedia.ImageOnly
                    )
                )
            },
            enabled = !busy
        ) {
            Text("Vali kuni 9 fotot")
        }

        Text(
            "Valitud fotosid: ${sources.size}"
        )

        OutlinedTextField(
            value = city,
            onValueChange = { city = it },
            label = { Text("Linn") },
            enabled = !busy,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = percent,
            onValueChange = { percent = it },
            label = {
                Text("Avastatud protsent")
            },
            enabled = !busy,
            singleLine = true,
            isError = !validCoverage,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            enabled =
                !busy &&
                        sources.isNotEmpty() &&
                        city.isNotBlank() &&
                        validCoverage,
            onClick = {
                busy = true
                message = ""
                result = null

                progress = CollageProgress(
                    0,
                    sources.size
                )

                scope.launch {
                    try {
                        result = renderer.render(
                            sources = sources,
                            city = city,
                            percent = coverage ?: 0.0,
                            onProgress = { value ->
                                scope.launch {
                                    progress = value
                                }
                            }
                        )

                        message = "Kollaaž on valmis"
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        message =
                            "Viga: ${e.message}"
                    } finally {
                        busy = false
                    }
                }
            }
        ) {
            Text("Loo kollaaž")
        }

        if (busy) {
            CircularProgressIndicator()

            Text(
                "Valmis: ${progress.completed}/${progress.total}"
            )
        }

        result?.let { image ->
            Image(
                bitmap =
                    image.bitmap.asImageBitmap(),
                contentDescription =
                    "Valmis kollaaž",
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(
                        image.layout.width.toFloat() /
                                image.layout.height
                    )
            )

            Text(
                "Mõõdud: ${image.layout.width} × ${image.layout.height}"
            )

            Text(
                "Bitmap: ${image.bitmapBytes} baiti"
            )

            Text(
                "Suurim lähtepilt: ${image.largestSourceBytes} baiti"
            )

            Text(
                "Hinnanguline töömälu: ${image.estimatedWorkingBitmapBytes} baiti"
            )

            Button(
                enabled = !busy,
                onClick = {
                    busy = true

                    scope.launch {
                        try {
                            val file =
                                writeCollageFile(
                                    context,
                                    image.bitmap
                                )

                            shareCollageImage(
                                context,
                                file
                            )
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            message =
                                "Viga: ${e.message}"
                        } finally {
                            busy = false
                        }
                    }
                }
            ) {
                Text("Jaga kollaaži")
            }

            Button(
                enabled = !busy,
                onClick = {
                    busy = true

                    scope.launch {
                        try {
                            saveCollageToGallery(
                                context,
                                image.bitmap
                            )

                            message =
                                "Kollaaž salvestatud galeriisse"
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            message =
                                "Viga: ${e.message}"
                        } finally {
                            busy = false
                        }
                    }
                }
            ) {
                Text("Salvesta galeriisse")
            }
        }

        if (message.isNotBlank()) {
            Text(message)
        }

        OutlinedButton(
            onClick = onBack,
            enabled = !busy
        ) {
            Text("Tagasi")
        }
    }
}