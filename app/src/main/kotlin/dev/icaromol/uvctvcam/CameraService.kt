package dev.icaromol.uvctvcam

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import java.io.IOException
import java.net.InetSocketAddress
import java.net.ServerSocket

class CameraService : Service() {
    private var source: CameraSource? = null
    private var server: CameraHttpServer? = null
    private val config = Config()
    private val main = Handler(Looper.getMainLooper())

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

        source = CameraSource(this) { config }
        startServer()
        current = this
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startServer() {
        val src = source ?: return
        if (!portIsFree()) {
            lastError = "port ${config.port} in use"
            Log.e(TAG, lastError!!)
            main.postDelayed(::startServer, SERVER_RETRY_MS)
            return
        }
        server = CameraHttpServer(src, config).also { it.start() }
        lastError = null
    }

    // Ktor CIO reports a bind failure from a worker coroutine and kills the process, so check first.
    private fun portIsFree(): Boolean = try {
        ServerSocket().use {
            it.reuseAddress = true
            it.bind(InetSocketAddress(config.port))
        }
        true
    } catch (e: IOException) {
        false
    }

    override fun onDestroy() {
        main.removeCallbacksAndMessages(null)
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
        private const val SERVER_RETRY_MS = 5_000L

        @Volatile
        var current: CameraService? = null

        @Volatile
        private var lastError: String? = null

        fun start(context: Context) {
            context.startForegroundService(Intent(context, CameraService::class.java))
        }
    }
}
