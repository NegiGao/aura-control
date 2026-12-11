package tech.devline.scropy_ui

import android.app.Presentation
import android.content.Context
import android.content.pm.ActivityInfo
import android.hardware.display.DisplayManager
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.ViewGroup.LayoutParams
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import tech.devline.scropy_ui.LocalizedText as Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import tech.devline.scropy_ui.adb.AdbConnection
import tech.devline.scropy_ui.adb.DeviceIdentityException
import tech.devline.scropy_ui.scrcpy.AudioPlayer
import tech.devline.scropy_ui.scrcpy.ControlSender
import tech.devline.scropy_ui.scrcpy.ScrcpySession
import tech.devline.scropy_ui.scrcpy.VideoDecoder
import tech.devline.scropy_ui.ui.components.AuraIcons
import tech.devline.scropy_ui.ui.motion.AuraMotion
import tech.devline.scropy_ui.ui.motion.LiveStatusDot
import tech.devline.scropy_ui.ui.motion.OpticalConnectBeacon
import tech.devline.scropy_ui.ui.motion.auraPressScale
import tech.devline.scropy_ui.ui.motion.rememberReducedMotion
import tech.devline.scropy_ui.ui.theme.AuraCanvasDark
import tech.devline.scropy_ui.ui.theme.AuraCyanContainerDark
import tech.devline.scropy_ui.ui.theme.AuraCyanDark
import tech.devline.scropy_ui.ui.theme.AuraDeckBorder
import tech.devline.scropy_ui.ui.theme.AuraDeckChipSurface
import tech.devline.scropy_ui.ui.theme.AuraDeckScrim
import tech.devline.scropy_ui.ui.theme.AuraErrorDark
import tech.devline.scropy_ui.ui.theme.AuraInkDark
import tech.devline.scropy_ui.ui.theme.AuraInkMutedDark
import tech.devline.scropy_ui.ui.theme.AuraLiveGreen
import tech.devline.scropy_ui.ui.theme.AuraOnCyanContainerDark
import tech.devline.scropy_ui.ui.theme.AuraWarningAmber
import tech.devline.scropy_ui.ui.theme.ScropyTheme
import tech.devline.scropy_ui.ui.theme.TabularMonoStyle

enum class StreamQuality(
    val label: String,
    val maxSize: Int,
    val videoBitRate: Int,
) {
    // Keep the decoder-compatible 1280x800 frame size, but lower the bitrate.
    // This trades fine detail for stable 60 fps playback on Beam Pro.
    SMOOTH("滑らか", 1280, 2_500_000),
    LOW("低", 1280, 4_000_000),
    MEDIUM("中", 1600, 6_000_000),
    HIGH("高", 1920, 8_000_000);

    // AURA's usual 16:10 display; maxSize limits the long edge, not the height.
    val resolutionLabel: String
        get() = when (maxSize) {
            1600 -> "1000p"
            1920 -> "1200p"
            else -> "800p"
        }

    companion object {
        fun from(value: String?, fallback: StreamQuality = SMOOTH): StreamQuality =
            entries.firstOrNull { it.name == value } ?: fallback
    }
}

enum class StreamFrameRate(val label: String, val fps: Int) {
    FPS_30("30fps", 30),
    FPS_60("60fps", 60);

    companion object {
        fun from(value: String?): StreamFrameRate =
            entries.firstOrNull { it.name == value } ?: FPS_60
    }
}

class StreamActivity : ComponentActivity() {

    companion object {
        const val EXTRA_HOST = "host"
        const val EXTRA_PORT = "port"
        const val EXTRA_SERIAL = "serial"
        const val EXTRA_USB_DEVICE = "usb_device"
        const val EXTRA_QUALITY = "quality"
        const val EXTRA_FRAME_RATE = "frame_rate"

        @Volatile
        var isActive: Boolean = false
            private set

        private const val OUTPUT_WIDTH = 1920
        private const val OUTPUT_HEIGHT = 1200
    }

    // ─── Session state ────────────────────────────────────────────────────────
    @Volatile private var adbConn: AdbConnection? = null
    @Volatile private var remoteHasRoot: Boolean? = null
    private var session:     ScrcpySession? = null
    private var videoDecoder: VideoDecoder? = null
    private var audioPlayer:  AudioPlayer?  = null
    private var controlSender: ControlSender? = null
    private var decodeJob: Job? = null
    private var audioJob:  Job? = null
    private var connectJob: Job? = null
    private var reconnectJob: Job? = null
    private var healthJob: Job? = null
    private var statisticsJob: Job? = null
    private val commandRunner = OrderedCommandRunner()
    private val latestCommand = java.util.concurrent.atomic.AtomicLong()
    @Volatile private var shuttingDown = false
    private lateinit var displayManager: DisplayManager
    private var externalPresentation: AuraOutputPresentation? = null
    // Remembered connection params so we can offer Retry on failure
    private var pendingHost: String? = null
    private var pendingPort: Int = 5555
    private var pendingSerial: String? = null
    private var pendingUsbDevice: UsbDevice? = null
    private var streamQuality: StreamQuality = StreamQuality.SMOOTH
    private var streamFrameRate: StreamFrameRate = StreamFrameRate.FPS_60

    @Volatile private var surface: Surface? = null

    // ─── UI state ─────────────────────────────────────────────────────────────
    private var statusText  = mutableStateOf("接続中…")
    private var errorText   = mutableStateOf<String?>(null)
    private var isConnected = mutableStateOf(false)
    // Whether the remote device's physical screen is currently powered on.
    private var screenOn    = mutableStateOf(true)
    private var controlOnly = mutableStateOf(false)
    private var remoteAspect = mutableFloatStateOf(16f / 10f)
    private var commandStatus = mutableStateOf("")
    private var commandFeedback = mutableStateOf<CommandFeedback?>(null)
    private var audioWarning = mutableStateOf<String?>(null)
    private var videoRates = mutableStateOf(WAITING_VIDEO_RATES)
    private var videoResolution = mutableStateOf("— × —")
    private var puckTemperatureC = mutableStateOf<Int?>(null)
    private var puckBattery = mutableStateOf<PuckBattery?>(null)
    private var puckNetworkOnline = mutableStateOf<Boolean?>(null)
    private var remoteHasRootState = mutableStateOf<Boolean?>(null)
    private var appCountdown = mutableStateOf<AppCountdown?>(null)
    private var externalDisplayAttached = mutableStateOf(false)
    private var externalDisplayStatus = mutableStateOf("Beam Pro 本体表示")
    private val approvedExternalDisplays = mutableSetOf<Int>()
    private val declinedExternalDisplays = mutableSetOf<Int>()
    private var externalDisplayPrompt: android.app.AlertDialog? = null

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = showExternalPresentation()
        override fun onDisplayChanged(displayId: Int) = showExternalPresentation()
        override fun onDisplayRemoved(displayId: Int) {
            approvedExternalDisplays.remove(displayId)
            declinedExternalDisplays.remove(displayId)
            externalDisplayPrompt?.dismiss()
            externalDisplayPrompt = null
            if (externalPresentation?.display?.displayId == displayId) {
                externalPresentation?.dismiss()
                externalPresentation = null
                externalDisplayAttached.value = false
                externalDisplayStatus.value = "Beam Pro 本体表示"
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        isActive = true

        // Go fully immersive — hide status bar and navigation bar
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        // Determine connection mode: USB or TCP
        val usbDevice: UsbDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_USB_DEVICE, UsbDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_USB_DEVICE)
        }

        val host = intent.getStringExtra(EXTRA_HOST)
        val port = intent.getIntExtra(EXTRA_PORT, 5555)
        streamQuality = StreamQuality.from(
            intent.getStringExtra(EXTRA_QUALITY),
            fallback = if (usbDevice == null) StreamQuality.SMOOTH else StreamQuality.LOW,
        )
        streamFrameRate = StreamFrameRate.from(intent.getStringExtra(EXTRA_FRAME_RATE))

        if (usbDevice == null && host == null) { finish(); return }

        pendingHost = host
        pendingPort = port
        pendingSerial = intent.getStringExtra(EXTRA_SERIAL)
        pendingUsbDevice = usbDevice

        displayManager = getSystemService(DISPLAY_SERVICE) as DisplayManager
        displayManager.registerDisplayListener(displayListener, null)
        showExternalPresentation()

