package io.github.icaromol.uvctvcam

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class Config(
    val port: Int = 8080,
    val width: Int = 1280,
    val height: Int = 720,
    val fps: Int = 10,
    val user: String = "",
    val password: String = "",
    val enabled: Boolean = true,
)

object ConfigStore {
    private lateinit var prefs: SharedPreferences
    private val state = MutableStateFlow(Config())
    val config: StateFlow<Config> = state

    @Synchronized
    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences("config", Context.MODE_PRIVATE)
        val d = Config()
        state.value = Config(
            port = prefs.getInt("port", d.port),
            width = prefs.getInt("width", d.width),
            height = prefs.getInt("height", d.height),
            fps = prefs.getInt("fps", d.fps),
            user = prefs.getString("user", d.user)!!,
            password = prefs.getString("password", d.password)!!,
            enabled = prefs.getBoolean("enabled", d.enabled),
        )
    }

    @Synchronized
    fun update(change: (Config) -> Config) {
        val next = change(state.value)
        prefs.edit()
            .putInt("port", next.port)
            .putInt("width", next.width)
            .putInt("height", next.height)
            .putInt("fps", next.fps)
            .putString("user", next.user)
            .putString("password", next.password)
            .putBoolean("enabled", next.enabled)
            .apply()
        state.value = next
    }
}
