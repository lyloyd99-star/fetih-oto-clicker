package com.fetih.autoclicker

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private var selectedProfile = "P1"
    private var overlayContainer: LinearLayout? = null
    private var calibrationLayer: View? = null
    private var calibrationStep = 0 // 0: pasif, 1: yapıştır kutusu, 2: etkinleştir butonu
    private var tempInX = 0f
    private var tempInY = 0f

    private val notifLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("fetih_profiles", Context.MODE_PRIVATE)
        selectedProfile = prefs.getString("active_profile", "P1") ?: "P1"

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 36, 36, 36)
        }

        root.addView(TextView(this).apply {
            text = "Fetih Oto Clicker"
            textSize = 22f
        })

        root.addView(Button(this).apply {
            text = "Kenar Panelini Göster"
            setOnClickListener {
                if (ensureOverlayPermission()) {
                    showEdgeBubblePanel(prefs)
                }
            }
        })

        root.addView(Button(this).apply {
            text = "Erişilebilirlik Servisini Aç"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        })

        setContentView(root)
        requestStartupPermissions(prefs)
    }

    private fun requestStartupPermissions(prefs: android.content.SharedPreferences) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (Settings.canDrawOverlays(this)) {
            showEdgeBubblePanel(prefs)
        } else {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
        }
    }

    private fun ensureOverlayPermission(): Boolean {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
            return false
        }
        return true
    }

    private fun bubbleBg(colorHex: Int): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(colorHex)
    }

    private fun currentClipboardText(): String {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val primary = cm.primaryClip
        if (primary == null || primary.itemCount == 0) return ""
        return primary.getItemAt(0).coerceToText(this)?.toString()?.trim() ?: ""
    }

    private fun showEdgeBubblePanel(prefs: android.content.SharedPreferences) {
        removeEdgeBubblePanel()
        selectedProfile = prefs.getString("active_profile", "P1") ?: "P1"

        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = prefs.getInt("panel_x", 900)
            y = prefs.getInt("panel_y", 320)
        }

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(6, 6, 6, 6)
        }

        var downRawX = 0f
        var downRawY = 0f
        var initialX = 0
        var initialY = 0
        var moved = false

        val dragTouchListener = View.OnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    initialX = params.x
                    initialY = params.y
                    moved = false
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downRawX).toInt()
                    val dy = (event.rawY - downRawY).toInt()
                    if (kotlin.math.abs(dx) > 8 || kotlin.math.abs(dy) > 8) {
                        moved = true
                        params.x = (initialX + dx).coerceAtLeast(0)
                        params.y = (initialY + dy).coerceAtLeast(0)
                        try {
                            wm.updateViewLayout(panel, params)
                        } catch (_: Exception) {
                        }
                        true
                    } else {
                        false
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (moved) {
                        prefs.edit()
                            .putInt("panel_x", params.x)
                            .putInt("panel_y", params.y)
                            .apply()
                        true
                    } else {
                        false
                    }
                }
                else -> false
            }
        }

        panel.setOnTouchListener(dragTouchListener)

        val profileButtons = mutableMapOf<String, Button>()
        val profiles = listOf("P1", "P2", "P3", "P4")

        fun paintProfiles() {
            for (p in profiles) {
                val active = (p == selectedProfile)
                profileButtons[p]?.background = bubbleBg(
                    if (active) 0xFF2563EB.toInt() else 0xCC1F2937.toInt()
                )
            }
        }

        for (p in profiles) {
            val b = Button(this).apply {
                text = p
                textSize = 11f
                setTextColor(Color.WHITE)
                background = bubbleBg(0xCC1F2937.toInt())
                layoutParams = LinearLayout.LayoutParams(96, 96).apply {
                    bottomMargin = 8
                }
                setOnTouchListener(dragTouchListener)
                setOnClickListener {
                    selectedProfile = p
                    prefs.edit().putString("active_profile", p).apply()
                    paintProfiles()
                }
            }
            profileButtons[p] = b
            panel.addView(b)
        }
        paintProfiles()

        panel.addView(Button(this).apply {
            text = "Kalibre"
            textSize = 10f
            setTextColor(Color.WHITE)
            background = bubbleBg(0xD9D97706.toInt())
            layoutParams = LinearLayout.LayoutParams(96, 96).apply {
                bottomMargin = 8
            }
            setOnTouchListener(dragTouchListener)
            setOnClickListener {
                startTouchCalibration(prefs)
            }
        })

        panel.addView(Button(this).apply {
            text = "Start"
            textSize = 10f
            setTextColor(Color.WHITE)
            background = bubbleBg(0xD916A34A.toInt())
            layoutParams = LinearLayout.LayoutParams(96, 96).apply {
                bottomMargin = 8
            }
            setOnTouchListener(dragTouchListener)
            setOnClickListener {
                val existingClip = currentClipboardText()
                prefs.edit()
                    .putBoolean("running", true)
                    .putString("active_profile", selectedProfile)
                    .putString("last_consumed_clip", existingClip)
                    .apply()
                Toast.makeText(
                    this@MainActivity,
                    "$selectedProfile Start (yeni kod bekleniyor)",
                    Toast.LENGTH_SHORT
                ).show()
            }
        })

        panel.addView(Button(this).apply {
            text = "Stop"
            textSize = 10f
            setTextColor(Color.WHITE)
            background = bubbleBg(0xD9DC2626.toInt())
            layoutParams = LinearLayout.LayoutParams(96, 96)
            setOnTouchListener(dragTouchListener)
            setOnClickListener {
                prefs.edit().putBoolean("running", false).apply()
                Toast.makeText(this@MainActivity, "Stop", Toast.LENGTH_SHORT).show()
            }
        })

        overlayContainer = panel
        wm.addView(panel, params)
    }

    private fun startTouchCalibration(prefs: android.content.SharedPreferences) {
        removeCalibrationLayer()
        calibrationStep = 1

        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }

        val badge = TextView(this).apply {
            text = "[$selectedProfile] 1/2: Kodun yapışacağı yere dokun"
            textSize = 14f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.argb(175, 17, 24, 39))
            setPadding(24, 16, 24, 16)
        }

        badge.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_DOWN) {
                val x = event.rawX
                val y = event.rawY
                if (calibrationStep == 1) {
                    tempInX = x
                    tempInY = y
                    calibrationStep = 2
                    badge.text = "[$selectedProfile] 2/2: Etkinleştir butonuna dokun"
                } else if (calibrationStep == 2) {
                    prefs.edit()
                        .putString("${selectedProfile}_in_x", tempInX.toString())
                        .putString("${selectedProfile}_in_y", tempInY.toString())
                        .putString("${selectedProfile}_ok_x", x.toString())
                        .putString("${selectedProfile}_ok_y", y.toString())
                        .putString("active_profile", selectedProfile)
                        .apply()
                    calibrationStep = 0
                    removeCalibrationLayer()
                    Toast.makeText(
                        this@MainActivity,
                        "$selectedProfile kalibrasyonu tamamlandı",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                true
            } else {
                false
            }
        }

        calibrationLayer = badge
        wm.addView(badge, params)
    }

    private fun removeCalibrationLayer() {
        calibrationLayer?.let { v ->
            val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
            try {
                wm.removeView(v)
            } catch (_: Exception) {
            }
        }
        calibrationLayer = null
    }

    private fun removeEdgeBubblePanel() {
        overlayContainer?.let { v ->
            val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
            try {
                wm.removeView(v)
            } catch (_: Exception) {
            }
        }
        overlayContainer = null
    }

    override fun onDestroy() {
        removeCalibrationLayer()
        super.onDestroy()
    }
}
