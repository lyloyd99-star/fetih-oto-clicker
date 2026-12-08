package com.fetih.autoclicker

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Path
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class FetihAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var isExecuting = false

    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener {
        handleClipboardChange()
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.removePrimaryClipChangedListener(clipListener)
        cm.addPrimaryClipChangedListener(clipListener)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            handleClipboardChange()
        }
    }

    override fun onInterrupt() {
        handler.removeCallbacksAndMessages(null)
        isExecuting = false
    }

    override fun onDestroy() {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.removePrimaryClipChangedListener(clipListener)
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun handleClipboardChange() {
        if (isExecuting) return

        val prefs = getSharedPreferences("fetih_profiles", Context.MODE_PRIVATE)
        val running = prefs.getBoolean("running", false)
        if (!running) return

        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val primary = cm.primaryClip
        if (primary == null || primary.itemCount == 0) return

        val code = primary.getItemAt(0).coerceToText(this)?.toString()?.trim() ?: ""
        if (code.isEmpty()) return

        val lastConsumed = prefs.getString("last_consumed_clip", "") ?: ""
        if (code == lastConsumed) return

        val profile = prefs.getString("active_profile", "P1") ?: "P1"
        val inX = prefs.getString("${profile}_in_x", null)?.toFloatOrNull() ?: return
        val inY = prefs.getString("${profile}_in_y", null)?.toFloatOrNull() ?: return
        val okX = prefs.getString("${profile}_ok_x", null)?.toFloatOrNull() ?: return
        val okY = prefs.getString("${profile}_ok_y", null)?.toFloatOrNull() ?: return

        prefs.edit().putString("last_consumed_clip", code).apply()
        isExecuting = true

        tapAt(inX, inY) {
            handler.postDelayed({
                pasteIntoFocusedOrAt(code, inX, inY)
                handler.postDelayed({
                    tapFiveTimes(okX, okY, 0) {
                        isExecuting = false
                    }
                }, 140L)
            }, 140L)
        }
    }

    private fun pasteIntoFocusedOrAt(code: String, fallbackX: Float, fallbackY: Float) {
        val focusNode = findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        if (focusNode != null) {
            val args = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, code)
            }
            val setOk = focusNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
            if (!setOk) {
                focusNode.performAction(AccessibilityNodeInfo.ACTION_PASTE)
            }
            focusNode.recycle()
            return
        }

        val root = rootInActiveWindow ?: return
        val editNode = findEditableNode(root)
        if (editNode != null) {
            editNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
            val args = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, code)
            }
            val setOk = editNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
            if (!setOk) {
                editNode.performAction(AccessibilityNodeInfo.ACTION_PASTE)
            }
            editNode.recycle()
        } else {
            tapAt(fallbackX, fallbackY) {}
        }
    }

    private fun findEditableNode(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isEditable) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findEditableNode(child)
            if (found != null) {
                if (found != child) child.recycle()
                return found
            }
            child.recycle()
        }
        return null
    }

    private fun tapFiveTimes(x: Float, y: Float, count: Int, onDone: () -> Unit) {
        if (count >= 5) {
            onDone()
            return
        }
        tapAt(x, y) {
            handler.postDelayed({
                tapFiveTimes(x, y, count + 1, onDone)
            }, 65L)
        }
    }

    private fun tapAt(x: Float, y: Float, onComplete: () -> Unit) {
        val path = Path().apply {
            moveTo(x, y)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 35L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()

        val dispatched = dispatchGesture(
            gesture,
            object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    onComplete()
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    onComplete()
                }
            },
            null
        )
        if (!dispatched) {
            onComplete()
        }
    }
}
