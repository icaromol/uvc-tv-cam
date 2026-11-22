package io.github.icaromol.uvctvcam

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.TextView
import java.net.Inet4Address
import java.net.NetworkInterface

class MainActivity : Activity() {
    private lateinit var text: TextView
    private val ui = Handler(Looper.getMainLooper())
    private val refresh = object : Runnable {
        override fun run() {
            text.text = render()
            ui.postDelayed(this, 2_000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ConfigStore.init(this)
        text = TextView(this).apply {
            textSize = 28f
            gravity = Gravity.CENTER
            setPadding(64, 64, 64, 64)
        }
        setContentView(text)

        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            CameraService.start(this)
        } else {
            requestPermissions(arrayOf(Manifest.permission.CAMERA), 1)
        }

        if (intent.getBooleanExtra(EXTRA_FROM_BOOT, false)) {
            finish()
        }
    }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, results: IntArray) {
        if (results.firstOrNull() == PackageManager.PERMISSION_GRANTED) CameraService.start(this)
    }

    override fun onResume() {
        super.onResume()
        ui.post(refresh)
    }

    override fun onPause() {
        ui.removeCallbacks(refresh)
        super.onPause()
    }

    private fun render(): String {
        val status = CameraService.current?.statusLine() ?: "service not running"
        return "UVC TV Cam\nhttp://${localIp()}:${ConfigStore.config.value.port}/snapshot.jpg\n\n$status"
    }

    private fun localIp(): String =
        NetworkInterface.getNetworkInterfaces().toList()
            .flatMap { it.inetAddresses.toList() }
            .firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
            ?.hostAddress ?: "?"

    companion object {
        const val EXTRA_FROM_BOOT = "from_boot"
    }
}
