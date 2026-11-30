package io.github.icaromol.uvctvcam

import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.params.OutputConfiguration
import android.hardware.camera2.params.SessionConfiguration
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import android.util.Range
import android.util.Size
import java.util.concurrent.Executor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

class Frame(val sinceOpen: Int, val jpeg: ByteArray)

class CameraSource(context: Context, private val config: () -> Config) {
    private val manager = context.getSystemService(CameraManager::class.java)
    private val thread = HandlerThread("uvc-camera").apply { start() }
    private val handler = Handler(thread.looper)
    private val executor = Executor { handler.post(it) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val lock = Any()
    private var clients = 0
    private var generation = 0
    private var closeJob: Job? = null
    private var retryJob: Job? = null
    private var watchdogJob: Job? = null
    private var opening = false
    private var device: CameraDevice? = null
    private var session: CameraCaptureSession? = null
    private var reader: ImageReader? = null
    private var framesSinceOpen = 0

    @Volatile
    private var lastFrameAt = 0L

    private val _frames = MutableStateFlow<Frame?>(null)
    val frames: StateFlow<Frame?> = _frames

    @Volatile
    var lastError: String? = null
        private set

    @Volatile
    var streamSize: Size? = null
        private set

    val isOpen: Boolean get() = synchronized(lock) { device != null }
    val clientCount: Int get() = synchronized(lock) { clients }

    fun acquire() = synchronized(lock) {
        clients++
        closeJob?.cancel()
        closeJob = null
        if (device == null && !opening && config().enabled) open()
    }

    fun release() = synchronized(lock) {
        clients--
        if (clients == 0) {
            closeJob = scope.launch {
                delay(CLOSE_DELAY_MS)
                val closed = synchronized(lock) { (clients == 0).also { if (it) close() } }
                if (closed) System.gc()
            }
        }
    }

    suspend fun snapshot(): ByteArray {
        acquire()
        try {
            val frame = withTimeout(SNAPSHOT_TIMEOUT_MS) {
                frames.first { it != null && it.sinceOpen >= SETTLE_FRAMES }!!
            }
            return frame.jpeg
        } finally {
            release()
        }
    }

    /** Applies a changed config: closes the camera, and reopens it if someone is still watching and it is enabled. */
    fun restart() = synchronized(lock) {
        close()
        if (clients > 0 && config().enabled) open()
    }

    fun shutdown() {
        synchronized(lock) {
            clients = 0
            close()
        }
        thread.quitSafely()
    }

    private fun pickCameraId(): String {
        val ids = manager.cameraIdList
        return ids.firstOrNull {
            manager.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) ==
                CameraCharacteristics.LENS_FACING_EXTERNAL
        } ?: ids.firstOrNull() ?: error("no camera")
    }

