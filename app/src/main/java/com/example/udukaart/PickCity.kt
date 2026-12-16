package com.example.udukaart

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract

class PickCity : ActivityResultContract<String, String?>() {

    override fun createIntent(
        context: Context,
        input: String
    ): Intent {
        return Intent(
            context,
            CityPickerActivity::class.java
        ).putExtra(EXTRA_CITY, input)
    }

    override fun parseResult(
        resultCode: Int,
        intent: Intent?
    ): String? {
        return if (resultCode == Activity.RESULT_OK) {
            intent?.getStringExtra(EXTRA_CITY)
        } else {
            null
        }
    }
}