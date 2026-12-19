package ostie.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.LocationListener
import android.location.LocationManager
import android.os.IBinder
import android.widget.Toast
import ostie.core.AuthorId
import ostie.core.HybridClock
import ostie.core.Session
import ostie.core.grid.LatLon
import java.io.File

/**
 * Keeps the track recording with the screen off, the phone locked or OSTIE in the background (B2): a foreground
 * service of type location, with its notification, for as long as [TrackKeeper] records. The fixes go to the same
 * recorder as on screen; GPS only, at the same pace as on screen, nothing asked from the network.
 */
class TrackService : Service() {
    private val keeper by lazy { keeper(this) }
    private val locations by lazy { getSystemService(LocationManager::class.java) }

    // The screen feeds the same recorder while it is shown: a fix given twice is kept once (10 m apart at least).
    private val onLocation =
        LocationListener { fix ->
            runCatching { LatLon(fix.latitude, fix.longitude) }.getOrNull()?.let(keeper.track::record)
        }

    override fun onBind(intent: Intent?): IBinder? = null

    @SuppressLint("MissingPermission")
    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        // Restarted by Android after a kill, with the position taken away or the track stopped: nothing to keep. The
        // screen starts the service only when it is SERVICE, so a start that must reach startForeground never stops here.
        val position =
            checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (keeper.offScreen(position) != TrackKeeper.OffScreen.SERVICE) {
            stopSelf()
            return START_NOT_STICKY
        }
        try {
            startForeground(NOTIFICATION, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
            locations.requestLocationUpdates(LocationManager.GPS_PROVIDER, GPS_EVERY_MS, 0f, onLocation)
        } catch (e: Exception) {
            // Location refused, a start Android does not allow from the background, or no GPS: on screen only.
            Toast.makeText(this, R.string.track_screen_on_only, Toast.LENGTH_LONG).show()
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        locations.removeUpdates(onLocation)
        keeper.track.flush()
        super.onDestroy()
    }

    private fun notification(): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.track_channel), NotificationManager.IMPORTANCE_LOW),
        )
        val open =
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE,
            )
        return Notification
            .Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle(getString(R.string.track_notification_title))
            .setContentText(getString(R.string.track_notification_text))
            .setContentIntent(open)
            .setOngoing(true)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    companion object {
        /** Every second, as on screen; the recorder keeps a point every 10 m at least. */
        const val GPS_EVERY_MS = 1000L
        private const val CHANNEL = "track"
        private const val NOTIFICATION = 1
        private var kept: TrackKeeper? = null

        /** The one keeper of the process, read from the phone's files at first use. Main thread only. */
        fun keeper(context: Context): TrackKeeper =
            kept ?: run {
                val app = context.applicationContext
                val prefs = app.getSharedPreferences("ostie", MODE_PRIVATE)
                val me =
                    prefs.getString("author", null)?.let(::AuthorId)
                        ?: AuthorId.new().also { prefs.edit().putString("author", it.value).apply() }
                val clock = HybridClock(me, System::currentTimeMillis)
                TrackKeeper(
                    File(app.filesDir, "sessions").apply { mkdirs() },
                    File(app.filesDir, "recording"),
                    me,
                    clock,
                ) {
                    Session.create(app.getString(R.string.default_session_name), me, clock)
                }.also { kept = it }
            }
    }
}
