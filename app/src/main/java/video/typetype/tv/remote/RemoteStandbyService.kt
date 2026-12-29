package video.typetype.tv.remote

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import video.typetype.tv.TypeTypeApp
import video.typetype.tv.resources.R

// Android ends the process of a closed app; this keeps it, and with it the line the station holds.
class RemoteStandbyService : Service() {
    private val scope = MainScope()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onCreate() {
        super.onCreate()
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE else 0
        try {
            ServiceCompat.startForeground(this, NOTIFICATION, notification(), type)
        } catch (refused: IllegalStateException) {
            Log.w(TAG, "Android refused to keep the app reachable", refused)
            stopSelf()
            return
        }
        val reach = (application as TypeTypeApp).container.reach
        reach.start()
        scope.launch { reach.restoreAccount() }
        scope.launch {
            reach.whenClosed.first { !it }
            stopSelf()
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun notification(): Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = getString(R.string.settings_standby)
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(NotificationChannel(CHANNEL, name, NotificationManager.IMPORTANCE_MIN))
        }
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_typetype_mark)
            .setContentTitle(getString(R.string.settings_standby_notification))
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
    }

    companion object {
        private const val TAG = "RemoteStandby"
        private const val CHANNEL = "standby"
        private const val NOTIFICATION = 1

        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, RemoteStandbyService::class.java))
            } catch (refused: IllegalStateException) {
                Log.w(TAG, "Android refused to start the service", refused)
            }
        }
    }
}
