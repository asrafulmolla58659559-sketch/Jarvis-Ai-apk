package com.example.service

import android.graphics.Bitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object ScreenCaptureRepository {
    private val _isProjectionActive = MutableStateFlow(false)
    val isProjectionActive: StateFlow<Boolean> = _isProjectionActive.asStateFlow()

    private val _latestScreenshot = MutableStateFlow<Bitmap?>(null)
    val latestScreenshot: StateFlow<Bitmap?> = _latestScreenshot.asStateFlow()

    private val _lastCaptureTimestamp = MutableStateFlow<Long?>(null)
    val lastCaptureTimestamp: StateFlow<Long?> = _lastCaptureTimestamp.asStateFlow()

    private val _captureError = MutableStateFlow<String?>(null)
    val captureError: StateFlow<String?> = _captureError.asStateFlow()

    fun setProjectionActive(active: Boolean) {
        _isProjectionActive.value = active
    }

    fun updateScreenshot(bitmap: Bitmap) {
        _latestScreenshot.value = bitmap
        _lastCaptureTimestamp.value = System.currentTimeMillis()
        _captureError.value = null
    }

    fun setCaptureError(error: String?) {
        _captureError.value = error
    }

    fun clearAll() {
        _isProjectionActive.value = false
        _latestScreenshot.value = null
        _lastCaptureTimestamp.value = null
        _captureError.value = null
    }
}
