package io.github.icaromol.uvctvcam

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/** `am broadcast -n io.github.icaromol.uvctvcam/.ConfigReceiver -a io.github.icaromol.uvctvcam.CONFIG --es user u --es pass p ...` (only the ADB shell holds DUMP). */
class ConfigReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ConfigStore.init(context)
        val extras = intent.extras ?: return
        val sizeText = extras.getString("size")
        val size = sizeText?.let(::parseSize)
        if (sizeText != null && size == null) Log.w("uvc-config", "ignoring invalid size \"$sizeText\"")
        val port = if (extras.containsKey("port")) extras.getInt("port") else null
        if (port != null && port !in PORT_RANGE) Log.w("uvc-config", "ignoring invalid port $port")
        val fps = if (extras.containsKey("fps")) extras.getInt("fps") else null
        if (fps != null && fps !in FPS_RANGE) Log.w("uvc-config", "ignoring invalid fps $fps")
        ConfigStore.update {
            it.copy(
                port = port?.takeIf { it in PORT_RANGE } ?: it.port,
                width = size?.first ?: it.width,
                height = size?.second ?: it.height,
                fps = fps?.takeIf { it in FPS_RANGE } ?: it.fps,
                user = extras.getString("user", it.user),
                password = extras.getString("pass", it.password),
                enabled = if (extras.containsKey("enabled")) extras.getBoolean("enabled") else it.enabled,
            )
        }
    }
}
