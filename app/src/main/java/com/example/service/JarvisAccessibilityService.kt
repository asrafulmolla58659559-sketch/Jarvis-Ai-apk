package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.pm.PackageManager
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.text.InputType
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.domain.model.ScreenSnapshot
import com.example.domain.model.ScrollDirection
import com.example.domain.model.UiElementNode

class JarvisAccessibilityService : AccessibilityService() {

    private val sensitiveKeywords = listOf(
        "password", "passcode", "pin", "otp", "cvv", "secret", "passphrase",
        "verification code", "security code", "upi pin",
        "पासवर्ड", "ओटीपी", "पिन",
        "পাসওয়ার্ড", "ওটিপি", "পিন"
    )

    override fun onServiceConnected() {
        super.onServiceConnected()
        AccessibilityBridge.attachService(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!AccessibilityBridge.isScreenMonitoringActive.value) return
        val type = event?.eventType ?: return
        if (type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED ||
            type == AccessibilityEvent.TYPE_VIEW_SCROLLED
        ) {
            refreshSnapshotNow()
        }
    }

    override fun onInterrupt() {
        // No-op; user or system interrupted feedback
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        AccessibilityBridge.detachService()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        AccessibilityBridge.detachService()
        super.onDestroy()
    }

    fun refreshSnapshotNow(): ScreenSnapshot? {
        if (!AccessibilityBridge.isScreenMonitoringActive.value) return null
        val root = rootInActiveWindow ?: return null
        val pkg = root.packageName?.toString().orEmpty()
        val appLabel = resolveAppLabel(pkg)

        val visibleTexts = mutableListOf<String>()
        val elements = mutableListOf<UiElementNode>()
        var redactedCount = 0

        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0

        while (queue.isNotEmpty() && visited < 120) {
            val node = queue.removeFirst()
            visited++

            val sensitive = isSensitiveNode(node)
            if (sensitive) {
                redactedCount++
            } else {
                val rawText = node.text?.toString()?.trim().orEmpty()
                val rawDesc = node.contentDescription?.toString()?.trim().orEmpty()
                if (rawText.isNotBlank() && !visibleTexts.contains(rawText)) {
                    visibleTexts.add(rawText)
                }
                if (node.isClickable || node.isScrollable || node.isEditable || rawText.isNotBlank() || rawDesc.isNotBlank()) {
                    val rect = Rect()
                    node.getBoundsInScreen(rect)
                    elements.add(
                        UiElementNode(
                            id = "${visited}_${node.viewIdResourceName ?: "node"}",
                            text = rawText,
                            contentDescription = rawDesc,
                            className = node.className?.toString().orEmpty(),
                            isClickable = node.isClickable,
                            isScrollable = node.isScrollable,
                            isEditable = node.isEditable,
                            boundsCenterX = rect.centerX(),
                            boundsCenterY = rect.centerY()
                        )
                    )
                }
            }

            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }

        val snapshot = ScreenSnapshot(
            packageName = pkg,
            appName = appLabel,
            timestamp = System.currentTimeMillis(),
            visibleTexts = visibleTexts.take(40),
            elements = elements.take(50),
            redactedFieldCount = redactedCount
        )
        AccessibilityBridge.updateSnapshot(snapshot)
        return snapshot
    }

    fun tapElementByText(targetText: String, expectedPackage: String?): ActionResult {
        val root = rootInActiveWindow
            ?: return ActionResult.Failure("No active window available to inspect.")
        val currentPkg = root.packageName?.toString().orEmpty()
        if (expectedPackage != null && expectedPackage != currentPkg) {
            return ActionResult.Failure(
                "Screen check failed: expected $expectedPackage, but active screen is $currentPkg."
            )
        }

        val matchNode = findNodeMatchingText(root, targetText)
            ?: return ActionResult.Failure("Could not find UI element matching \"$targetText\" on $currentPkg.")

        if (isSensitiveNode(matchNode)) {
            return ActionResult.Failure("Blocked: cannot interact with sensitive password or OTP field.")
        }

        // Walk up to clickable parent if needed
        var clickableNode: AccessibilityNodeInfo? = matchNode
        while (clickableNode != null && !clickableNode.isClickable) {
            clickableNode = clickableNode.parent
        }

        val clicked = clickableNode?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
        if (clicked) {
            return ActionResult.Success("Tapped \"$targetText\" on $currentPkg.")
        }

        val bounds = Rect()
        matchNode.getBoundsInScreen(bounds)
        if (!bounds.isEmpty && bounds.centerX() >= 0 && bounds.centerY() >= 0) {
            val dispatched = dispatchTapGesture(bounds.centerX().toFloat(), bounds.centerY().toFloat())
            if (dispatched) {
                return ActionResult.Success("Dispatched gesture tap on \"$targetText\" ($currentPkg).")
            }
        }

        return ActionResult.Failure("Element \"$targetText\" was found but did not accept tap.")
    }

