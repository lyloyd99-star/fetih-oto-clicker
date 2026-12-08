package com.fetih.autoclicker

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent

class FetihAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var lastHandledCode: String? = null
    private var isExecuting = false

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        val prefs = getSharedPreferences("fetih_profiles", Context.MODE_PRIVATE)
        val isRunning = prefs.getBoolean("running", false)
        if (!isRunning || isExecuting) return@OnPrimaryClipChangedListener

        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clipText = cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()?.trim()
        if (clipText.isNullOrEmpty() || clipText == lastHandledCode) return@OnPrimaryClipChangedListener

        val profile = prefs.getString("active_profile", "P1") ?: "P1"
        val inX = prefs.getString("${profile}_in_x", "")?.toFloatOrNull()
        val inY = prefs.getString("${profile}_in_y", "")?.toFloatOrNull()
        val okX = prefs.getString("${profile}_ok_x", "")?.toFloatOrNull()
        val okY = prefs.getString("${profile}_ok_y", "")?.toFloatOrNull()

        if (inX == null || inY == null || okX == null || okY == null) return@OnPrimaryClipChangedListener

        lastHandledCode = clipText
        isExecuting = true

        // 1. Hedef giriş alanına tıkla ve kodu yapıştır
        tapAt(inX, inY) {
            handler.postDelayed({
                performPasteOnFocusedNode()
                // 2. Onay butonuna 5 kez bas
                tapRepeat(okX, okY, 5, 160) {
                    isExecuting = false
                }
            }, 250)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.addPrimaryClipChangedListener(clipListener)
    }

    override fun onDestroy() {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.removePrimaryClipChangedListener(clipListener)
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    private fun performPasteOnFocusedNode() {
        val target = rootInActiveWindow?.findFocus(android.view.accessibility.AccessibilityNodeInfo.FOCUS_INPUT)
        target?.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_PASTE)
    }

    private fun tapRepeat(x: Float, y: Float, times: Int, intervalMs: Long, onDone: () -> Unit) {
        if (times <= 0) {
            onDone()
            return
        }
        val prefs = getSharedPreferences("fetih_profiles", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("running", false)) {
            onDone()
            return
        }
        tapAt(x, y) {
            handler.postDelayed({
                tapRepeat(x, y, times - 1, intervalMs, onDone)
            }, intervalMs)
        }
    }

    private fun tapAt(x: Float, y: Float, onComplete: () -> Unit) {
        val path = Path().apply { moveTo(x, y) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 60))
            .build()
        dispatchGesture(gesture, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                onComplete()
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                onComplete()
            }
        }, null)
    }
}
