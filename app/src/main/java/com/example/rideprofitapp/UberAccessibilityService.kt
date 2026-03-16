package com.example.rideprofitapp

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class UberAccessibilityService : AccessibilityService() {

    companion object {
        private const val TAG = "RideProfit"
        private const val TARGET_PACKAGE = "com.ubercab.driver"
    }

    private var lastFingerprint: Int? = null
    private var lastEventTime: Long = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        val packageName = event.packageName?.toString() ?: return
        if (packageName != TARGET_PACKAGE) return

        val root = rootInActiveWindow
        val rootText = collectText(root)
            .replace(Regex("\\s+"), " ")
            .trim()

        val rootSnippet = rootText.take(300)
        val fingerprint = rootSnippet.hashCode()
        val now = System.currentTimeMillis()

        val source = event.source

        val sourceClassName = source?.className?.toString().orEmpty()
        val sourceViewId = source?.viewIdResourceName.orEmpty()
        val sourceText = source?.text?.toString().orEmpty()
        val sourceContentDescription = source?.contentDescription?.toString().orEmpty()

        val rect = Rect()
        source?.getBoundsInScreen(rect)
        val sourceBounds = if (rect.isEmpty) "" else rect.toShortString()

        val eventText = event.text?.joinToString(" ") { it.toString() }.orEmpty()
        val eventContentDescription = event.contentDescription?.toString().orEmpty()

        val textNodeCount = countTextNodes(root)

        val isDuplicate =
            lastFingerprint == fingerprint &&
                    sourceText.isBlank() &&
                    eventText.isBlank() &&
                    (now - lastEventTime) < 500

        if (isDuplicate) return

        lastFingerprint = fingerprint
        lastEventTime = now

        val logItem = UberEventLog(
            timestamp = now,
            eventType = event.eventType,
            packageName = packageName,
            className = event.className?.toString().orEmpty(),
            contentChangeTypes = event.contentChangeTypes,
            eventText = eventText.take(120),
            eventContentDescription = eventContentDescription.take(120),
            sourceClassName = sourceClassName,
            sourceViewId = sourceViewId,
            sourceText = sourceText.take(120),
            sourceContentDescription = sourceContentDescription.take(120),
            sourceBounds = sourceBounds,
            rootTextSnippet = rootSnippet,
            rootFingerprint = fingerprint,
            textNodeCount = textNodeCount
        )

        UberEventStore.addEvent(logItem)
        Log.d(TAG, UberEventStore.formatEvent(logItem))

        source?.recycle()
    }

    override fun onInterrupt() {
        Log.d(TAG, "Accessibility interrupted")
    }

    private fun collectText(node: AccessibilityNodeInfo?): String {
        if (node == null) return ""

        val parts = mutableListOf<String>()

        node.text?.toString()
            ?.takeIf { it.isNotBlank() }
            ?.let { parts.add(it) }

        node.contentDescription?.toString()
            ?.takeIf { it.isNotBlank() }
            ?.let { parts.add(it) }

        for (i in 0 until node.childCount) {
            parts.add(collectText(node.getChild(i)))
        }

        return parts.joinToString(" ")
    }

    private fun countTextNodes(node: AccessibilityNodeInfo?): Int {
        if (node == null) return 0

        var count = 0

        if (!node.text.isNullOrBlank() || !node.contentDescription.isNullOrBlank()) {
            count++
        }

        for (i in 0 until node.childCount) {
            count += countTextNodes(node.getChild(i))
        }

        return count
    }
}