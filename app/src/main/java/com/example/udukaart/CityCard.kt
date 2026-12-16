package com.example.udukaart

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.integerResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.example.udukaart.ui.theme.UdukaartTheme

@Composable
fun CityCard(
    cityName: String,
    percent: Int,
    walkedMeters: Int,
    onShare: () -> Unit,
    onOpenMap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val padding = dimensionResource(R.dimen.city_card_padding)
    val spacing = dimensionResource(R.dimen.city_card_spacing)
    val horizontal = integerResource(R.integer.city_card_layout) == 1

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = colorResource(R.color.city_card_fog),
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    ) {
        if (horizontal) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(padding),
                horizontalArrangement = Arrangement.spacedBy(spacing)
            ) {
                CityCardDetails(
                    cityName = cityName,
                    percent = percent,
                    walkedMeters = walkedMeters,
                    modifier = Modifier.weight(1f)
                )

                CityCardActions(
                    onShare = onShare,
                    onOpenMap = onOpenMap,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(padding),
                verticalArrangement = Arrangement.spacedBy(spacing)
            ) {
                CityCardDetails(
                    cityName = cityName,
                    percent = percent,
                    walkedMeters = walkedMeters
                )

                CityCardActions(
                    onShare = onShare,
                    onOpenMap = onOpenMap
                )
            }
        }
    }
}

@Composable
private fun CityCardDetails(
    cityName: String,
    percent: Int,
    walkedMeters: Int,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(
            dimensionResource(R.dimen.city_card_spacing)
        )
    ) {
        Text(
            text = cityName,
            style = MaterialTheme.typography.titleLarge
        )

        Text(
            text = stringResource(
                R.string.city_card_discovered,
                percent.coerceIn(0, 100)
            ),
            style = MaterialTheme.typography.bodyLarge
        )

        Text(
            text = stringResource(
                R.string.city_card_walked,
                walkedMeters
            ),
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun CityCardActions(
    onShare: () -> Unit,
    onOpenMap: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(
            dimensionResource(R.dimen.city_card_spacing)
        )
    ) {
        Button(
            onClick = onShare,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.city_card_share))
        }

        Button(
            onClick = onOpenMap,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.city_card_open_map))
        }
    }
}

@Composable
private fun CityCardPreviewContent(
    darkTheme: Boolean = false
) {
    UdukaartTheme(
        darkTheme = darkTheme,
        dynamicColor = false
    ) {
        CityCard(
            cityName = "Tartu",
            percent = 40,
            walkedMeters = 2000,
            onShare = {},
            onOpenMap = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun CityCardLightPreview() {
    CityCardPreviewContent()
}

@Preview(
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun CityCardDarkPreview() {
    CityCardPreviewContent(darkTheme = true)
}

@Preview(
    showBackground = true,
    device = "spec:width=800dp,height=360dp,orientation=landscape"
)
@Composable
private fun CityCardLandscapePreview() {
    CityCardPreviewContent()
}

@Preview(
    showBackground = true,
    widthDp = 600,
    heightDp = 960
)
@Composable
private fun CityCardTabletPreview() {
    CityCardPreviewContent()
}

@Preview(
    showBackground = true,
    fontScale = 1.5f
)
@Composable
private fun CityCardLargeFontPreview() {
    CityCardPreviewContent()
}