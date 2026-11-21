package dev.icaromol.uvctvcam

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** `am broadcast -n dev.icaromol.uvctvcam/.ConfigReceiver -a dev.icaromol.uvctvcam.CONFIG --es user u --es pass p ...` (only the ADB shell holds DUMP). */
class ConfigReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ConfigStore.init(context)
        val extras = intent.extras ?: return
        val size = Regex("""(\d{2,4})x(\d{2,4})""").matchEntire(extras.getString("size", ""))
        ConfigStore.update {
            it.copy(
                port = if (extras.containsKey("port")) extras.getInt("port") else it.port,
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
