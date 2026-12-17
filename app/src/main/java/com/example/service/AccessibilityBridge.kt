package com.example.service

import com.example.domain.model.ScreenSnapshot
import com.example.domain.model.ScrollDirection
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference

/**
 * Thread-safe bridge between JarvisAccessibilityService and the app UI/ViewModel.
 */
object AccessibilityBridge {
    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _isScreenMonitoringActive = MutableStateFlow(false)
    val isScreenMonitoringActive: StateFlow<Boolean> = _isScreenMonitoringActive.asStateFlow()

    private val _screenSnapshot = MutableStateFlow<ScreenSnapshot?>(null)
    val screenSnapshot: StateFlow<ScreenSnapshot?> = _screenSnapshot.asStateFlow()

    @Volatile
    private var serviceRef: WeakReference<JarvisAccessibilityService>? = null

    fun attachService(service: JarvisAccessibilityService) {
        serviceRef = WeakReference(service)
        _isConnected.value = true
    }

    fun detachService() {
        serviceRef = null
        _isConnected.value = false
        _isScreenMonitoringActive.value = false
        _screenSnapshot.value = null
    }

    fun setMonitoringAllowed(allowed: Boolean) {
        _isScreenMonitoringActive.value = allowed && _isConnected.value
        if (!allowed) {
            _screenSnapshot.value = null
        } else {
            serviceRef?.get()?.refreshSnapshotNow()
        }
    }

    fun updateSnapshot(snapshot: ScreenSnapshot?) {
        if (_isScreenMonitoringActive.value) {
            _screenSnapshot.value = snapshot
        }
    }

    fun refreshSnapshot(): ScreenSnapshot? {
        val service = serviceRef?.get() ?: return null
        return service.refreshSnapshotNow()
    }

    fun tapElement(targetText: String, expectedPackage: String?): ActionResult {
        val service = serviceRef?.get()
            ?: return ActionResult.Failure("Accessibility Service is not enabled.")
        return service.tapElementByText(targetText, expectedPackage)
    }

    fun scrollScreen(direction: ScrollDirection): ActionResult {
        val service = serviceRef?.get()
            ?: return ActionResult.Failure("Accessibility Service is not enabled.")
        return service.scrollActiveScreen(direction)
    }

    fun inputSearchText(query: String, expectedPackage: String?): ActionResult {
        val service = serviceRef?.get()
            ?: return ActionResult.Failure("Accessibility Service is not enabled.")
        return service.inputSearchOnScreen(query, expectedPackage)
    }

    fun navigateBack(): ActionResult {
        val service = serviceRef?.get()
            ?: return ActionResult.Failure("Accessibility Service is not enabled.")
        return service.performBackNavigation()
    }

    fun navigateHome(): ActionResult {
        val service = serviceRef?.get()
            ?: return ActionResult.Failure("Accessibility Service is not enabled.")
        return service.performHomeNavigation()
    }
}

sealed interface ActionResult {
    data class Success(val message: String) : ActionResult
    data class Failure(val reason: String) : ActionResult
}