        setContent {
            ScropyTheme {
                val connectionStatus = streamConnectionStatus(pendingUsbDevice != null, isConnected.value, errorText.value != null)
                val selectedEdition = PuckEditionState.current.value
                val isUserMode = resolveEffectiveUserMode(selectedEdition, remoteHasRootState.value)
                val editionBadge = when {
                    isUserMode -> "USER"
                    remoteHasRootState.value == true || selectedEdition == PuckEditionMode.USER_DEBUG -> "DEV"
                    else -> null
                }
                BeamProControllerScreen(
                    statusText  = statusText.value,
                    errorText   = errorText.value,
                    isConnected = isConnected.value,
                    screenOn    = screenOn.value,
                    controlOnly = controlOnly.value,
                    isUserMode  = isUserMode,
                    editionBadge = editionBadge,
                    onPanelMode = { if (!controlOnly.value) toggleControlPanel() },
                    remoteAspect = remoteAspect.floatValue,
                    externalDisplayAttached = externalDisplayAttached.value,
                    externalDisplayStatus = externalDisplayStatus.value,
                    streamQuality = streamQuality,
                    streamFrameRate = streamFrameRate,
                    commandStatus = commandStatus.value,
                    commandFeedback = commandFeedback.value,
                    onClearCommandFeedback = {
                        commandFeedback.value = null
                        commandStatus.value = ""
                    },
                    audioWarning = audioWarning.value,
                    connectionStatus = connectionStatus,
                    videoRates = "${videoResolution.value}\n${videoRates.value}",
                    puckTemperature = if (isConnected.value && !controlOnly.value) puckTemperatureLabel(puckTemperatureC.value) else null,
                    puckBattery = if (isConnected.value) puckBattery.value else null,
                    puckNetworkOnline = if (isConnected.value) puckNetworkOnline.value else null,
                    appCountdown = appCountdown.value,
                    onClearAppCountdown = { appCountdown.value = null },
                    onToggleScreen = {
                        val newOn = !screenOn.value
                        screenOn.value = newOn
                        controlSender?.sendDisplayPower(newOn)
                    },
                    onSurfaceReady = ::handleOutputSurfaceReady,
                    onSurfaceDestroyed = ::handleOutputSurfaceDestroyed,
                    onTouchEvent = { ev, w, h -> controlSender?.sendTouchEvent(ev, w, h) },
                    onScrollEvent = { ev, w, h -> controlSender?.sendScrollEvent(ev, w, h) },
                    onDisconnect        = {
                        shuttingDown = true
                        disconnectAll()
                        finish()
                    },
                    onRetry             = ::retryConnection,
                    onCommand           = ::runAuraCommand,
                )
            }
        }
    }

    /**
     * Put the video on a secondary display while this Activity remains on Beam
     * Pro as the controller.  A Presentation gives the two displays independent
     * content instead of Android's normal screen mirroring.
     */
    private fun showExternalPresentation() {
        if (controlOnly.value) return
        val candidates = (
            displayManager.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION).toList() +
                displayManager.displays.toList()
            )
            .distinctBy { it.displayId }
            .filter { it.displayId != Display.DEFAULT_DISPLAY && it.state != Display.STATE_OFF }
        val target = candidates.firstOrNull()

        if (target == null) {
            externalDisplayPrompt?.dismiss()
            externalDisplayPrompt = null
            approvedExternalDisplays.clear()
            declinedExternalDisplays.clear()
            // On Beam Pro itself, use the long side for the 16:10 AURA image.
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            externalPresentation?.dismiss()
            externalPresentation = null
            externalDisplayAttached.value = false
            externalDisplayStatus.value = "Beam Pro 本体表示"
            return
        }
        if (target.displayId !in approvedExternalDisplays) {
            if (!externalDisplayAttached.value) {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
            if (target.displayId in declinedExternalDisplays || externalDisplayPrompt != null) return
            externalDisplayPrompt = android.app.AlertDialog.Builder(this)
                .setTitle(uiText("外部ディスプレイに投影しますか？"))
                .setMessage(uiText("接続先：${target.name}\nキャンセルすると、Beam Pro 本体での投影を続けます。"))
                .setPositiveButton(uiText("外部に投影")) { _, _ ->
                    approvedExternalDisplays.add(target.displayId)
                    externalDisplayPrompt = null
                    showExternalPresentation()
                }
                .setNegativeButton(uiText("キャンセル")) { _, _ ->
                    declinedExternalDisplays.add(target.displayId)
                    externalDisplayPrompt = null
                }
                .setOnCancelListener {
                    declinedExternalDisplays.add(target.displayId)
                    externalDisplayPrompt = null
                }
                .create().also { it.show() }
            return
        }
        // With a second display attached, keep the handheld controller upright.
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        if (externalPresentation?.display?.displayId == target.displayId &&
            externalPresentation?.isShowing == true
        ) return

        externalPresentation?.dismiss()
        externalDisplayAttached.value = true
        externalPresentation = AuraOutputPresentation(
            context = this,
            targetDisplay = target,
            outputWidth = OUTPUT_WIDTH,
            outputHeight = OUTPUT_HEIGHT,
            onSurfaceReady = ::handleOutputSurfaceReady,
            onSurfaceDestroyed = ::handleOutputSurfaceDestroyed,
            onTouchEvent = { ev, w, h -> controlSender?.sendTouchEvent(ev, w, h) },
            onScrollEvent = { ev, w, h -> controlSender?.sendScrollEvent(ev, w, h) },
        ).also { it.show() }
        externalPresentation?.updateAspect(remoteAspect.floatValue)

        val exactMode = target.supportedModes.any {
            it.physicalWidth == OUTPUT_WIDTH && it.physicalHeight == OUTPUT_HEIGHT
        }
        externalDisplayStatus.value = if (exactMode) {
            "外接出力 ${OUTPUT_WIDTH}×${OUTPUT_HEIGHT}（横画面）"
        } else {
            "外接出力 16:10（${OUTPUT_WIDTH}×${OUTPUT_HEIGHT} 基準）"
        }
    }

    private fun handleOutputSurfaceReady(newSurface: Surface) {
        if (controlOnly.value) return
        surface = newSurface
        if (isConnected.value) {
            restartVideoOnSurface(newSurface)
            return
        }
        if (pendingUsbDevice != null || pendingHost != null) startConnection()
    }

    private fun handleOutputSurfaceDestroyed(oldSurface: Surface) {
        if (surface !== oldSurface) return
        surface = null
        videoDecoder?.releaseCodec()
    }

    // ─── Connection lifecycle ─────────────────────────────────────────────────

    private var recoveryFailures = 0
    private var connectedAtMs = 0L

    private fun startConnection(automatic: Boolean = false) {
        if (shuttingDown || isFinishing || isConnected.value || connectJob?.isActive == true) return
        if (!controlOnly.value && surface == null) return
        val attempts = if (automatic) 3 - recoveryFailures else 1
        if (attempts <= 0) {
            errorText.value = "接続が切れました。再接続してください。"
            keepScreenAwake(false)
            clearSessionResources()
            return
        }
        isConnected.value = false
        errorText.value = null
        connectJob = lifecycleScope.launch {
            val ownJob = currentCoroutineContext()[Job]
            try {
                retryConnectionOperation(
                    attempts = attempts,
                    canRetry = { it !is DeviceIdentityException },
                    onAttempt = {
                        if (automatic) {
                            recoveryFailures++
                            statusText.value = "再接続中…（$recoveryFailures/3）"
                            delay(1000L * recoveryFailures)
                        } else {
                            statusText.value = "接続中…"
                        }
                        withContext(Dispatchers.IO) { clearSessionResources() }
                    },
                ) { establishConnection() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("StreamActivity", "Connection failed", e)
                withContext(Dispatchers.IO) { clearSessionResources() }
                isConnected.value = false
                statusText.value = "接続失敗"
                errorText.value = japaneseConnectionError(e)
                keepScreenAwake(false)
            } finally {
                if (connectJob === ownJob) connectJob = null
            }
        }
    }

    private suspend fun establishConnection() {
        var fresh: AdbConnection? = null
        try {
            val usb = pendingUsbDevice
            val connection = if (usb != null) {
                AdbConnection.connectUsb(this, usb, getSystemService(USB_SERVICE) as UsbManager)
            } else {
                AdbConnection.connectTcp(this, pendingHost ?: error("接続先がありません。"), pendingPort)
            }
            fresh = connection
            currentCoroutineContext().ensureActive()
            pendingSerial = withContext(Dispatchers.IO) { connection.verifyDevice(pendingSerial) }
            adbConn = connection
            var probeOutput = ""
            var detectedRoot: Boolean? = null
            for (attempt in 0..1) {
                val raw = withContext(Dispatchers.IO) {
                    runCatching {
                        connection.readCommand("shell:${AuraCommands.rootProbeCommand}", 4_000)
                    }.getOrNull()
                }
                if (!raw.isNullOrBlank()) {
                    probeOutput = raw
                    detectedRoot = parseRootProbeOutput(raw)
                    if (detectedRoot != null) break
                }
                if (attempt == 0) delay(250)
            }
            remoteHasRoot = detectedRoot
            remoteHasRootState.value = detectedRoot
            App.writeDiag("Connected serial=${pendingSerial ?: pendingHost} probe='$probeOutput' remoteHasRoot=$detectedRoot mode=${PuckEditionState.current.value}")

            if (controlOnly.value) {
                val ready = withContext(Dispatchers.IO) {
                    connection.readCommand("shell:echo __AURA_CONTROL_READY__", 5000) == "__AURA_CONTROL_READY__"
                }
                check(ready) { "操作用接続を確認できません。" }
                statusText.value = "操作パネル（投影停止・AURA 接続済み）"
            } else {
                statusText.value = "投影サーバーを起動中…"
                val sess = ScrcpySession.start(
                    context = this, adb = connection, enableAudio = true,
                    maxSize = streamQuality.maxSize, maxFps = streamFrameRate.fps,
                    videoBitRate = streamQuality.videoBitRate,
                )
                session = sess
                currentCoroutineContext().ensureActive()
                val info = sess.deviceInfo
                controlSender = ControlSender(sess.controlStream).also {
                    it.deviceWidth = info.width
                    it.deviceHeight = info.height
                }
                updateVideoSize(connection, info.width, info.height)
                statusText.value = "${info.name} を投影中"
            }

            isConnected.value = true
            errorText.value = null
            connectedAtMs = SystemClock.elapsedRealtime()
            keepScreenAwake(true)
            connection.setDisconnectListener {
                lifecycleScope.launch { onConnectionLost(connection) }
            }
            if (!controlOnly.value) startMedia(connection, session!!)
            startControlHealthCheck(connection)
            fresh = null
        } finally {
            fresh?.let { connection ->
                withContext(NonCancellable + Dispatchers.IO) {
                    connection.setDisconnectListener(null)
                    connection.close()
                }
            }
        }
    }

    private fun startMedia(connection: AdbConnection, sess: ScrcpySession) {
        val info = sess.deviceInfo
        val decoder = VideoDecoder(
            stream = sess.videoStream, codecId = info.videoCodec,
            width = info.width, height = info.height,
            onResize = { w, h ->
                lifecycleScope.launch { updateVideoSize(connection, w, h) }
            },
        )
        videoDecoder = decoder
        statisticsJob?.cancel()
        videoRates.value = WAITING_VIDEO_RATES
        puckTemperatureC.value = null
        puckBattery.value = null
        puckNetworkOnline.value = null
        val sampler = VideoRateSampler(SystemClock.elapsedRealtime())
        statisticsJob = lifecycleScope.launch {
            launch {
                while (isConnected.value && adbConn === connection && videoDecoder === decoder) {
                    val degrees = try {
                        withContext(Dispatchers.IO) {
                            parseLivePuckTemperature(connection.readCommand("shell:dumpsys -t 2 thermalservice", 3_000))
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        null
                    }
                    val statusPair = try {
                        withContext(Dispatchers.IO) {
                            val raw = connection.readCommand("shell:dumpsys battery; echo __AURA_NET__; ip -4 -o addr show", 3_000)
                            val battRaw = raw.substringBefore("__AURA_NET__")
                            val netRaw = raw.substringAfter("__AURA_NET__", "")
                            parsePuckBattery(battRaw) to parsePuckNetworkOnline(netRaw)
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        null to null
                    }
                    if (!isConnected.value || adbConn !== connection || videoDecoder !== decoder) break
                    puckTemperatureC.value = degrees
                    puckBattery.value = statusPair.first
                    puckNetworkOnline.value = statusPair.second
                    delay(5_000)
                }
            }
            while (isConnected.value && videoDecoder === decoder) {
                delay(1000)
                if (!isConnected.value || videoDecoder !== decoder) break
                sampler.sample(SystemClock.elapsedRealtime(), decoder.framesReceived, decoder.videoBytesReceived)
                    ?.let { videoRates.value = it.label }
            }
        }
        decodeJob = lifecycleScope.launch(Dispatchers.IO) {
            runMediaWorker(onFailure = { e ->
                android.util.Log.e("StreamActivity", "Video initialization/decode failed", e)
            }) {
                val output = surface ?: throw java.io.IOException("映像出力先がありません。")
                decoder.start(output)
            }
            withContext(Dispatchers.Main) {
                if (videoDecoder === decoder) onConnectionLost(connection)
            }
        }
        if (sess.audioStream != null && info.audioCodec !in 0..1) {
            val player = AudioPlayer(this, sess.audioStream, info.audioCodec)
            audioPlayer = player
            audioJob = lifecycleScope.launch(Dispatchers.IO) {
                runMediaWorker(onFailure = { e ->
                    android.util.Log.e("StreamActivity", "Audio initialization/decode failed", e)
                }) { player.start() }
                withContext(Dispatchers.Main) {
                    if (audioPlayer === player && isConnected.value) {
                        audioWarning.value = "音声転送が停止しました。映像と AURA の音声は継続します。"
                    }
                }
            }
        } else {
            audioWarning.value = "音声転送を開始できません。映像は継続します。"
        }
    }

    private fun updateVideoSize(connection: AdbConnection, width: Int, height: Int) {
        if (adbConn !== connection || width <= 0 || height <= 0) return
        controlSender?.let { it.deviceWidth = width; it.deviceHeight = height }
        remoteAspect.floatValue = width.toFloat() / height
        videoResolution.value = "$width × $height"
        externalPresentation?.updateAspect(remoteAspect.floatValue)
    }

    private fun restartVideoOnSurface(output: Surface) {
        val connection = adbConn ?: return
        try {
            videoDecoder?.restartCodec(output)
            controlSender?.sendResetVideo()
        } catch (e: Exception) {
            android.util.Log.e("StreamActivity", "Video surface restart failed", e)
            onConnectionLost(connection)
        }
    }

    private fun startControlHealthCheck(connection: AdbConnection) {
        healthJob?.cancel()
        healthJob = lifecycleScope.launch {
            while (isConnected.value && adbConn === connection) {
                delay(5000)
                if (!controlOnly.value && appCountdown.value == null) continue
                try {
                    commandRunner.run {
                        if (adbConn !== connection || !isConnected.value) return@run
                        val current = appCountdown.value
                        val snapshot = withContext(Dispatchers.IO) {
                            connection.readCommand(if (current == null) "shell:echo __AURA_ALIVE__"
                                else "shell:am stack list; echo __AURA_ALIVE__", 3000)
                        }
                        if (snapshot.lineSequence().lastOrNull() != "__AURA_ALIVE__") {
                            throw java.io.IOException("ADB health check failed")
                        }
                        if (adbConn === connection && appCountdown.value === current) {
                            appCountdown.value = appCountdownAfterTaskSnapshot(current, snapshot)
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (controlOnly.value || !connection.isAlive()) {
                        onConnectionLost(connection)
                        return@launch
                    }
                }
            }
        }
    }

    private fun toggleControlPanel() {
        if (controlOnly.value) return
        controlOnly.value = true
        isConnected.value = false
        errorText.value = null
        statusText.value = "操作用接続を準備中…"
        externalDisplayPrompt?.dismiss()
        externalDisplayPrompt = null
        externalPresentation?.dismiss()
        externalPresentation = null
        externalDisplayAttached.value = false
        surface = null
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        retryConnection()
    }

    private fun disconnectAll() {
        reconnectJob?.cancel()
        reconnectJob = null
        connectJob?.cancel()
        clearSessionResources()
        isConnected.value = false
        keepScreenAwake(false)
    }

    private fun clearSessionResources() {
        val connection = adbConn
        adbConn = null
        remoteHasRoot = null
        remoteHasRootState.value = null
        connection?.setDisconnectListener(null)
        latestCommand.incrementAndGet()
        healthJob?.cancel()
        healthJob = null
        statisticsJob?.cancel()
        statisticsJob = null
        videoRates.value = WAITING_VIDEO_RATES
        puckTemperatureC.value = null
        puckBattery.value = null
        puckNetworkOnline.value = null
        decodeJob?.cancel()
        audioJob?.cancel()
        controlSender?.close()
        videoDecoder?.stop()
        audioPlayer?.stop()
        session?.close()
        connection?.close()
        session = null
        videoDecoder = null
        audioPlayer = null
        controlSender = null
        audioWarning.value = null
    }

    private fun onConnectionLost(connection: AdbConnection) {
        if (shuttingDown || isFinishing || adbConn !== connection || !isConnected.value) return
        if (SystemClock.elapsedRealtime() - connectedAtMs >= 30_000) recoveryFailures = 0
        isConnected.value = false
        commandStatus.value = ""
        commandFeedback.value = null
        latestCommand.incrementAndGet()
        errorText.value = null
        statusText.value = "接続が切れました。再接続中…"
        reconnectJob?.cancel()
        reconnectJob = lifecycleScope.launch {
            connectJob?.join()
            if (!shuttingDown && !isFinishing) startConnection(automatic = true)
        }
    }

    private fun keepScreenAwake(keepAwake: Boolean) {
        if (keepAwake) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    private fun runAuraCommand(label: String, command: String) {
        if (!isConnected.value) {
            val id = latestCommand.incrementAndGet()
            commandStatus.value = "失敗"
            commandFeedback.value = CommandFeedback(id, label, CommandFeedbackState.FAILED)
            return
        }
        val connection = adbConn ?: run {
            val id = latestCommand.incrementAndGet()
            commandStatus.value = "失敗"
            commandFeedback.value = CommandFeedback(id, label, CommandFeedbackState.FAILED)
            return
        }
        val request = latestCommand.incrementAndGet()
        commandStatus.value = ""
        commandFeedback.value = CommandFeedback(request, label, CommandFeedbackState.RUNNING)
        lifecycleScope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                commandRunner.run {
                    if (adbConn !== connection || !isConnected.value) return@run
                    val output = withContext(Dispatchers.IO) {
                        connection.readCommand("shell:($command); result=\$?; echo __AURA_RESULT__\$result",
                            timeoutMs = if (AuraCommands.isLongRunningCommand(command)) 30_000L else 12_000L)
                    }
                    var succeeded = output.lineSequence().lastOrNull() == "__AURA_RESULT__0" &&
                        !Regex("(?im)(error|exception|permission denial|failed|not found)").containsMatchIn(output)
                    val app = experienceAppForCommand(command)
                    if (succeeded && app != null) {
                        succeeded = withContext(Dispatchers.IO) {
                            for (attempt in 0..2) {
                                if (hasAppTask(connection.readCommand("shell:am stack list", 3000), app)) {
                                    return@withContext true
                                }
                                if (attempt < 2) delay(150)
                            }
                            false
                        }
                    }
                    // If Gemini shell launch failed on a non-root user build while streaming,
                    // fall back to injecting KEYCODE_ASSIST over scrcpy's control channel.
                    if (!succeeded && command == AuraCommands.geminiLaunchCommand &&
                        remoteHasRoot == false && !controlOnly.value
                    ) {
                        val sender = controlSender
                        if (sender != null) {
                            sender.sendKeyTap(android.view.KeyEvent.KEYCODE_ASSIST)
                            succeeded = true
                            App.writeDiag("AuraCommand[$label] root=false fallback=scrcpy_assist ok=true")
                        }
                    }
                    android.util.Log.i("AuraCommand", "$label: $output")
                    App.writeDiag("AuraCommand[$label] root=$remoteHasRoot ok=$succeeded out=${output.replace('\n', ' ').take(240)}")
                    if (adbConn === connection && isConnected.value) {
                        appCountdown.value = nextAppCountdown(appCountdown.value, command, succeeded,
                            SystemClock.elapsedRealtime())
                    }
                    if (request == latestCommand.get() && adbConn === connection) {
                        commandStatus.value = if (succeeded) "OK" else "失敗"
                        commandFeedback.value = CommandFeedback(
                            request,
                            label,
                            if (succeeded) CommandFeedbackState.OK else CommandFeedbackState.FAILED,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("AuraCommand", "$label failed", e)
                if (request == latestCommand.get() && adbConn === connection) {
                    commandStatus.value = "失敗"
                    commandFeedback.value = CommandFeedback(request, label, CommandFeedbackState.FAILED)
                }
                if (!connection.isAlive()) onConnectionLost(connection)
            }
        }
    }

    /** Re-attempt the connection after a failure, reusing the original params. */
    private fun retryConnection() {
        reconnectJob?.cancel()
        val previous = connectJob
        previous?.cancel()
        adbConn?.setDisconnectListener(null)
        adbConn?.close()
        recoveryFailures = 0
        errorText.value = null
        statusText.value = "再接続中…"
        isConnected.value = false
        reconnectJob = lifecycleScope.launch {
            previous?.join()
            if (!shuttingDown && !isFinishing) {
                withContext(Dispatchers.IO) { clearSessionResources() }
                startConnection()
            }
        }
    }

    override fun onPause() {
        super.onPause()
        // Release the video codec before the surface is destroyed by the system
        videoDecoder?.releaseCodec()
        audioPlayer?.pauseAudio()
    }

    override fun onResume() {
        super.onResume()
        showExternalPresentation()
        surface?.let { s ->
            if (isConnected.value) {
                restartVideoOnSurface(s)
            }
        }
        audioPlayer?.resumeAudio()
    }

    override fun onDestroy() {
        externalDisplayPrompt?.dismiss()
        externalDisplayPrompt = null
        isActive = false
        shuttingDown = true
        connectJob?.cancel()
        if (::displayManager.isInitialized) {
            runCatching { displayManager.unregisterDisplayListener(displayListener) }
        }
        externalPresentation?.dismiss()
        externalPresentation = null
        disconnectAll()
        super.onDestroy()
    }
}

// ─── Composable UI ─────────────────────────────────────────────────────────────

internal enum class CommandFeedbackState { RUNNING, OK, FAILED }

internal data class CommandFeedback(
    val id: Long,
    val label: String,
    val state: CommandFeedbackState,
)

@Composable
internal fun BeamProControllerScreen(
    statusText: String,
    errorText: String?,
    isConnected: Boolean,
    screenOn: Boolean,
    controlOnly: Boolean,
    isUserMode: Boolean = false,
    editionBadge: String? = null,
    onPanelMode: () -> Unit,
    remoteAspect: Float,
    externalDisplayAttached: Boolean,
    externalDisplayStatus: String,
    streamQuality: StreamQuality,
    streamFrameRate: StreamFrameRate,
    commandStatus: String,
    audioWarning: String?,
    connectionStatus: String,
    videoRates: String,
    appCountdown: AppCountdown?,
    onClearAppCountdown: () -> Unit,
    onToggleScreen: () -> Unit,
    onSurfaceReady: (Surface) -> Unit,
    onSurfaceDestroyed: (Surface) -> Unit,
    onTouchEvent: (MotionEvent, Int, Int) -> Unit,
    onScrollEvent: (MotionEvent, Int, Int) -> Unit,
    onDisconnect: () -> Unit,
    onRetry: () -> Unit,
    onCommand: (String, String) -> Unit,
    puckTemperature: String? = null,
    puckBattery: PuckBattery? = null,
    puckNetworkOnline: Boolean? = null,
    commandFeedback: CommandFeedback? = null,
    onClearCommandFeedback: () -> Unit = {},
) {
    // A monotonic deadline survives menu dismissal, output-mode changes and rotation.
    var timerDeadline by rememberSaveable { mutableStateOf<Long?>(null) }
    var timerNow by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var selectedVolume by rememberSaveable { mutableStateOf<Int?>(null) }
    var selectedTransparency by rememberSaveable { mutableStateOf<Int?>(null) }

    LaunchedEffect(timerDeadline, appCountdown?.deadline) {
        timerNow = SystemClock.elapsedRealtime()
        val deadline = maxOf(timerDeadline ?: 0L, appCountdown?.deadline ?: 0L)
        while (timerNow < deadline) {
            delay(minOf(1_000L, deadline - timerNow))
            timerNow = SystemClock.elapsedRealtime()
        }
    }
    LaunchedEffect(commandFeedback?.id, commandFeedback?.state) {
        val feedback = commandFeedback ?: return@LaunchedEffect
        if (feedback.state != CommandFeedbackState.RUNNING) {
            delay(if (feedback.state == CommandFeedbackState.OK) 2_800L else 4_200L)
            onClearCommandFeedback()
        }
    }
    val timer = experienceTimerDisplay(timerDeadline, timerNow)
    val onTimerStart = {
        timerNow = SystemClock.elapsedRealtime()
        timerDeadline = startExperienceTimer(timerDeadline, timerNow)
    }
    val onTimerReset = { timerDeadline = null; onClearAppCountdown() }
    if (!externalDisplayAttached && !controlOnly) {
        LocalBeamProStreamScreen(
            statusText = statusText,
            errorText = errorText,
            isConnected = isConnected,
            screenOn = screenOn,
            remoteAspect = remoteAspect,
            streamQuality = streamQuality,
            streamFrameRate = streamFrameRate,
            commandStatus = commandStatus,
            commandFeedback = commandFeedback,
            audioWarning = audioWarning,
            connectionStatus = connectionStatus,
            videoRates = videoRates,
            puckTemperature = puckTemperature,
            puckBattery = puckBattery,
            puckNetworkOnline = puckNetworkOnline,
            isUserMode = isUserMode,
            editionBadge = editionBadge,
            selectedVolume = selectedVolume,
            onSelectVolume = { value ->
                selectedVolume = value
                onCommand("音量 $value", AuraCommands.mediaVolume(value))
            },
            selectedTransparency = selectedTransparency,
            onSelectTransparency = { level ->
                selectedTransparency = level
                onCommand("透光度", AuraCommands.transparency(level))
            },
            onToggleScreen = onToggleScreen,
            onSurfaceReady = onSurfaceReady,
            onSurfaceDestroyed = onSurfaceDestroyed,
            onTouchEvent = onTouchEvent,
            onScrollEvent = onScrollEvent,
            onDisconnect = onDisconnect,
            onPanelMode = onPanelMode,
            onRetry = onRetry,
            onCommand = onCommand,
            timer = timer,
            onTimerStart = onTimerStart,
            onTimerReset = onTimerReset,
            appCountdown = appCountdown,
            timerNow = timerNow,
        )
        return
    }

    val reducedMotion = rememberReducedMotion()
    var externalControlsVisible by remember { mutableStateOf(true) }
    val statusDotColor = when {
        isConnected -> AuraLiveGreen
        errorText != null -> MaterialTheme.colorScheme.error
        else -> AuraWarningAmber
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            StreamToolbar(
                connectionStatus,
                if (controlOnly) "" else videoRates,
                externalControlsVisible,
                timer,
                appCountdown,
                timerNow,
                puckTemperature = puckTemperature,
                puckBattery = puckBattery,
                puckNetworkOnline = puckNetworkOnline,
                editionBadge = editionBadge,
                onTimerStart = onTimerStart,
                onCloseAllApps = { AuraCommands.closeAllApps.let { onCommand(it.label, it.command) } },
                onToggleControls = { externalControlsVisible = !externalControlsVisible },
            )
            CommandFeedbackBanner(
                feedback = commandFeedback,
                fallbackStatus = commandStatus,
                darkDeck = false,
                modifier = Modifier.padding(top = 6.dp),
            )
            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LiveStatusDot(
                            color = statusDotColor,
                            pulsing = isConnected || errorText == null,
                            size = 7.dp,
                        )
                        Text(
                            if (controlOnly) "操作パネル" else externalDisplayStatus,
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(connectionStatus, style = MaterialTheme.typography.labelMedium)
                    if (!controlOnly) {
                        Text(videoRates, style = MaterialTheme.typography.bodySmall.merge(TabularMonoStyle))
                    }
                    Text(
                        if (controlOnly) "投影・音声転送は停止中。AURA の操作は続けられます。" else "画質 ${streamQuality.label}（${streamQuality.resolutionLabel}目安）/ ${streamFrameRate.fps}fps ・ ${audioWarning ?: "AURA + Beam Pro 音声"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        errorText ?: statusText,
                        color = if (errorText == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (errorText != null) {
                        Spacer(Modifier.height(10.dp))
                        val retryInteraction = remember { MutableInteractionSource() }
                        Button(
                            onClick = onRetry,
                            interactionSource = retryInteraction,
                            modifier = Modifier.auraPressScale(retryInteraction),
                        ) { Text("再接続") }
                    }
                }
            }

            AnimatedVisibility(
                visible = isConnected && externalControlsVisible,
                enter = fadeIn(tween(if (reducedMotion) AuraMotion.QUICK_MS else AuraMotion.STANDARD_MS)) +
                    expandVertically(tween(if (reducedMotion) AuraMotion.QUICK_MS else AuraMotion.EMPHASIZED_MS, easing = AuraMotion.Decelerate)),
                exit = fadeOut(tween(AuraMotion.EXIT_MS)) +
                    shrinkVertically(tween(AuraMotion.EXIT_MS, easing = AuraMotion.Accelerate)),
            ) {
                Column(Modifier.fillMaxWidth()) {
                    SectionTitle("アプリ")
                    AppPanelButtons(onCommand, darkDeck = false)
                    SectionTitle("操作")
                    val panelControls = AuraCommands.controls.filterNot {
                        it == AuraCommands.closeAllApps ||
                            (isUserMode && it.command == AuraCommands.arrangeCommand)
                    }
                    panelControls.filterNot { it.command == AuraCommands.worksetPublicCommand }.chunked(2).forEach { row ->
                        Row(Modifier.fillMaxWidth()) {
                            row.forEach { action ->
                                ControlButton(action.label, Modifier.weight(1f), darkDeck = false) {
                                    onCommand(action.label, action.command)
                                }
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                    panelControls.firstOrNull { it.command == AuraCommands.worksetPublicCommand }?.let { workset ->
                        ControlButton(workset.label, Modifier.fillMaxWidth(), darkDeck = false) {
                            onCommand(workset.label, workset.command)
                        }
                    }
                    SectionTitle("AURA 音量")
                    if (isUserMode) {
                        Row(Modifier.fillMaxWidth()) {
                            ControlButton("音量 −", Modifier.weight(1f), darkDeck = false) {
                                onCommand("音量 −", AuraCommands.volumeDownCommand)
                            }
                            ControlButton("音量 +", Modifier.weight(1f), darkDeck = false) {
                                onCommand("音量 +", AuraCommands.volumeUpCommand)
                            }
                        }
                    } else {
                        Row(Modifier.fillMaxWidth()) {
                            listOf(0, 4, 8, 12, 15).forEach { value ->
                                ControlButton(
                                    label = value.toString(),
                                    modifier = Modifier.weight(1f),
                                    selected = selectedVolume == value,
                                    darkDeck = false,
                                ) {
                                    selectedVolume = value
                                    onCommand("音量 $value", AuraCommands.mediaVolume(value))
                                }
                            }
                        }
                    }
                    SectionTitle("透光度")
                    if (isUserMode) {
                        ControlButton("透光を切替", Modifier.fillMaxWidth(), darkDeck = false) {
                            onCommand("透光を切替", AuraCommands.transparencyCycleCommand)
                        }
                    } else {
                        Row(Modifier.fillMaxWidth()) {
                            AuraCommands.transparencyLabels.forEachIndexed { value, label ->
                                ControlButton(
                                    label = label,
                                    modifier = Modifier.weight(1f),
                                    selected = selectedTransparency == value,
                                    darkDeck = false,
                                ) {
                                    selectedTransparency = value
                                    onCommand("透光度", AuraCommands.transparency(value))
                                }
                            }
                        }
                    }
                    AuraCommands.modes.chunked(2).forEach { row ->
                        Row(Modifier.fillMaxWidth()) {
                            row.forEach { action ->
                                ControlButton(action.label, Modifier.weight(1f), darkDeck = false) {
                                    onCommand(action.label, action.command)
                                }
                            }
                        }
                    }
                    SectionTitle("ショートカット")
                    QuickDestinationButtons(onCommand)
                    WebUrlLauncher(onCommand = onCommand, darkDeck = false)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth()) {
                        ControlButton(if (controlOnly) "操作パネル（投影停止中）" else "投影を停止・操作のみ", Modifier.weight(1f), darkDeck = false, onClick = onPanelMode)
                        ControlButton("投影・操作を終了", Modifier.weight(1f), darkDeck = false, onClick = onDisconnect)
                    }
                }
            }
            if (!isConnected && errorText == null) {
                Spacer(Modifier.height(22.dp))
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    OpticalConnectBeacon(color = MaterialTheme.colorScheme.primary, size = 56.dp)
                    Spacer(Modifier.height(10.dp))
                    TextButton(onClick = onDisconnect) { Text("接続をキャンセル") }
                }
            } else if (!isConnected) {
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth()) {
                    ControlButton("再接続", Modifier.weight(1f), darkDeck = false, onClick = onRetry)
                    ControlButton("投影・操作を終了", Modifier.weight(1f), darkDeck = false, onClick = onDisconnect)
                }
            }
            AnimatedVisibility(visible = externalControlsVisible) {
                Column {
                    Spacer(Modifier.height(12.dp))
                    ExperienceTimerResetButton(onTimerReset)
                }
            }
            }
        }
    }
}

/** Beam Pro-only fallback: video stays full-size on the handset when no second display exists. */
@Composable
internal fun LocalBeamProStreamScreen(
    statusText: String,
    errorText: String?,
    isConnected: Boolean,
    screenOn: Boolean,
    remoteAspect: Float,
    streamQuality: StreamQuality,
    streamFrameRate: StreamFrameRate,
    commandStatus: String,
    audioWarning: String?,
    connectionStatus: String,
    videoRates: String,
    onToggleScreen: () -> Unit,
    onSurfaceReady: (Surface) -> Unit,
    onSurfaceDestroyed: (Surface) -> Unit,
    onTouchEvent: (MotionEvent, Int, Int) -> Unit,
    onScrollEvent: (MotionEvent, Int, Int) -> Unit,
    onDisconnect: () -> Unit,
    onPanelMode: () -> Unit,
    onRetry: () -> Unit,
    onCommand: (String, String) -> Unit,
    timer: ExperienceTimerDisplay,
    onTimerStart: () -> Unit,
    onTimerReset: () -> Unit,
    appCountdown: AppCountdown?,
    timerNow: Long,
    puckTemperature: String? = null,
    puckBattery: PuckBattery? = null,
    puckNetworkOnline: Boolean? = null,
    isUserMode: Boolean = false,
    editionBadge: String? = null,
    commandFeedback: CommandFeedback? = null,
    selectedVolume: Int? = null,
    onSelectVolume: (Int) -> Unit = { value -> onCommand("音量 $value", AuraCommands.mediaVolume(value)) },
    selectedTransparency: Int? = null,
    onSelectTransparency: (Int) -> Unit = { level -> onCommand("透光度", AuraCommands.transparency(level)) },
) {
    val reducedMotion = rememberReducedMotion()
    var controlsVisible by remember { mutableStateOf(false) }

    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding()) {
        // Fill only the natural right-side black strip when collapsed so the 16:10 video stays
        // full-height with zero overlap; expand (shrinking video) when operating.
        val fullHeightVideoWidth = maxHeight * remoteAspect.coerceAtLeast(0.5f)
        val naturalRightBlack = (maxWidth - fullHeightVideoWidth).coerceAtLeast(0.dp)
        val collapsedRailWidth = naturalRightBlack.coerceIn(
            minimumValue = minOf(124.dp, maxWidth * 0.26f),
            maximumValue = minOf(216.dp, maxWidth * 0.36f),
        )
        val targetRailWidth = if (controlsVisible) minOf(maxWidth, minOf(304.dp, maxWidth * 0.42f).coerceAtLeast(228.dp))
            else collapsedRailWidth
        val railWidth by animateDpAsState(
            targetValue = targetRailWidth,
            animationSpec = if (reducedMotion) snap() else spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
            label = "stream-rail-width",
        )
        val levelColumns = if (targetRailWidth >= 296.dp) 5 else 3
        val fullVideoRates = videoRates + (audioWarning?.let { "\n$it" } ?: "")
        Row(Modifier.fillMaxSize()) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxHeight().testTag("stream-video-area")) {
                val (videoWidthPx, videoHeightPx) = fitVideoSize(
                    constraints.maxWidth.coerceAtLeast(1), constraints.maxHeight.coerceAtLeast(1), remoteAspect)
                val density = LocalDensity.current
                val videoWidth = with(density) { videoWidthPx.toDp() }
                val videoHeight = with(density) { videoHeightPx.toDp() }
                AndroidView(
                    modifier = Modifier.width(videoWidth).height(videoHeight)
                        .align(Alignment.CenterStart).testTag("stream-video"),
                    factory = { context ->
                        SurfaceView(context).apply {
                            holder.addCallback(object : SurfaceHolder.Callback {
                                private var currentSurface: Surface? = null
                                override fun surfaceCreated(holder: SurfaceHolder) {
                                    currentSurface = holder.surface
                                    onSurfaceReady(holder.surface)
                                }
                                override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit
                                override fun surfaceDestroyed(holder: SurfaceHolder) {
                                    currentSurface?.let(onSurfaceDestroyed)
                                    currentSurface = null
                                }
                            })
                            setOnTouchListener { view, event ->
                                when (event.action) {
                                    MotionEvent.ACTION_SCROLL -> onScrollEvent(event, view.width, view.height)
                                    else -> onTouchEvent(event, view.width, view.height)
                                }
                                true
                            }
                        }
                    },
                )

                androidx.compose.animation.AnimatedVisibility(
                    visible = !isConnected,
                    enter = fadeIn(tween(AuraMotion.QUICK_MS)),
                    exit = fadeOut(tween(if (reducedMotion) AuraMotion.QUICK_MS else AuraMotion.EMPHASIZED_MS)),
                ) {
                    Surface(Modifier.fillMaxSize(), color = AuraCanvasDark, contentColor = AuraInkDark) {
                        Column(
                            Modifier.fillMaxSize().padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            if (errorText == null) {
                                OpticalConnectBeacon(color = AuraCyanDark, size = 68.dp)
                                Spacer(Modifier.height(14.dp))
                                Text(statusText, style = MaterialTheme.typography.titleSmall, color = AuraInkDark)
                                Spacer(Modifier.height(14.dp))
                                val cancelInteraction = remember { MutableInteractionSource() }
                                OutlinedButton(
                                    onClick = onDisconnect,
                                    interactionSource = cancelInteraction,
                                    border = BorderStroke(1.dp, AuraDeckBorder),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AuraInkDark),
                                    modifier = Modifier.auraPressScale(cancelInteraction),
                                ) { Text("接続をキャンセル") }
                            } else {
                                Text("接続に失敗しました", color = AuraErrorDark, style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(8.dp))
                                Text(errorText, style = MaterialTheme.typography.bodySmall, color = AuraInkMutedDark)
                                Spacer(Modifier.height(18.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    val retryInteraction = remember { MutableInteractionSource() }
                                    val backInteraction = remember { MutableInteractionSource() }
                                    Button(
                                        onClick = onRetry,
                                        interactionSource = retryInteraction,
                                        modifier = Modifier.auraPressScale(retryInteraction),
                                    ) { Text("再接続") }
                                    OutlinedButton(
                                        onClick = onDisconnect,
                                        interactionSource = backInteraction,
                                        border = BorderStroke(1.dp, AuraDeckBorder),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = AuraInkDark),
                                        modifier = Modifier.auraPressScale(backInteraction),
                                    ) { Text("戻る") }
                                }
                            }
                        }
                    }
                }
            }
            if (isConnected) {
                Column(Modifier.width(railWidth).fillMaxHeight().testTag("stream-control-rail")) {
                    StreamToolbar(
                        connectionStatus,
                        fullVideoRates,
                        controlsVisible,
                        timer,
                        appCountdown,
                        timerNow,
                        puckTemperature = puckTemperature,
                        puckBattery = puckBattery,
                        puckNetworkOnline = puckNetworkOnline,
                        editionBadge = editionBadge,
                        showBadge = true,
                        onTimerStart = onTimerStart,
                        onCloseAllApps = { AuraCommands.closeAllApps.let { onCommand(it.label, it.command) } },
                        onToggleControls = { controlsVisible = !controlsVisible },
                    )
                    CommandFeedbackBanner(
                        feedback = commandFeedback,
                        fallbackStatus = commandStatus,
                        darkDeck = true,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                    AnimatedVisibility(
                        visible = controlsVisible,
                        enter = if (reducedMotion) fadeIn(tween(AuraMotion.QUICK_MS))
                        else fadeIn(tween(AuraMotion.STANDARD_MS, easing = AuraMotion.Decelerate)) +
                            slideInHorizontally(tween(AuraMotion.EMPHASIZED_MS, easing = AuraMotion.Decelerate)) { it / 6 },
                        exit = if (reducedMotion) fadeOut(tween(AuraMotion.QUICK_MS))
                        else fadeOut(tween(AuraMotion.EXIT_MS)) +
                            slideOutHorizontally(tween(AuraMotion.EXIT_MS, easing = AuraMotion.Accelerate)) { it / 6 },
                        modifier = Modifier.fillMaxWidth().weight(1f),
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 6.dp, end = 6.dp, bottom = 6.dp)
                                .testTag("stream-controls"),
                            shape = RoundedCornerShape(14.dp),
                            color = AuraDeckScrim,
                            contentColor = AuraInkDark,
                            border = BorderStroke(1.dp, AuraDeckBorder),
                        ) {
                            Column(Modifier.padding(horizontal = 6.dp, vertical = 5.dp)) {
                                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).testTag("stream-controls-scroll")) {
                                    SectionTitle("アプリ", darkDeck = true)
                                    AppPanelButtons(onCommand, darkDeck = true)
                                    SectionTitle("操作", darkDeck = true)
                                    val panelControls = AuraCommands.controls.filterNot {
                                        it == AuraCommands.closeAllApps ||
                                            (isUserMode && it.command == AuraCommands.arrangeCommand)
                                    }
                                    panelControls.filterNot { it.command == AuraCommands.worksetPublicCommand }.chunked(2).forEach { row ->
                                        Row(Modifier.fillMaxWidth()) {
                                            row.forEach { action ->
                                                ControlButton(action.label, Modifier.weight(1f), darkDeck = true) {
                                                    onCommand(action.label, action.command)
                                                }
                                            }
                                            if (row.size == 1) Spacer(Modifier.weight(1f))
                                        }
                                    }
                                    panelControls.firstOrNull { it.command == AuraCommands.worksetPublicCommand }?.let { workset ->
                                        ControlButton(workset.label, Modifier.fillMaxWidth(), darkDeck = true) {
                                            onCommand(workset.label, workset.command)
                                        }
                                    }
                                    SectionTitle("AURA 音量", darkDeck = true)
                                    if (isUserMode) {
                                        Row(Modifier.fillMaxWidth()) {
                                            ControlButton("音量 −", Modifier.weight(1f), darkDeck = true) {
                                                onCommand("音量 −", AuraCommands.volumeDownCommand)
                                            }
                                            ControlButton("音量 +", Modifier.weight(1f), darkDeck = true) {
                                                onCommand("音量 +", AuraCommands.volumeUpCommand)
                                            }
                                        }
                                    } else {
                                        listOf(0, 4, 8, 12, 15).chunked(levelColumns).forEach { row ->
                                            Row(Modifier.fillMaxWidth()) {
                                                row.forEach { value ->
                                                    ControlButton(
                                                        label = value.toString(),
                                                        modifier = Modifier.weight(1f),
                                                        selected = selectedVolume == value,
                                                        darkDeck = true,
                                                    ) { onSelectVolume(value) }
                                                }
                                            }
                                        }
                                    }
                                    SectionTitle("透光度", darkDeck = true)
                                    if (isUserMode) {
                                        ControlButton("透光を切替", Modifier.fillMaxWidth(), darkDeck = true) {
                                            onCommand("透光を切替", AuraCommands.transparencyCycleCommand)
                                        }
                                    } else {
                                        AuraCommands.transparencyLabels.withIndex().toList().chunked(levelColumns).forEach { row ->
                                            Row(Modifier.fillMaxWidth()) {
                                                row.forEach { (value, label) ->
                                                    ControlButton(
                                                        label = label,
                                                        modifier = Modifier.weight(1f),
                                                        selected = selectedTransparency == value,
                                                        darkDeck = true,
                                                    ) { onSelectTransparency(value) }
                                                }
                                            }
                                        }
                                    }
                                    AuraCommands.modes.chunked(2).forEach { row ->
                                        Row(Modifier.fillMaxWidth()) {
                                            row.forEach { action ->
                                                ControlButton(action.label, Modifier.weight(1f), darkDeck = true) {
                                                    onCommand(action.label, action.command)
                                                }
                                            }
                                        }
                                    }
                                    SectionTitle("ショートカット", darkDeck = true)
                                    QuickDestinationButtons(onCommand)
                                    WebUrlLauncher(onCommand = onCommand, darkDeck = true)
                                    Spacer(Modifier.height(4.dp))
                                    Row(Modifier.fillMaxWidth()) {
                                        ControlButton("投影を停止・操作のみ", Modifier.weight(1f), darkDeck = true, onClick = onPanelMode)
                                        ControlButton("投影・操作を終了", Modifier.weight(1f), darkDeck = true, onClick = onDisconnect)
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    ExperienceTimerResetButton(onTimerReset)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommandFeedbackBanner(
    feedback: CommandFeedback?,
    fallbackStatus: String,
    darkDeck: Boolean,
    modifier: Modifier = Modifier,
) {
    val visible = feedback != null || fallbackStatus.isNotBlank()
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(AuraMotion.QUICK_MS)) + expandVertically(tween(AuraMotion.STANDARD_MS)),
        exit = fadeOut(tween(AuraMotion.EXIT_MS)) + shrinkVertically(tween(AuraMotion.EXIT_MS)),
        modifier = modifier.fillMaxWidth(),
    ) {
        val state = feedback?.state ?: if (fallbackStatus == "OK") CommandFeedbackState.OK else CommandFeedbackState.FAILED
        val bgColor by animateColorAsState(
            targetValue = when (state) {
                CommandFeedbackState.RUNNING -> if (darkDeck) AuraCyanContainerDark else MaterialTheme.colorScheme.primaryContainer
                CommandFeedbackState.OK -> if (darkDeck) Color(0xFF0F3B26) else Color(0xFFD8F5E3)
                CommandFeedbackState.FAILED -> if (darkDeck) Color(0xFF47181C) else MaterialTheme.colorScheme.errorContainer
            },
            animationSpec = tween(AuraMotion.STANDARD_MS),
            label = "cmd-feedback-bg",
        )
        val fgColor by animateColorAsState(
            targetValue = when (state) {
                CommandFeedbackState.RUNNING -> if (darkDeck) AuraOnCyanContainerDark else MaterialTheme.colorScheme.onPrimaryContainer
                CommandFeedbackState.OK -> if (darkDeck) AuraLiveGreen else Color(0xFF0E532A)
                CommandFeedbackState.FAILED -> if (darkDeck) AuraErrorDark else MaterialTheme.colorScheme.onErrorContainer
            },
            animationSpec = tween(AuraMotion.STANDARD_MS),
            label = "cmd-feedback-fg",
        )
        Surface(
            color = bgColor,
            contentColor = fgColor,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
        ) {
            AnimatedContent(
                targetState = feedback to fallbackStatus,
                transitionSpec = { fadeIn(tween(AuraMotion.QUICK_MS)) togetherWith fadeOut(tween(AuraMotion.QUICK_MS)) },
                label = "cmd-feedback-content",
            ) { (item, raw) ->
                Row(
                    Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    when (state) {
                        CommandFeedbackState.RUNNING -> CircularProgressIndicator(
                            modifier = Modifier.size(11.dp),
                            strokeWidth = 1.6.dp,
                            color = fgColor,
                        )
                        CommandFeedbackState.OK -> Icon(AuraIcons.Check, contentDescription = null, modifier = Modifier.size(12.dp))
                        CommandFeedbackState.FAILED -> Icon(AuraIcons.Close, contentDescription = null, modifier = Modifier.size(12.dp))
                    }
                    val statusLabel = when (state) {
                        CommandFeedbackState.RUNNING -> uiText("実行中…")
                        CommandFeedbackState.OK -> "OK"
                        CommandFeedbackState.FAILED -> uiText("失敗")
                    }
                    val detail = item?.label?.let { " · ${uiText(it)}" }.orEmpty()
                    androidx.compose.material3.Text(
                        text = if (item != null) "$statusLabel$detail" else uiText(raw),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, lineHeight = 13.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
internal fun AppPanelButtons(
    onCommand: (String, String) -> Unit,
    darkDeck: Boolean = false,
) {
    Column(Modifier.fillMaxWidth().testTag("app-panel-actions")) {
        Row(Modifier.fillMaxWidth()) {
            AuraCommands.apps.take(2).forEach { action ->
                AppControlButton(action, Modifier.weight(1f), darkDeck, onCommand)
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth().padding(2.dp).testTag("maps-xr-group"),
            shape = RoundedCornerShape(10.dp),
            color = if (darkDeck) AuraDeckChipSurface else MaterialTheme.colorScheme.surfaceVariant,
            contentColor = if (darkDeck) AuraInkDark else MaterialTheme.colorScheme.onSurfaceVariant,
            border = if (darkDeck) BorderStroke(1.dp, AuraDeckBorder) else null,
        ) {
            Column {
                Text(
                    "Maps XR",
                    Modifier.padding(start = 8.dp, top = 3.dp, bottom = 1.dp),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, lineHeight = 12.sp),
                    color = if (darkDeck) AuraCyanDark else MaterialTheme.colorScheme.primary,
                )
                val topRow = AuraCommands.mapsXrGroupActions.take(2)
                val bottomRow = AuraCommands.mapsXrGroupActions.drop(2)
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    topRow.forEachIndexed { index, action ->
                        if (index > 0) VerticalDivider(
                            Modifier.fillMaxHeight(),
                            color = if (darkDeck) AuraDeckBorder else MaterialTheme.colorScheme.outlineVariant,
                        )
                        MapsXrGroupCell(action, Modifier.weight(1f), darkDeck, onCommand)
                    }
                }
                HorizontalDivider(
                    color = if (darkDeck) AuraDeckBorder else MaterialTheme.colorScheme.outlineVariant,
                )
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    bottomRow.forEachIndexed { index, action ->
                        if (index > 0) VerticalDivider(
                            Modifier.fillMaxHeight(),
                            color = if (darkDeck) AuraDeckBorder else MaterialTheme.colorScheme.outlineVariant,
                        )
                        MapsXrGroupCell(action, Modifier.weight(1f), darkDeck, onCommand)
                    }
                }
            }
        }
        val extraApps = AuraCommands.apps.drop(3)
        val geminiAction = extraApps.firstOrNull { it.label == "Gemini" }
        val otherApps = extraApps.filterNot { it.label == "Gemini" }
        if (geminiAction != null) {
            AppControlButton(geminiAction, Modifier.fillMaxWidth(), darkDeck, onCommand)
        }
        otherApps.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { action -> AppControlButton(action, Modifier.weight(1f), darkDeck, onCommand) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MapsXrGroupCell(
    action: AuraAction,
    modifier: Modifier,
    darkDeck: Boolean,
    onCommand: (String, String) -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    TextButton(
        onClick = { onCommand(action.label, action.command) },
        interactionSource = interactionSource,
        colors = ButtonDefaults.textButtonColors(
            contentColor = if (darkDeck) AuraInkDark else MaterialTheme.colorScheme.onSurface,
        ),
        modifier = modifier
            .heightIn(min = 32.dp)
            .auraPressScale(interactionSource),
        contentPadding = PaddingValues(horizontal = 3.dp, vertical = 1.dp),
    ) {
        Text(
            action.label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, lineHeight = 13.sp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun WebUrlLauncher(
    onCommand: (String, String) -> Unit,
    darkDeck: Boolean,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("aura_saved_sites", Context.MODE_PRIVATE) }
    var urlInput by rememberSaveable { mutableStateOf("") }
    var savedSites by remember {
        mutableStateOf(
            runCatching {
                val arr = org.json.JSONArray(prefs.getString("urls", "[]") ?: "[]")
                List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
            }.getOrDefault(emptyList()),
        )
    }
    fun persistSites(next: List<String>) {
        savedSites = next
        val arr = org.json.JSONArray()
        next.forEach { arr.put(it) }
        prefs.edit().putString("urls", arr.toString()).apply()
    }
    fun normalizedOrNull(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed else "https://$trimmed"
    }

    Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Text(
            "Webサイトを開く",
            style = MaterialTheme.typography.labelSmall,
            color = if (darkDeck) AuraInkMutedDark else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 2.dp, bottom = 4.dp),
        )
        OutlinedTextField(
            value = urlInput,
            onValueChange = { urlInput = it },
            singleLine = true,
            placeholder = { Text("URLを入力", style = MaterialTheme.typography.labelSmall) },
            textStyle = MaterialTheme.typography.labelMedium.copy(
                color = if (darkDeck) AuraInkDark else MaterialTheme.colorScheme.onSurface,
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = if (darkDeck) AuraCyanDark else MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = if (darkDeck) AuraDeckBorder else MaterialTheme.colorScheme.outlineVariant,
                focusedContainerColor = if (darkDeck) AuraDeckChipSurface else Color.Transparent,
                unfocusedContainerColor = if (darkDeck) AuraDeckChipSurface else Color.Transparent,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            ControlButton("開く", Modifier.weight(1f), darkDeck = darkDeck) {
                normalizedOrNull(urlInput)?.let { url ->
                    onCommand("Webサイト", AuraCommands.openUrl(url))
                }
            }
            ControlButton("保存", Modifier.weight(1f), darkDeck = darkDeck) {
                normalizedOrNull(urlInput)?.let { url ->
                    if (url !in savedSites) persistSites((listOf(url) + savedSites).take(12))
                }
            }
        }
        if (savedSites.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            savedSites.forEach { site ->
                val display = runCatching { java.net.URI(site).host ?: site }.getOrDefault(site)
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ControlButton(display, Modifier.weight(1f), darkDeck = darkDeck) {
                        onCommand(display, AuraCommands.openUrl(site))
                    }
                    IconButton(
                        onClick = { persistSites(savedSites.filterNot { it == site }) },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            AuraIcons.Close,
                            contentDescription = uiText("閉じる"),
                            tint = if (darkDeck) AuraInkMutedDark else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppControlButton(
    action: AuraAction,
    modifier: Modifier,
    darkDeck: Boolean,
    onCommand: (String, String) -> Unit,
) {
    if (action.label == "Gemini") {
        Row(modifier) {
            ControlButton("Gemini 起動", Modifier.weight(1f), darkDeck = darkDeck) { onCommand("Gemini", action.command) }
            ControlButton("Gemini 終了", Modifier.weight(1f), darkDeck = darkDeck) {
                onCommand("Gemini", AuraCommands.geminiClose)
            }
        }
    } else {
        ControlButton(action.label, modifier, darkDeck = darkDeck) { onCommand(action.label, action.command) }
    }
}

@Composable
private fun SectionTitle(label: String, darkDeck: Boolean = false) {
    Text(
        label,
        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp, start = 2.dp),
        style = MaterialTheme.typography.labelSmall,
        color = if (darkDeck) AuraCyanDark.copy(alpha = 0.9f) else MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun ControlButton(
    label: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    darkDeck: Boolean = false,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val containerColor by animateColorAsState(
        targetValue = when {
            selected && darkDeck -> AuraCyanContainerDark
            selected -> MaterialTheme.colorScheme.primaryContainer
            darkDeck -> AuraDeckChipSurface
            else -> Color.Transparent
        },
        animationSpec = tween(AuraMotion.QUICK_MS),
        label = "ctrl-btn-bg",
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            selected && darkDeck -> AuraOnCyanContainerDark
            selected -> MaterialTheme.colorScheme.onPrimaryContainer
            darkDeck -> AuraInkDark
            else -> MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(AuraMotion.QUICK_MS),
        label = "ctrl-btn-fg",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            selected && darkDeck -> AuraCyanDark
            selected -> MaterialTheme.colorScheme.primary
            darkDeck -> AuraDeckBorder
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = tween(AuraMotion.QUICK_MS),
        label = "ctrl-btn-border",
    )
    OutlinedButton(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
        modifier = modifier
            .padding(2.dp)
            .heightIn(min = 34.dp)
            .auraPressScale(interactionSource),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

/** Full-screen 16:10 video output hosted only on the external display. */
private class AuraOutputPresentation(
    context: Context,
    targetDisplay: Display,
    private val outputWidth: Int,
    private val outputHeight: Int,
    private val onSurfaceReady: (Surface) -> Unit,
    private val onSurfaceDestroyed: (Surface) -> Unit,
    private val onTouchEvent: (MotionEvent, Int, Int) -> Unit,
    private val onScrollEvent: (MotionEvent, Int, Int) -> Unit,
) : Presentation(context, targetDisplay) {
    private var videoView: AspectSurfaceView? = null

    fun updateAspect(aspect: Float) {
        videoView?.let { video ->
            video.targetAspect = aspect
            val (width, height) = fitVideoSize(outputWidth, outputHeight, aspect)
            video.holder.setFixedSize(width, height)
            video.requestLayout()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window?.setBackgroundDrawableResource(android.R.color.black)

        display.supportedModes
            .firstOrNull { it.physicalWidth == outputWidth && it.physicalHeight == outputHeight }
            ?.let { mode ->
                window?.attributes = window?.attributes?.apply {
                    preferredDisplayModeId = mode.modeId
                }
            }

        val root = FrameLayout(context).apply { setBackgroundColor(android.graphics.Color.BLACK) }
        val video = AspectSurfaceView(context, outputWidth.toFloat() / outputHeight).apply {
            holder.setFixedSize(outputWidth, outputHeight)
            holder.addCallback(object : SurfaceHolder.Callback {
                private var currentSurface: Surface? = null

                override fun surfaceCreated(holder: SurfaceHolder) {
                    currentSurface = holder.surface
                    onSurfaceReady(holder.surface)
                }

                override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = Unit

                override fun surfaceDestroyed(holder: SurfaceHolder) {
                    currentSurface?.let(onSurfaceDestroyed)
                    currentSurface = null
                }
            })
            setOnTouchListener { view, event ->
                when (event.action) {
                    MotionEvent.ACTION_SCROLL -> onScrollEvent(event, view.width, view.height)
                    else -> onTouchEvent(event, view.width, view.height)
                }
                true
            }
        }
        videoView = video
        root.addView(
            video,
            FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER),
        )
        setContentView(root)
    }
}

/** Fit the actual video inside the output canvas; never stretch or crop it. */
private class AspectSurfaceView(context: Context, var targetAspect: Float) : SurfaceView(context) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val maxWidth = MeasureSpec.getSize(widthMeasureSpec)
        val maxHeight = MeasureSpec.getSize(heightMeasureSpec)
        val (width, height) = fitVideoSize(maxWidth.coerceAtLeast(1), maxHeight.coerceAtLeast(1), targetAspect)
        setMeasuredDimension(width, height)
    }
}
