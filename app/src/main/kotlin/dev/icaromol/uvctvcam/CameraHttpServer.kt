package dev.icaromol.uvctvcam

import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.cio.CIO
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import kotlinx.coroutines.TimeoutCancellationException

class CameraHttpServer(private val source: CameraSource, port: Int) {
    private val server: EmbeddedServer<*, *> = embeddedServer(CIO, port = port, host = "0.0.0.0") {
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
        }
    }

    fun start() {
        server.start(wait = false)
    }

    fun stop() {
        server.stop(500, 1000)
    }
}
