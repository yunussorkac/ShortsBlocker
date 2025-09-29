package com.yeslab.shortsblocker

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.annotation.SuppressLint
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import android.os.Handler
import android.os.Looper

class ShortsBlockService : AccessibilityService() {

    private val TAG = "ShortsBlockService"

    private var lastBackActionTime = 0L
    private val debounceTime = 1000L

    private val handler = Handler(Looper.getMainLooper())

    override fun onServiceConnected() {
        Log.d(TAG, "Service connected")

        val info = serviceInfo
        info.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        info.packageNames = arrayOf("com.google.android.youtube")
        info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
        info.notificationTimeout = 100
        info.flags = AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
                AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS

        serviceInfo = info

        Toast.makeText(this, "YouTube Shorts Blocker is active", Toast.LENGTH_SHORT).show()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        if (event.packageName != "com.google.android.youtube") return

        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> {
                handler.postDelayed({
                    checkForShortsPageAndGoBack()
                }, 300)
            }
        }
    }

    private fun checkForShortsPageAndGoBack() {
        try {
            val rootNode = rootInActiveWindow ?: return

            val currentTime = System.currentTimeMillis()

            if (currentTime - lastBackActionTime < debounceTime) {
                rootNode.recycle()
                return
            }

            if (isInShortsPage(rootNode)) {
                Log.d(TAG, "DETECTED SHORTS PAGE - GOING BACK")
                performGlobalAction(GLOBAL_ACTION_BACK)
                lastBackActionTime = currentTime
            } else {
                Log.d(TAG, "Not in Shorts page")
            }

            rootNode.recycle()

        } catch (e: Exception) {
            Log.e(TAG, "Error checking page", e)
        }
    }

    private fun isInShortsPage(rootNode: AccessibilityNodeInfo): Boolean {
        return findReelPlayerContainer(rootNode)
    }

    private fun findReelPlayerContainer(node: AccessibilityNodeInfo): Boolean {
        val queue = mutableListOf<AccessibilityNodeInfo>()
        queue.add(node)

        while (queue.isNotEmpty()) {
            val currentNode = queue.removeAt(0)

            val viewId = currentNode.viewIdResourceName ?: ""

            if (viewId == "com.google.android.youtube:id/reel_player_page_container") {
                Log.d(TAG, "Found reel_player_page_container - Shorts page")
                queue.forEach { if (it != node) it.recycle() }
                return true
            }

            for (i in 0 until currentNode.childCount) {
                val child = currentNode.getChild(i)
                if (child != null) {
                    queue.add(child)
                }
            }

            if (currentNode != node) {
                currentNode.recycle()
            }
        }

        queue.forEach { if (it != node) it.recycle() }
        return false
    }

    override fun onInterrupt() {
        Log.d(TAG, "Service interrupted")
        handler.removeCallbacksAndMessages(null)
    }
}