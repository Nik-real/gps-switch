package ru.gpsswitch.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : Activity() {
    private lateinit var lat: EditText
    private lateinit var lon: EditText
    private lateinit var map: WebView
    private val requestCode = 41

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(18, 18, 18, 12) }
        root.addView(TextView(this).apply { text = "GPS Switch"; textSize = 25f })
        root.addView(TextView(this).apply { text = "Выберите точку на карте или введите координаты. Подмена действует, пока включена."; textSize = 14f })

        map = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            webChromeClient = WebChromeClient()
            webViewClient = WebViewClient()
            addJavascriptInterface(MapBridge(), "AndroidBridge")
            loadUrl("file:///android_asset/map.html")
        }
        root.addView(map, LinearLayout.LayoutParams(-1, 0, 1f))

        lat = EditText(this).apply { hint = "Широта"; setSingleLine(true); setText("55.751244"); textSize = 16f }
        lon = EditText(this).apply { hint = "Долгота"; setSingleLine(true); setText("37.618423"); textSize = 16f }
        root.addView(lat)
        root.addView(lon)

        root.addView(Button(this).apply {
            text = "Включить / обновить точку"
            setOnClickListener { if (ensurePermissions()) sendLocation(MockLocationService.ACTION_START) }
        })
        root.addView(Button(this).apply {
            text = "Остановить подмену"
            setOnClickListener { startService(Intent(this@MainActivity, MockLocationService::class.java).setAction(MockLocationService.ACTION_STOP)) }
        })
        root.addView(Button(this).apply {
            text = "Открыть настройки фиктивной геолокации"
            setOnClickListener { startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) }
        })
        root.addView(TextView(this).apply {
            text = "Важно: Android может показывать фиктивную геопозицию и другим приложениям, пока подмена включена. Это не изолируется только для Mamba."
            textSize = 12f
        })
        setContentView(root)
    }

    private fun ensurePermissions(): Boolean {
        val needed = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) needed.add(Manifest.permission.POST_NOTIFICATIONS)
        val missing = needed.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) { ActivityCompat.requestPermissions(this, missing.toTypedArray(), requestCode); return false }
        return true
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == this.requestCode && grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) sendLocation(MockLocationService.ACTION_START)
    }

    private fun sendLocation(action: String) {
        val a = lat.text.toString().replace(',', '.').toDoubleOrNull()
        val b = lon.text.toString().replace(',', '.').toDoubleOrNull()
        if (a == null || b == null || a !in -90.0..90.0 || b !in -180.0..180.0) {
            Toast.makeText(this, "Проверьте координаты", Toast.LENGTH_SHORT).show(); return
        }
        val intent = Intent(this, MockLocationService::class.java).setAction(action)
            .putExtra("lat", a).putExtra("lon", b)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ContextCompat.startForegroundService(this, intent) else startService(intent)
        Toast.makeText(this, "Координаты отправлены", Toast.LENGTH_SHORT).show()
    }

    inner class MapBridge {
        @JavascriptInterface fun setCoordinates(latitude: Double, longitude: Double) {
            runOnUiThread { lat.setText(latitude.toString()); lon.setText(longitude.toString()) }
        }
    }
}
