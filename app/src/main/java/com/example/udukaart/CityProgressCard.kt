package com.example.udukaart

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.udukaart.ui.theme.UdukaartTheme

@Composable
fun CityProgressCard(
    city: String,
    percent: Double,
    modifier: Modifier = Modifier
) {
    val safePercent = percent.coerceIn(0.0, 100.0)

    val progress by animateFloatAsState(
        targetValue = (safePercent / 100.0).toFloat(),
        animationSpec = tween(durationMillis = 400),
        label = "progress"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = city,
                style = MaterialTheme.typography.titleLarge
            )

            Text(
                text = "%.1f%%".format(safePercent),
                style = MaterialTheme.typography.bodyMedium
            )

            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Preview(
    showBackground = true,
    widthDp = 360
)
@Composable
private fun CityProgressCardLightPreview() {
    UdukaartTheme(
        darkTheme = false,
        dynamicColor = false
    ) {
        CityProgressCard(
            city = "Tallinn",
            percent = 56.8
        )
    }
}

@Preview(
    showBackground = true,
    widthDp = 360
)
@Composable
private fun CityProgressCardDarkPreview() {
    UdukaartTheme(
        darkTheme = true,
        dynamicColor = false
    ) {
        CityProgressCard(
            city = "Tallinn",
            percent = 56.8
        )
    }
}

@Preview(
    showBackground = true,
    widthDp = 360,
    fontScale = 1.5f
)
@Composable
private fun CityProgressCardLargeFontPreview() {
    UdukaartTheme(dynamicColor = false) {
        CityProgressCard(
            city = "Tallinn",
            percent = 56.8
        )
    }
}

@Preview(
    showBackground = true,
    widthDp = 320
)
@Composable
private fun CityProgressCardExtremePreview() {
    UdukaartTheme(dynamicColor = false) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CityProgressCard(
                city = "Tartu",
                percent = 0.0
            )

            CityProgressCard(
                city = "Pärnu",
                percent = 100.0
            )

            CityProgressCard(
                city = "Väga pika nimega näidislinn",
                percent = 56.8
            )
        }
    }
}