    private fun pickSize(id: String, want: Config): Size {
        val sizes = manager.getCameraCharacteristics(id)
            .get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)!!
            .getOutputSizes(ImageFormat.JPEG)
        return sizes.firstOrNull { it.width == want.width && it.height == want.height }
            ?: sizes.minByOrNull { Math.abs(it.width * it.height - want.width * want.height) }!!
    }

    private fun open() {
        opening = true
        val gen = ++generation
        try {
            val id = pickCameraId()
            manager.openCamera(id, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    val keep = synchronized(lock) {
                        opening = false
                        val ok = gen == generation && clients > 0
                        if (ok) {
                            device = camera
                            lastFrameAt = SystemClock.elapsedRealtime()
                            watchdogJob = scope.launch { watchStalls(gen) }
                        }
                        ok
                    }
                    if (keep) startSession(camera, id, gen) else camera.close()
                }

                override fun onDisconnected(camera: CameraDevice) {
                    camera.close()
                    lostIfCurrent(gen, "disconnected")
                }

                override fun onError(camera: CameraDevice, error: Int) {
                    camera.close()
                    lostIfCurrent(gen, "error $error")
                }
            }, handler)
        } catch (e: Exception) {
            lostIfCurrent(gen, "open failed: ${e.message}")
        }
    }

    private fun startSession(camera: CameraDevice, id: String, gen: Int) {
        try {
            val cfg = config()
            val size = pickSize(id, cfg)
            val imageReader = ImageReader.newInstance(size.width, size.height, ImageFormat.JPEG, 2)
            imageReader.setOnImageAvailableListener({ r ->
                val image = r.acquireLatestImage() ?: return@setOnImageAvailableListener
                try {
                    val buffer = image.planes[0].buffer
                    val bytes = ByteArray(buffer.remaining()).also { buffer.get(it) }
                    framesSinceOpen++
                    lastFrameAt = SystemClock.elapsedRealtime()
                    _frames.value = Frame(framesSinceOpen, bytes)
                } finally {
                    image.close()
                }
            }, handler)
            synchronized(lock) {
                if (gen != generation) {
                    imageReader.close()
                    return
                }
                reader = imageReader
                streamSize = size
                framesSinceOpen = 0
                _frames.value = null
            }
            val callback = object : CameraCaptureSession.StateCallback() {
                override fun onConfigured(s: CameraCaptureSession) {
                    val current = synchronized(lock) { (gen == generation).also { if (it) session = s } }
                    if (!current) {
                        s.close()
                        return
                    }
                    try {
                        val request = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                            addTarget(imageReader.surface)
                            set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, Range(cfg.fps, cfg.fps))
                        }.build()
                        s.setRepeatingRequest(request, null, handler)
                        lastError = null
                        Log.i(TAG, "streaming ${size.width}x${size.height}")
                    } catch (e: Exception) {
                        lostIfCurrent(gen, "request failed: ${e.message}")
                    }
                }

                override fun onConfigureFailed(s: CameraCaptureSession) = lostIfCurrent(gen, "configure failed")
            }
            camera.createCaptureSession(
                SessionConfiguration(
                    SessionConfiguration.SESSION_REGULAR,
                    listOf(OutputConfiguration(imageReader.surface)),
                    executor,
                    callback,
                ),
            )
        } catch (e: Exception) {
            lostIfCurrent(gen, "session failed: ${e.message}")
        }
    }

    private suspend fun watchStalls(gen: Int) {
        while (true) {
            delay(STALL_CHECK_MS)
            val stalled = synchronized(lock) {
                gen == generation && device != null && clients > 0 &&
                    SystemClock.elapsedRealtime() - lastFrameAt > STALL_MS
            }
            if (stalled) {
                lostIfCurrent(gen, "stalled: no frames for ${STALL_MS / 1000}s")
                return
            }
            if (synchronized(lock) { gen != generation }) return
        }
    }

    private fun lostIfCurrent(gen: Int, reason: String) {
        synchronized(lock) {
            if (gen != generation) return
            Log.w(TAG, "camera lost: $reason")
            lastError = reason
            close()
            if (clients > 0 && config().enabled) {
                retryJob = scope.launch {
                    delay(RETRY_DELAY_MS)
                    synchronized(lock) {
                        if (clients > 0 && device == null && !opening && config().enabled) open()
                    }
                }
            }
        }
    }

    private fun close() {
        generation++
        retryJob?.cancel()
        retryJob = null
        watchdogJob?.cancel()
        watchdogJob = null
        runCatching { session?.close() }
        runCatching { device?.close() }
        runCatching { reader?.close() }
        session = null
        device = null
        reader = null
        streamSize = null
        opening = false
        _frames.value = null
    }

    companion object {
        private const val TAG = "uvc-camera"
        private const val CLOSE_DELAY_MS = 10_000L
        private const val RETRY_DELAY_MS = 2_000L
        private const val SNAPSHOT_TIMEOUT_MS = 8_000L
        private const val SETTLE_FRAMES = 12
        private const val STALL_MS = 6_000L
        private const val STALL_CHECK_MS = 2_000L
    }
}
