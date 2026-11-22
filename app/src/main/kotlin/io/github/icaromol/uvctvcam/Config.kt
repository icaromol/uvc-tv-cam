package io.github.icaromol.uvctvcam

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import java.security.MessageDigest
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

val FPS_RANGE = 1..30
val PORT_RANGE = 1024..65535

private val SIZE_REGEX = Regex("""(\d{2,4})x(\d{2,4})""")

fun parseSize(text: String): Pair<Int, Int>? =
    SIZE_REGEX.matchEntire(text)?.let { it.groupValues[1].toInt() to it.groupValues[2].toInt() }

fun Config.accepts(user: String, password: String): Boolean =
    this.user.isNotEmpty() && this.password.isNotEmpty() &&
        MessageDigest.isEqual(user.toByteArray(), this.user.toByteArray()) &&
        MessageDigest.isEqual(password.toByteArray(), this.password.toByteArray())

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
