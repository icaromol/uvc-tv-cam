package dev.icaromol.uvctvcam

import android.os.Debug
import android.os.SystemClock
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.cio.CIO
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondBytesWriter
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.utils.io.writeStringUtf8
import io.ktor.utils.io.writeFully
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.filterNotNull
import org.json.JSONObject

class CameraHttpServer(
    private val source: CameraSource,
    private val config: Config,
) {
    private val startedAt = SystemClock.elapsedRealtime()

    private val server: EmbeddedServer<*, *> = embeddedServer(CIO, port = config.port, host = "0.0.0.0") {
        routing {
            get("/snapshot.jpg") {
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
                val minIntervalMs = 1000L / config.fps
                source.acquire()
                try {
                    call.respondBytesWriter(ContentType.parse("multipart/x-mixed-replace; boundary=$BOUNDARY")) {
                        var lastSentAt = 0L
                        source.frames.filterNotNull().collect { frame ->
                            val now = SystemClock.elapsedRealtime()
                            if (now - lastSentAt < minIntervalMs) return@collect
                            lastSentAt = now
                            writeStringUtf8(
                                "--$BOUNDARY\r\nContent-Type: image/jpeg\r\nContent-Length: ${frame.jpeg.size}\r\n\r\n",
                            )
                            writeFully(frame.jpeg)
                            writeStringUtf8("\r\n")
                            flush()
                        }
                    }
                } finally {
                    source.release()
                }
            }

            get("/status") {
                call.respondText(status().toString(), ContentType.Application.Json)
            }
        }
    }

    private fun status() = JSONObject().apply {
        put("camera_open", source.isOpen)
        put("clients", source.clientCount)
        put("size", source.streamSize?.let { "${it.width}x${it.height}" } ?: JSONObject.NULL)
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
        private const val BOUNDARY = "frame"
    }
}
