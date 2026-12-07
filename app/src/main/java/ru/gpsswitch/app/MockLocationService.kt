package ru.gpsswitch.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.IBinder
import android.os.SystemClock

class MockLocationService : Service() {
    private lateinit var lm: LocationManager
    private val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)

    override fun onCreate() {
        super.onCreate()
        lm = getSystemService(LOCATION_SERVICE) as LocationManager
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel("gps_switch", "GPS Switch", NotificationManager.IMPORTANCE_LOW))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> { stopMocking(); stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(); return START_NOT_STICKY }
            ACTION_START -> {
                startForeground(7, notification())
                val lat = intent.getDoubleExtra("lat", 55.751244)
                val lon = intent.getDoubleExtra("lon", 37.618423)
                try { installProviders(); pushLocation(lat, lon) }
                catch (_: SecurityException) { stopSelf() }
                catch (_: IllegalArgumentException) { stopSelf() }
            }
        }
        return START_STICKY
    }

    private fun notification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "gps_switch") else Notification.Builder(this)
        return builder.setContentTitle("GPS Switch активен")
            .setContentText("Передаются выбранные координаты")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setOngoing(true).build()
    }

    @Suppress("DEPRECATION")
    private fun installProviders() {
        for (p in providers) {
            try { lm.removeTestProvider(p) } catch (_: Exception) {}
            lm.addTestProvider(p, false, true, true, false, true, true, true, 1, 1)
            lm.setTestProviderEnabled(p, true)
        }
    }

    @Suppress("DEPRECATION")
    private fun pushLocation(lat: Double, lon: Double) {
        for (p in providers) {
            val loc = Location(p).apply {
                latitude = lat; longitude = lon; accuracy = 4f
                altitude = 0.0; speed = 0f; bearing = 0f
                time = System.currentTimeMillis()
                elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
            }
            lm.setTestProviderLocation(p, loc)
        }
    }

    @Suppress("DEPRECATION")
    private fun stopMocking() {
        for (p in providers) {
            try { lm.setTestProviderEnabled(p, false); lm.removeTestProvider(p) } catch (_: Exception) {}
        }
    }

    override fun onDestroy() { stopMocking(); super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "ru.gpsswitch.START"
        const val ACTION_STOP = "ru.gpsswitch.STOP"
    }
}
