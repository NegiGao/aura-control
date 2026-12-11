package tech.devline.scropy_ui

import java.util.Locale
import kotlin.math.roundToInt

internal const val WAITING_VIDEO_RATES = "受信 — fps / 映像 — Mbps"

// Android's regex engine requires both literal braces escaped. Keep optional parsing off badge startup.
private val puckSkinReading by lazy {
    Regex("""Temperature\{mValue=([^,]+),\s*mType=3,\s*mName=VIRTUAL-SKIN,\s*mStatus=\d+\}""")
}

/** The live Puck thermal model is distinct from cached readings and glasses/battery sensors. */
internal fun parseLivePuckTemperature(output: String): Int? =
    output.lineSequence()
        .dropWhile { it.trim() != "Current temperatures from HAL:" }
        .drop(1)
        .map(String::trim)
        .takeWhile { it.isBlank() || it.startsWith("Temperature{") }
        .firstNotNullOfOrNull { puckSkinReading.matchEntire(it)?.groupValues?.get(1)?.toDoubleOrNull() }
        ?.takeIf { it in -40.0..150.0 }
        ?.roundToInt()

internal fun puckTemperatureLabel(degreesC: Int?): String =
    "Puck ${degreesC?.let { "$it°C" } ?: "—"}"

/** Keep separate translation units before joining the compact, scrollable status line. */
internal fun streamStatisticsParts(connectionStatus: String, videoRates: String): List<String> =
    listOf(connectionStatus) + videoRates.lineSequence().filter { it.isNotBlank() }.map {
        it.trim().removePrefix("受信 ").replace(" / 映像 ", " ").replace(" × ", "×")
    }.toList()

internal data class VideoRates(val framesPerSecond: Double, val megabitsPerSecond: Double) {
    val label: String
        get() = String.format(Locale.ROOT, "受信 %.1ffps / 映像 %.2fMbps", framesPerSecond, megabitsPerSecond)
}

/** Receiver throughput, not the encoder's configured limits or the display refresh rate. */
internal class VideoRateSampler(startedAtMs: Long) {
    private var lastTimeMs = startedAtMs
    private var lastFrames = 0L
    private var lastBytes = 0L

    fun sample(nowMs: Long, frames: Long, bytes: Long): VideoRates? {
        val elapsed = nowMs - lastTimeMs
        if (elapsed <= 0) return null
        val rates = VideoRates(
            (frames - lastFrames).coerceAtLeast(0).toDouble() * 1000 / elapsed,
            (bytes - lastBytes).coerceAtLeast(0).toDouble() * 8 / (elapsed * 1000.0),
        )
        lastTimeMs = nowMs
        lastFrames = frames
        lastBytes = bytes
        return rates
    }
}

internal fun streamConnectionStatus(usb: Boolean, connected: Boolean, failed: Boolean): String {
    val transport = if (usb) "USB" else "Wi-Fi"
    return "$transport ${if (connected) "接続中" else if (failed) "接続失敗" else "接続待機中…"}"
}

internal data class PuckBattery(val percent: Int, val charging: Boolean)

private val IFACE_LINE_REGEX = Regex("""^\d+:\s+\S+""")

/** Parse Android `dumpsys battery` output into percentage and charging state. */
internal fun parsePuckBattery(output: String): PuckBattery? {
    var level: Int? = null
    var scale = 100
    var charging = false
    for (raw in output.lineSequence()) {
        val line = raw.trim()
        when {
            line.startsWith("level:") -> level = line.substringAfter(':').trim().toIntOrNull()
            line.startsWith("scale:") -> line.substringAfter(':').trim().toIntOrNull()?.takeIf { it > 0 }?.let { scale = it }
            line.startsWith("status:") -> {
                val status = line.substringAfter(':').trim().toIntOrNull()
                if (status == 2) charging = true
            }
            line.equals("AC powered: true", ignoreCase = true) ||
                line.equals("USB powered: true", ignoreCase = true) ||
                line.equals("Wireless powered: true", ignoreCase = true) -> charging = true
        }
    }
    val rawLevel = level ?: return null
    val pct = ((rawLevel * 100.0) / scale).roundToInt().coerceIn(0, 100)
    return PuckBattery(pct, charging)
}

/** Determine whether Puck has an active Wi-Fi IPv4 address from `ip -4 -o addr show`. */
internal fun parsePuckNetworkOnline(output: String): Boolean? {
    if (output.isBlank()) return null
    val hasInterfaceLines = output.lineSequence().any { IFACE_LINE_REGEX.containsMatchIn(it.trim()) }
    if (!hasInterfaceLines) return null
    return tech.devline.scropy_ui.adb.wifiIpv4(output) != null
}

internal data class ParsedStreamTelemetry(
    val statusLine: String,
    val resolution: String?,
    val fpsLabel: String?,
    val bitrateLabel: String?,
    val warning: String?,
    val puckDegreesC: Int?,
)

private val FPS_METRIC_REGEX = Regex("""(\d+(?:\.\d+)?|—)\s*fps""")
private val MBPS_METRIC_REGEX = Regex("""(\d+(?:\.\d+)?|—)\s*Mbps""")
private val TEMP_DEG_REGEX = Regex("""(-?\d+)\s*°C""")

/** Split stream telemetry into distinct non-overlapping lines so metrics and temperature never clip. */
internal fun parseStreamTelemetry(
    connectionStatus: String,
    videoRates: String,
    puckTemperature: String?,
): ParsedStreamTelemetry {
    val parts = streamStatisticsParts(connectionStatus, videoRates)
    val status = parts.firstOrNull().orEmpty()
    val rest = parts.drop(1)
    var resolution: String? = null
    var fps: String? = null
    var mbps: String? = null
    val warnings = mutableListOf<String>()

    for (part in rest) {
        val fpsMatch = FPS_METRIC_REGEX.find(part)
        val mbpsMatch = MBPS_METRIC_REGEX.find(part)
        when {
            resolution == null && '×' in part && fpsMatch == null && mbpsMatch == null -> {
                resolution = part
            }
            fpsMatch != null || mbpsMatch != null -> {
                if (fpsMatch != null) fps = "${fpsMatch.groupValues[1]} fps"
                if (mbpsMatch != null) mbps = "${mbpsMatch.groupValues[1]} Mbps"
            }
            part.isNotBlank() -> warnings += part
        }
    }
    val degrees = puckTemperature?.let { TEMP_DEG_REGEX.find(it)?.groupValues?.get(1)?.toIntOrNull() }
    return ParsedStreamTelemetry(
        statusLine = status,
        resolution = resolution,
        fpsLabel = fps,
        bitrateLabel = mbps,
        warning = warnings.takeIf { it.isNotEmpty() }?.joinToString(" · "),
        puckDegreesC = degrees,
    )
}
