package dev.icaromol.uvctvcam

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.util.Log

class CameraService : Service() {
    private var source: CameraSource? = null
    private var server: CameraHttpServer? = null

    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Camera server", NotificationManager.IMPORTANCE_MIN),
        )
        val notification = Notification.Builder(this, CHANNEL)
            .setContentTitle("UVC TV Cam")
            .setContentText("Camera server running")
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .build()
        startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA)

        val config = Config()
        val cameraSource = CameraSource(this) { config }
        source = cameraSource
        server = CameraHttpServer(cameraSource, config.port).also {
            runCatching { it.start() }.onFailure { e ->
                Log.e(TAG, "server start failed: ${e.message}")
                lastError = "server start failed: ${e.message}"
            }
        }
        current = this
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        current = null
        server?.stop()
        source?.shutdown()
        super.onDestroy()
    }

    fun statusLine(): String {
        val s = source ?: return "starting"
        val state = if (s.isOpen) "camera open, ${s.clientCount} client(s)" else "camera idle"
        val err = (s.lastError ?: lastError)?.let { "\nlast error: $it" } ?: ""
        return state + err
    }

    companion object {
        private const val TAG = "uvc-service"
        private const val CHANNEL = "camera-server"
        private const val NOTIFICATION_ID = 1

        @Volatile
        var current: CameraService? = null

        @Volatile
        private var lastError: String? = null

        fun start(context: Context) {
            context.startForegroundService(Intent(context, CameraService::class.java))
        }
    }
}