    fun scrollActiveScreen(direction: ScrollDirection): ActionResult {
        val root = rootInActiveWindow
            ?: return ActionResult.Failure("No active window available to scroll.")
        val scrollableNode = findScrollableNode(root)
        val action = if (direction == ScrollDirection.DOWN) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        } else {
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        }

        if (scrollableNode != null && scrollableNode.performAction(action)) {
            return ActionResult.Success("Scrolled ${direction.name.lowercase()} on ${root.packageName}.")
        }

        val metrics = resources.displayMetrics
        val centerX = metrics.widthPixels / 2f
        val startY = if (direction == ScrollDirection.DOWN) metrics.heightPixels * 0.72f else metrics.heightPixels * 0.30f
        val endY = if (direction == ScrollDirection.DOWN) metrics.heightPixels * 0.28f else metrics.heightPixels * 0.72f
        val path = Path().apply {
            moveTo(centerX, startY)
            lineTo(centerX, endY)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 260))
            .build()
        return if (dispatchGesture(gesture, null, null)) {
            ActionResult.Success("Swiped ${direction.name.lowercase()} via gesture.")
        } else {
            ActionResult.Failure("Unable to scroll the current screen.")
        }
    }

    fun inputSearchOnScreen(query: String, expectedPackage: String?): ActionResult {
        val root = rootInActiveWindow
            ?: return ActionResult.Failure("No active window available.")
        val currentPkg = root.packageName?.toString().orEmpty()
        if (expectedPackage != null && expectedPackage != currentPkg) {
            return ActionResult.Failure("Expected $expectedPackage before typing, active screen is $currentPkg.")
        }

        val editNode = findEditableNode(root)
            ?: return ActionResult.Failure("No editable search field found on $currentPkg.")
        if (isSensitiveNode(editNode)) {
            return ActionResult.Failure("Blocked: target input is a protected password/OTP field.")
        }

        editNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, query)
        }
        val setOk = editNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        return if (setOk) {
            ActionResult.Success("Entered \"$query\" in active search field ($currentPkg).")
        } else {
            ActionResult.Failure("Could not enter text into field on $currentPkg.")
        }
    }

    fun performBackNavigation(): ActionResult {
        return if (performGlobalAction(GLOBAL_ACTION_BACK)) {
            ActionResult.Success("Executed global Back navigation.")
        } else {
            ActionResult.Failure("Global Back navigation failed.")
        }
    }

    fun performHomeNavigation(): ActionResult {
        return if (performGlobalAction(GLOBAL_ACTION_HOME)) {
            ActionResult.Success("Returned to Home screen.")
        } else {
            ActionResult.Failure("Global Home navigation failed.")
        }
    }

    private fun dispatchTapGesture(x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 50))
            .build()
        return dispatchGesture(gesture, null, null)
    }

    private fun findNodeMatchingText(root: AccessibilityNodeInfo, target: String): AccessibilityNodeInfo? {
        val lower = target.lowercase()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < 150) {
            val node = queue.removeFirst()
            visited++
            if (!isSensitiveNode(node)) {
                val text = node.text?.toString()?.lowercase().orEmpty()
                val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
                if (text.contains(lower) || desc.contains(lower)) {
                    return node
                }
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return null
    }

    private fun findScrollableNode(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < 120) {
            val node = queue.removeFirst()
            visited++
            if (node.isScrollable) return node
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return null
    }

    private fun findEditableNode(root: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < 120) {
            val node = queue.removeFirst()
            visited++
            if (node.isEditable && !isSensitiveNode(node)) return node
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return null
    }

    private fun isSensitiveNode(node: AccessibilityNodeInfo): Boolean {
        if (node.isPassword) return true
        val variation = node.inputType and InputType.TYPE_MASK_VARIATION
        val cls = node.inputType and InputType.TYPE_MASK_CLASS
        if (cls == InputType.TYPE_CLASS_TEXT && (
                variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                    variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
                    variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                )
        ) {
            return true
        }
        if (cls == InputType.TYPE_CLASS_NUMBER && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD) {
            return true
        }
        val viewId = node.viewIdResourceName?.lowercase().orEmpty()
        val hint = node.hintText?.toString()?.lowercase().orEmpty()
        val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
        val text = node.text?.toString()?.lowercase().orEmpty()
        return sensitiveKeywords.any { kw ->
            viewId.contains(kw) || hint.contains(kw) || desc.contains(kw) ||
                (node.isEditable && text.contains(kw))
        }
    }

    private fun resolveAppLabel(pkg: String): String {
        if (pkg.isBlank()) return "Unknown App"
        return try {
            val info = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(info).toString()
        } catch (_: PackageManager.NameNotFoundException) {
            pkg
        }
    }
}
