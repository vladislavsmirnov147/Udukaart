package com.example.udukaart

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

@Composable
fun DiscoveryTileSettings() {
    val context = LocalContext.current

    Column {
        if (Build.VERSION.SDK_INT >= 33) {
            Button(
                onClick = {
                    val manager =
                        context.getSystemService(
                            StatusBarManager::class.java
                        )

                    manager.requestAddTileService(
                        ComponentName(
                            context,
                            DiscoveryTileService::class.java
                        ),
                        "Udukaart",
                        Icon.createWithResource(
                            context,
                            android.R.drawable.ic_menu_compass
                        ),
                        context.mainExecutor
                    ) { result ->
                        val message = when (result) {
                            StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ->
                                "Plaat lisatud"

                            StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED ->
                                "Plaat on juba lisatud"

                            else ->
                                "Plaati ei lisatud"
                        }

                        Toast.makeText(
                            context,
                            message,
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            ) {
                Text("Lisa kiirseadete plaat")
            }
        }

        Button(
            onClick = {
                val power =
                    context.getSystemService(
                        PowerManager::class.java
                    )

                if (
                    power.isIgnoringBatteryOptimizations(
                        context.packageName
                    )
                ) {
                    Toast.makeText(
                        context,
                        "Aku erand on juba lubatud",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    val intent = Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse(
                            "package:${context.packageName}"
                        )
                    )

                    try {
                        context.startActivity(intent)
                    } catch (e: Exception) {
                        Toast.makeText(
                            context,
                            "Aku seadeid ei saanud avada",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        ) {
            Text("Luba aku optimeerimise erand")
        }
    }
}