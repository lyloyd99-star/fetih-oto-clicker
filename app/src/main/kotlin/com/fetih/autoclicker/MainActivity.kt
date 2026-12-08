package com.fetih.autoclicker

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private var selectedProfile = "P1"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("fetih_profiles", Context.MODE_PRIVATE)
        val profiles = listOf("P1", "P2", "P3", "P4", "P5")

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 36, 36, 36)
        }

        val statusText = TextView(this).apply {
            text = "Fetih Oto Clicker - Aktif Profil: $selectedProfile"
            textSize = 18f
        }
        root.addView(statusText)

        val btnOverlayPerm = Button(this).apply {
            text = "1. Üstte Görünme İzni Ver"
            setOnClickListener {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            }
        }
        root.addView(btnOverlayPerm)

        val btnAccPerm = Button(this).apply {
            text = "2. Erişilebilirlik İzni Aç"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }
        root.addView(btnAccPerm)

        val profileRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        val inputX = EditText(this).apply { hint = "Yapıştır X (ör: 500)" }
        val inputY = EditText(this).apply { hint = "Yapıştır Y (ör: 900)" }
        val confirmX = EditText(this).apply { hint = "Onayla X (ör: 500)" }
        val confirmY = EditText(this).apply { hint = "Onayla Y (ör: 1200)" }

        fun loadProfile(p: String) {
            selectedProfile = p
            statusText.text = "Fetih Oto Clicker - Aktif Profil: $selectedProfile"
            prefs.edit().putString("active_profile", p).apply()
            inputX.setText(prefs.getString("${p}_in_x", ""))
            inputY.setText(prefs.getString("${p}_in_y", ""))
            confirmX.setText(prefs.getString("${p}_ok_x", ""))
            confirmY.setText(prefs.getString("${p}_ok_y", ""))
        }

        for (p in profiles) {
            val b = Button(this).apply {
                text = p
                setOnClickListener { loadProfile(p) }
            }
            profileRow.addView(b)
        }
        root.addView(profileRow)

        root.addView(inputX)
        root.addView(inputY)
        root.addView(confirmX)
        root.addView(confirmY)

        val btnSave = Button(this).apply {
            text = "Seçili Profil Koordinatlarını Kaydet"
            setOnClickListener {
                val p = selectedProfile
                prefs.edit()
                    .putString("${p}_in_x", inputX.text.toString().trim())
                    .putString("${p}_in_y", inputY.text.toString().trim())
                    .putString("${p}_ok_x", confirmX.text.toString().trim())
                    .putString("${p}_ok_y", confirmY.text.toString().trim())
                    .putString("active_profile", p)
                    .apply()
                Toast.makeText(this@MainActivity, "$p kaydedildi", Toast.LENGTH_SHORT).show()
            }
        }
        root.addView(btnSave)

        val btnStart = Button(this).apply {
            text = "START (Panodaki Kodu Yapıştır + 5x Onayla)"
            setOnClickListener {
                prefs.edit().putBoolean("running", true).putString("active_profile", selectedProfile).apply()
                Toast.makeText(this@MainActivity, "$selectedProfile ile START aktif", Toast.LENGTH_SHORT).show()
            }
        }
        root.addView(btnStart)

        val btnStop = Button(this).apply {
            text = "STOP (Durdur)"
            setOnClickListener {
                prefs.edit().putBoolean("running", false).apply()
                Toast.makeText(this@MainActivity, "STOP - Durduruldu", Toast.LENGTH_SHORT).show()
            }
        }
        root.addView(btnStop)

        loadProfile("P1")
        setContentView(ScrollView(this).apply { addView(root) })
    }
}
