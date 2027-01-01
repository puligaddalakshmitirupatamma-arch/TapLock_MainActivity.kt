package com.example.fingerprintapp   // మీ package పేరు పెట్టండి

// Sensor లేని ఫోన్‌ల కోసం. ఇది నిజమైన fingerprint కాదు: రహస్య tap పద్ధతి + PIN.
// build.gradle (app): implementation("androidx.appcompat:appcompat:1.6.1")

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Bundle
import android.os.SystemClock
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import java.security.MessageDigest

class MainActivity : AppCompatActivity() {

    private val prefs by lazy { getSharedPreferences("lock", MODE_PRIVATE) }
    private lateinit var status: TextView
    private lateinit var pinBox: EditText
    private var taps = ""          // S = చిన్న tap, L = నొక్కి పట్టడం
    private var wrong = 0
    private var blockedUntil = 0L

    private val isSetup get() = prefs.getString("taps", null) == null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        status = TextView(this).apply { textSize = 18f; gravity = Gravity.CENTER }
        val pad = FingerView(this) { isLong -> onTap(if (isLong) "L" else "S") }
        pinBox = EditText(this).apply {
            hint = "PIN (4-6 అంకెలు)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        val pinButton = Button(this).apply {
            text = "PIN వాడండి"
            setOnClickListener { onPin() }
        }

        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
            addView(status)
            addView(pad, LinearLayout.LayoutParams(500, 600))
            addView(pinBox, LinearLayout.LayoutParams(-1, -2))
            addView(pinButton)
        })

        status.text = if (isSetup) "మొదట PIN పెట్టి 'PIN వాడండి' నొక్కండి"
                      else "మీ రహస్య taps వేయండి"
    }

    private fun hash(s: String) = MessageDigest.getInstance("SHA-256")
        .digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    private fun blocked(): Boolean {
        val left = (blockedUntil - SystemClock.elapsedRealtime()) / 1000
        if (left > 0) status.text = "$left సెకన్లు ఆగండి"
        return left > 0
    }

    private fun onPin() {
        if (blocked()) return
        val pin = pinBox.text.toString()
        pinBox.text.clear()
        if (isSetup) {
            if (pin.length !in 4..6) { status.text = "4-6 అంకెలు పెట్టండి"; return }
            prefs.edit().putString("pin", hash(pin)).apply()
            taps = ""
            status.text = "ఇప్పుడు 4 రహస్య taps వేయండి (చిన్నవి / పొడవైనవి)"
        } else if (hash(pin) == prefs.getString("pin", null)) unlock()
        else fail()
    }

    private fun onTap(t: String) {
        if (blocked()) return
        if (isSetup && prefs.getString("pin", null) == null) {
            status.text = "ముందు PIN పెట్టండి"
            return
        }
        taps += t
        status.text = "●".repeat(taps.length)
        if (taps.length < 4) return

        val entered = taps
        taps = ""
        if (isSetup) {
            prefs.edit().putString("taps", hash(entered)).apply()
            status.text = "Save అయింది. తెరవడానికి అవే taps వేయండి"
        } else if (hash(entered) == prefs.getString("taps", null)) unlock()
        else fail()
    }

    private fun unlock() {
        wrong = 0
        status.text = "✅ తెరుచుకుంది"
        // ఇక్కడ మీ యాప్ అసలు screen తెరవండి
    }

    private fun fail() {
        wrong++
        status.text = "❌ తప్పు"
        if (wrong >= 5) {
            wrong = 0
            blockedUntil = SystemClock.elapsedRealtime() + 30_000
            status.text = "30 సెకన్లు ఆగండి"
        }
    }
}

// వేలిముద్ర బొమ్మ
class FingerView(context: Context, private val onTap: (Boolean) -> Unit) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 10f
        color = Color.rgb(0, 150, 136)
    }

    override fun onDraw(canvas: Canvas) {
        val x = width / 2f
        val y = height / 2f
        for (i in 1..7) {
            val r = i * 30f
            canvas.drawArc(x - r, y - r * 1.25f, x + r, y + r * 1.25f,
                150f + i * 5, 270f - i * 8, false, paint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP)
            onTap(event.eventTime - event.downTime >= 500)
        return true
    }
}
