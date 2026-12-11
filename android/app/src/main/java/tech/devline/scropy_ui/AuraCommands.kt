package tech.devline.scropy_ui

import java.net.URLEncoder

data class AuraAction(val label: String, val command: String)

object AuraCommands {
    const val backCommand = "input keyevent KEYCODE_BACK"
    const val geminiClose = "am force-stop com.google.android.googlequicksearchbox"
    const val volumeDownCommand = "input keyevent KEYCODE_VOLUME_DOWN"
    const val volumeUpCommand = "input keyevent KEYCODE_VOLUME_UP"
    const val transparencyCycleCommand = "input keyevent KEYCODE_MACRO_1"
    const val rootProbeCommand =
        "bt=\$(getprop ro.build.type 2>/dev/null); " +
            "if [ \"\$bt\" = \"user\" ]; then echo \"TYPE=\$bt MODE=USER\"; " +
            "elif su 0 true >/dev/null 2>&1; then echo \"TYPE=\$bt MODE=ROOT\"; " +
            "else echo \"TYPE=\$bt MODE=USER\"; fi"

    private const val mapsXrPackage = "com.google.android.apps.immersiveviewxr"
    private const val mapsXrActivity = "$mapsXrPackage/.ImmersiveViewXrActivity"
    private const val geminiXrActivity =
        "com.google.android.googlequicksearchbox/com.google.android.apps.search.assistant.surfaces.voice.robin.xr.main.XrModeActivity"

    /**
     * Use [rootCmd] on rooted/dev builds where `su 0` succeeds, and [userCmd] on user builds
     * where `su` is unavailable, so commands never fail with exit code 127.
     */
    private fun preferRoot(rootCmd: String, userCmd: String): String =
        "if su 0 true >/dev/null 2>&1; then $rootCmd; else $userCmd; fi"

    /**
     * Run [primary] and accept it only when exit code is 0 and output has no Android `am`
     * Error/Exception/Permission Denial markers (since `am start`/`am broadcast` often exit 0
     * even on failure); otherwise run [fallback].
     */
    private fun shellTryOrFallback(primary: String, fallback: String): String =
        "out=\$($primary 2>&1); rc=\$?; " +
            "if [ \$rc -eq 0 ] && ! printf '%s' \"\$out\" | grep -qiE '(error|exception|permission denial|failed|not found)'; then " +
            "printf '%s\\n' \"\$out\"; else $fallback; fi"

    private fun launchApp(packageName: String, activity: String): String =
        shellTryOrFallback(
            "am start -n $packageName/$activity",
            "am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -p $packageName",
        )

    private val mapsXrPreparationRoot =
        "am force-stop $mapsXrPackage; " +
            "su 0 sh -c 'p=/data/user/0/$mapsXrPackage/shared_prefs/$mapsXrPackage.v2.playerprefs.xml; " +
            "if test -f \"\$p\"; then sed -i -E \"/name=\\\"(Locomotion|StreetView|Walkabout)OnboardingCompleted\\\"/s/value=\\\"[0-9]+\\\"/value=\\\"1\\\"/\" \"\$p\"; fi'"

    private val mapsXrGuidePreparationRoot =
        "am force-stop $mapsXrPackage; " +
            "su 0 sh -c 'p=/data/user/0/$mapsXrPackage/shared_prefs/$mapsXrPackage.v2.playerprefs.xml; " +
            "test -f \"\$p\" && cp -p \"\$p\" \"\$p.aura-guide-backup\" && sed -i -E \"/name=\\\"(Locomotion|StreetView|Walkabout)OnboardingCompleted\\\"/s/value=\\\"[0-9]+\\\"/value=\\\"0\\\"/\" \"\$p\"'"

    private val mapsXrUserLaunch = launchApp(mapsXrPackage, ".ImmersiveViewXrActivity")

    val mapsXrNormal = preferRoot(
        "$mapsXrPreparationRoot && am start -n $mapsXrActivity",
        mapsXrUserLaunch,
    )

    val mapsXrGuide = preferRoot(
        "$mapsXrGuidePreparationRoot && am start -n $mapsXrActivity",
        mapsXrUserLaunch,
    )

    private val geminiUserFallback = shellTryOrFallback(
        "am start -n $geminiXrActivity -f 0x10000000",
        shellTryOrFallback(
            "am start -a android.intent.action.VOICE_COMMAND",
            shellTryOrFallback(
                "am start -a android.intent.action.ASSIST",
                "input keyevent KEYCODE_ASSIST",
            ),
        ),
    )

    val geminiLaunchCommand = preferRoot(
        "su 0 am start -n $geminiXrActivity -f 0x10000000",
        geminiUserFallback,
    )

    // Verified on Android XR Puck user build: `KEYCODE_ALL_APPS` dispatches `ALL_APPS` to
    // `SysUiHomeActivity` as UID 1000 (`LauncherViewModel: Home Intent Triggered: TOGGLE`).
    val launcherCommand = preferRoot(
        "su 0 am broadcast -a SYSTEM_INTENT_ACTION_LAUNCHER",
        "input keyevent KEYCODE_ALL_APPS",
    )

    // Verified on Android XR Puck user build: `META_LEFT + R` triggers `WindowManager` (UID 1000)
    // to deliver `RECENTER` to `KeyboardShortcutDelegator` -> `TrackingController`.
    val recenterCommand = preferRoot(
        "su 0 am broadcast -a ix.moohan.sysui.KEYBOARD_SHORTCUT --es SHORTCUT RECENTER",
        "input keycombination KEYCODE_META_LEFT KEYCODE_R",
    )

