package com.example.udukaart

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

object DiscoveryRuntime {

    private val _recording =
        MutableStateFlow(false)

    val recording =
        _recording.asStateFlow()

    fun setRecording(value: Boolean) {
        _recording.value = value
    }
}