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
        val size = Regex("""(\d{2,4})x(\d{2,4})""").matchEntire(extras.getString("size", ""))
        val port = if (extras.containsKey("port")) extras.getInt("port") else null
        if (port != null && port !in 1024..65535) Log.w("uvc-config", "ignoring invalid port $port")
        ConfigStore.update {
            it.copy(
                port = port?.takeIf { it in 1024..65535 } ?: it.port,
                width = size?.groupValues?.get(1)?.toInt() ?: it.width,
                height = size?.groupValues?.get(2)?.toInt() ?: it.height,
                fps = if (extras.containsKey("fps")) extras.getInt("fps").coerceIn(1, 30) else it.fps,
                user = extras.getString("user", it.user),
                password = extras.getString("pass", it.password),
                enabled = if (extras.containsKey("enabled")) extras.getBoolean("enabled") else it.enabled,
            )
        }
    }
}
