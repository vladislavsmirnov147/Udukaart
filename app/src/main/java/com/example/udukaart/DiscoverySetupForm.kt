package com.example.udukaart

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.udukaart.ui.theme.UdukaartTheme

@Composable
fun DiscoverySetupForm(
    city: String,
    onCityChange: (String) -> Unit,
    accuracy: String,
    onAccuracyChange: (String) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    cityError: String? = null,
    accuracyError: String? = null
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .imePadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.setup_title),
            style = MaterialTheme.typography.titleLarge
        )

        OutlinedTextField(
            value = city,
            onValueChange = onCityChange,
            modifier = Modifier.fillMaxWidth(),
            label = {
                Text(stringResource(R.string.setup_city))
            },
            singleLine = true,
            isError = cityError != null,
            supportingText = {
                cityError?.let { Text(it) }
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Next
            ),
            keyboardActions = KeyboardActions(
                onNext = {
                    focusManager.moveFocus(FocusDirection.Next)
                }
            )
        )

        OutlinedTextField(
            value = accuracy,
            onValueChange = onAccuracyChange,
            modifier = Modifier.fillMaxWidth(),
            label = {
                Text(stringResource(R.string.setup_accuracy))
            },
            singleLine = true,
            isError = accuracyError != null,
            supportingText = {
                accuracyError?.let { Text(it) }
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                }
            )
        )

        Button(
            onClick = onSave,
            enabled = city.isNotBlank() || accuracy.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.setup_save))
        }
    }
}

@Composable
fun DiscoverySetupRoute(
    catalogue: List<String>,
    modifier: Modifier = Modifier
) {
    var city by rememberSaveable { mutableStateOf("") }
    var accuracy by rememberSaveable { mutableStateOf("") }

    var cityError by rememberSaveable {
        mutableStateOf<String?>(null)
    }

    var accuracyError by rememberSaveable {
        mutableStateOf<String?>(null)
    }

    var saved by rememberSaveable { mutableStateOf(false) }

    val cityErrorMessage =
        stringResource(R.string.setup_city_error)

    val accuracyErrorMessage =
        stringResource(R.string.setup_accuracy_error)

    Column(
        modifier = modifier
            .imePadding()
            .verticalScroll(rememberScrollState())
    ) {
        DiscoverySetupForm(
            city = city,
            onCityChange = {
                city = it
                saved = false
            },
            accuracy = accuracy,
            onAccuracyChange = {
                accuracy = it
                saved = false
            },
            cityError = cityError,
            accuracyError = accuracyError,
            onSave = {
                cityError = if (
                    catalogue.any {
                        it.equals(city.trim(), ignoreCase = true)
                    }
                ) {
                    null
                } else {
                    cityErrorMessage
                }

                val accuracyValue = accuracy.toIntOrNull()

                accuracyError = if (
                    accuracyValue != null &&
                    accuracyValue in 5..50
                ) {
                    null
                } else {
                    accuracyErrorMessage
                }

                saved = cityError == null &&
                        accuracyError == null
            }
        )

        if (saved) {
            Text(
                text = stringResource(R.string.setup_saved),
                modifier = Modifier.padding(16.dp),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Preview(
    showBackground = true,
    widthDp = 360
)
@Composable
private fun DiscoverySetupEmptyPreview() {
    UdukaartTheme(dynamicColor = false) {
        DiscoverySetupForm(
            city = "",
            onCityChange = {},
            accuracy = "",
            onAccuracyChange = {},
            onSave = {}
        )
    }
}

@Preview(
    showBackground = true,
    widthDp = 360
)
@Composable
private fun DiscoverySetupErrorPreview() {
    UdukaartTheme(dynamicColor = false) {
        DiscoverySetupForm(
            city = "London",
            onCityChange = {},
            accuracy = "100",
            onAccuracyChange = {},
            onSave = {},
            cityError = stringResource(R.string.setup_city_error),
            accuracyError = stringResource(R.string.setup_accuracy_error)
        )
    }
}

@Preview(
    showBackground = true,
    widthDp = 360
)
@Composable
private fun DiscoverySetupValidPreview() {
    UdukaartTheme(dynamicColor = false) {
        DiscoverySetupForm(
            city = "Tallinn",
            onCityChange = {},
            accuracy = "20",
            onAccuracyChange = {},
            onSave = {}
        )
    }
}