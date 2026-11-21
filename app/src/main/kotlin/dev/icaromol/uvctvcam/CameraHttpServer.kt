package dev.icaromol.uvctvcam

import android.os.Debug
import android.os.SystemClock
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.UserIdPrincipal
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.basic
import io.ktor.server.cio.CIO
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.request.receiveText
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondBytesWriter
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.utils.io.writeFully
import io.ktor.utils.io.writeStringUtf8
import java.security.MessageDigest
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONException
import org.json.JSONObject

class CameraHttpServer(private val source: CameraSource, port: Int) {
    private val startedAt = SystemClock.elapsedRealtime()
    private val config get() = ConfigStore.config.value

    private val server: EmbeddedServer<*, *> = embeddedServer(CIO, port = port, host = "0.0.0.0") {
        install(Authentication) {
            basic(AUTH) {
                realm = "uvc-tv-cam"
                validate { credentials ->
                    val c = config
                    val ok = c.user.isNotEmpty() && c.password.isNotEmpty() &&
                        same(credentials.name, c.user) && same(credentials.password, c.password)
                    if (ok) UserIdPrincipal(credentials.name) else null
                }
            }
        }

        routing {
            authenticate(AUTH) {
                get("/snapshot.jpg") {
                    if (!config.enabled) return@get call.respondText("disabled", status = HttpStatusCode.ServiceUnavailable)
                    try {
                        call.respondBytes(source.snapshot(), ContentType.Image.JPEG)
                    } catch (e: TimeoutCancellationException) {
                        call.respondText(
                            "camera unavailable: ${source.lastError ?: "no frames"}",
                            status = HttpStatusCode.ServiceUnavailable,
                        )
                    }
                }

                get("/stream.mjpg") {
                    if (!config.enabled) return@get call.respondText("disabled", status = HttpStatusCode.ServiceUnavailable)
                    source.acquire()
                    try {
                        call.respondBytesWriter(ContentType.parse("multipart/x-mixed-replace; boundary=$BOUNDARY")) {
                            coroutineScope {
                                val sender = launch {
                                    var nextAt = 0L
                                    source.frames.filterNotNull().collect { frame ->
                                        val now = SystemClock.elapsedRealtime()
                                        if (now < nextAt) return@collect
                                        val interval = 1000L / config.fps
                                        nextAt = maxOf(nextAt + interval, now - interval)
                                        writeStringUtf8(
                                            "--$BOUNDARY\r\nContent-Type: image/jpeg\r\nContent-Length: ${frame.jpeg.size}\r\n\r\n",
                                        )
                                        writeFully(frame.jpeg)
                                        writeStringUtf8("\r\n")
                                        flush()
                                    }
                                }
                                launch {
                                    ConfigStore.config.first { !it.enabled }
                                    sender.cancel()
                                }
                            }
                        }
                    } finally {
                        source.release()
                    }
                }

                get("/status") {
                    call.respondText(status().toString(), ContentType.Application.Json)
                }

                post("/enabled") {
                    val body = parseBody(call.receiveText()) ?: return@post badRequest(call)
                    if (!body.has("enabled")) return@post badRequest(call)
                    val enabled = body.optBoolean("enabled")
                    ConfigStore.update { it.copy(enabled = enabled) }
                    call.respondText(status().toString(), ContentType.Application.Json)
                }

                post("/settings") {
                    val body = parseBody(call.receiveText()) ?: return@post badRequest(call)
                    val size = body.optString("size", "")
                    val match = Regex("""(\d{2,4})x(\d{2,4})""").matchEntire(size)
                    val fps = body.optInt("fps", config.fps)
                    if ((size.isNotEmpty() && match == null) || fps !in 1..30) return@post badRequest(call)
                    ConfigStore.update {
                        it.copy(
                            width = match?.groupValues?.get(1)?.toInt() ?: it.width,
                            height = match?.groupValues?.get(2)?.toInt() ?: it.height,
                            fps = fps,
                        )
                    }
                    call.respondText(status().toString(), ContentType.Application.Json)
                }
            }
        }
    }

    private suspend fun badRequest(call: io.ktor.server.application.ApplicationCall) =
        call.respondText("bad request", status = HttpStatusCode.BadRequest)

    private fun parseBody(text: String): JSONObject? = try {
        JSONObject(text)
    } catch (e: JSONException) {
        null
    }

    private fun same(a: String, b: String) = MessageDigest.isEqual(a.toByteArray(), b.toByteArray())

    private fun status() = JSONObject().apply {
        put("enabled", config.enabled)
        put("camera_open", source.isOpen)
        put("clients", source.clientCount)
        put("size", source.streamSize?.let { "${it.width}x${it.height}" } ?: JSONObject.NULL)
        put("configured_size", "${config.width}x${config.height}")
        put("fps", config.fps)
        put("uptime_s", (SystemClock.elapsedRealtime() - startedAt) / 1000)
        put("pss_mb", Debug.getPss() / 1024)
        put("last_error", source.lastError ?: JSONObject.NULL)
    }

    fun start() {
        server.start(wait = false)
    }

    fun stop() {
        server.stop(500, 1000)
    }

    companion object {
        private const val AUTH = "tvcam"
        private const val BOUNDARY = "frame"
    }
}
