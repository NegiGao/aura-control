package tech.devline.scropy_ui

import android.content.Context
import androidx.compose.runtime.mutableStateOf

enum class PuckEditionMode(val label: String) {
    AUTO("自動判別"),
    USER_DEBUG("User Debug"),
    USER("User");

    companion object {
        fun from(value: String?): PuckEditionMode =
            entries.firstOrNull { it.name == value } ?: AUTO
    }
}

internal object PuckEditionState {
    private const val PREFS = "aura_puck_edition"
    private const val KEY = "mode"
    val current = mutableStateOf(PuckEditionMode.AUTO)

    fun load(context: Context) {
        val saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        current.value = PuckEditionMode.from(saved)
    }

    fun select(context: Context, mode: PuckEditionMode) {
        current.value = mode
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, mode.name).apply()
    }
}

internal fun parseRootProbeOutput(output: String): Boolean? {
    val normalized = output.trim()
    if (normalized.isEmpty()) return null
    if (Regex("""\bTYPE=user\b""", RegexOption.IGNORE_CASE).containsMatchIn(normalized)) return false
    if (Regex("""\bMODE=USER\b""").containsMatchIn(normalized)) return false
    if (Regex("""\bMODE=ROOT\b""").containsMatchIn(normalized)) return true
    return null
}

internal fun resolveEffectiveUserMode(selected: PuckEditionMode, remoteHasRoot: Boolean?): Boolean =
    when (selected) {
        PuckEditionMode.USER -> true
        PuckEditionMode.USER_DEBUG -> false
        PuckEditionMode.AUTO -> remoteHasRoot == false
    }