    val apps = listOf(
        AuraAction(
            "YouTube XR",
            launchApp("com.google.android.apps.youtube.xr", "com.google.android.apps.youtube.vr.activities.YouTubeVrPanel2Activity"),
        ),
        AuraAction(
            "Google Maps 2D",
            launchApp("com.google.android.apps.maps", "com.google.android.maps.MapsActivity"),
        ),
        AuraAction("Google Maps XR", mapsXrNormal),
        AuraAction("Gemini", geminiLaunchCommand),
        AuraAction(
            "Chrome",
            launchApp("com.android.chrome", "com.google.android.apps.chrome.Main"),
        ),
    )

    val worksetPublicCommand =
        "am start -n com.google.android.gm/.ConversationListActivityGmail; " +
            "am start -n com.google.android.apps.docs.editors.docs/com.google.android.apps.docs.app.NewMainProxyActivity; " +
            "am start -n com.google.android.apps.youtube.xr/com.google.android.apps.youtube.vr.activities.YouTubeVrPanel2Activity; " +
            "am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -p com.google.android.apps.photos; " +
            "am start -n com.google.android.apps.maps/com.google.android.maps.MapsActivity"

    val arrangeCommand = preferRoot(
        "su 0 am broadcast -a ix.moohan.sysui.KEYBOARD_SHORTCUT --es SHORTCUT TIDY_UP_PANELS",
        "am broadcast -a ix.moohan.sysui.KEYBOARD_SHORTCUT --es SHORTCUT TIDY_UP_PANELS",
    )

    val controls = listOf(
        AuraAction("戻る", backCommand),
        AuraAction("ランチャー", launcherCommand),
        AuraAction("アプリを整列", arrangeCommand),
        AuraAction("中心をリセット", recenterCommand),
        AuraAction(
            "全APPを閉じる",
            "for p in \$(am stack list | sed -n 's#.*taskId=[0-9]*: \\([^/]*\\)/.*#\\1#p' | sort -u); do [ \"\$p\" = com.android.systemui ] || am stop-app --user current \"\$p\"; done",
        ),
        AuraAction("Gmail・Docs・YouTube・フォト・Maps 2D", worksetPublicCommand),
    )

    val modes = emptyList<AuraAction>()

    val quickDestinations = listOf(
        AuraAction("XREAL 日本公式", openUrl("https://www.xreal.com/jp/aura")),
        AuraAction("東京タワー", mapsXrSearch("東京タワー")),
        AuraAction("竹芝ポートシティ", mapsXrSearch("東京ポートシティ竹芝")),
        AuraAction("東京スカイツリー", mapsXrSearch("東京スカイツリー")),
    )

    val mapsXrGroupActions = listOf(
        AuraAction("通常起動", mapsXrNormal),
        AuraAction("初回ガイド", mapsXrGuide),
        quickDestinations[1],
        quickDestinations[2],
        quickDestinations[3],
    )

    val appPanelActions = apps.take(2) + listOf(AuraAction("初回ガイド", mapsXrGuide)) +
        quickDestinations.subList(1, 3) + apps.drop(3)

    // Tokyo Skytree is already inside the Maps XR group; keep only XREAL website here to avoid duplicates.
    val shortcutDestinations = listOf(quickDestinations.first())
    val closeAllApps get() = controls.first { it.label == "全APPを閉じる" }

    fun isLongRunningCommand(command: String): Boolean =
        command == worksetPublicCommand

    fun mapsXrSearch(place: String): String {
        require(place.isNotBlank()) { "検索する場所を指定してください。" }
        val query = URLEncoder.encode(place.trim(), "UTF-8")
        val explicit = "am start -n $mapsXrActivity -a android.intent.action.VIEW -d 'geo:0,0?q=$query'"
        val implicit = "am start -a android.intent.action.VIEW -d 'geo:0,0?q=$query' -p $mapsXrPackage"
        return preferRoot(
            "$mapsXrPreparationRoot && $explicit",
            shellTryOrFallback(explicit, implicit),
        )
    }

    fun mediaVolume(value: Int): String {
        val clamped = value.coerceIn(0, 15)
        return "su 0 cmd media_session volume --stream 3 --set $clamped"
    }

    // XrHeadsetHal and FramesHostService both reported levels 0,1,2,3,4.
    val transparencyLabels = listOf("0 全透", "1段", "2段", "3段", "4 全黒")
    private val standardPassthroughAlphas = listOf("1.0", "0.7", "0.5", "0.3", "0.1")

    fun transparency(level: Int): String {
        // Same SystemUI manager used by the physical button, with measured alpha
        // values. It updates compositor dimming and hardware together. This is
        // absolute selection, not key injection or a separate hardware override.
        require(level in standardPassthroughAlphas.indices) { "調光の段階が正しくありません。" }
        return "su 0 am broadcast -a com.android.systemui.xr.SET_PASSTHROUGH_DIMMING_ALPHA -p com.android.systemui --ef com.android.systemui.xr.PASSTHROUGH_OPACITY ${standardPassthroughAlphas[level]}"
    }

    fun openUrl(url: String): String {
        val trimmed = url.trim()
        require(trimmed.isNotEmpty()) { "URLを入力してください。" }
        val normalized = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed else "https://$trimmed"
        val safe = normalized.replace("'", "'\\''")
        return shellTryOrFallback(
            "am start -n com.android.chrome/com.google.android.apps.chrome.Main -a android.intent.action.VIEW -d '$safe'",
            "am start -a android.intent.action.VIEW -d '$safe'",
        )
    }
}
