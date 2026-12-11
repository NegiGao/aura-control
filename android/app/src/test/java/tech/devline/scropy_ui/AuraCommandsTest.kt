package tech.devline.scropy_ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import java.net.URLEncoder
import org.junit.Test

class AuraCommandsTest {
    @Test fun worksetLaunchesExactlyFiveAppsInTheRequestedOrder() {
        val publicWorkset = AuraCommands.controls.last()
        assertEquals("Gmail・Docs・YouTube・フォト・Maps 2D", publicWorkset.label)
        val launches = publicWorkset.command.split("; ")
        assertEquals(5, launches.size)
        listOf(
            "com.google.android.gm/",
            "com.google.android.apps.docs.editors.docs/",
            "com.google.android.apps.youtube.xr/",
            "-p com.google.android.apps.photos",
            "com.google.android.apps.maps/",
        ).forEachIndexed { index, target ->
            assertTrue(launches[index].contains(target))
        }
        assertTrue(launches[3].contains("android.intent.category.LAUNCHER"))
    }

    @Test fun appPanelIncludesAllWebAppsWithoutDuplicateShortcuts() {
        assertEquals(
            listOf("通常起動", "初回ガイド", "東京タワー", "竹芝ポートシティ", "東京スカイツリー"),
            AuraCommands.mapsXrGroupActions.map { it.label },
        )
        assertEquals(
            listOf(
                "YouTube XR",
                "Google Maps 2D",
                "Google Maps XR",
                "Gemini",
                "Chrome",
            ),
            AuraCommands.apps.map { it.label },
        )
        // Skytree lives inside Maps XR group, so Shortcuts keeps only XREAL website.
        assertEquals(listOf("XREAL 日本公式"), AuraCommands.shortcutDestinations.map { it.label })
        assertEquals(AuraCommands.controls.first { it.label == "全APPを閉じる" }, AuraCommands.closeAllApps)
    }

    @Test fun shortcutOrderAndWebsiteMatchTheRequestedDestinations() {
        assertEquals(listOf("XREAL 日本公式", "東京タワー", "竹芝ポートシティ", "東京スカイツリー"),
            AuraCommands.quickDestinations.map { it.label })
        assertEquals(AuraCommands.openUrl("https://www.xreal.com/jp/aura"),
            AuraCommands.quickDestinations[0].command)
    }

    @Test fun destinationSearchIsExplicitlyBoundToMapsXrWithUserFallback() {
        listOf("東京タワー", "東京ポートシティ竹芝", "東京スカイツリー").forEachIndexed { index, query ->
            val command = AuraCommands.quickDestinations[index + 1].command
            assertTrue(command.contains("-n com.google.android.apps.immersiveviewxr/.ImmersiveViewXrActivity"))
            assertTrue(command.contains("-a android.intent.action.VIEW"))
            assertTrue(command.contains("geo:0,0?q=${URLEncoder.encode(query, "UTF-8")}"))
            assertTrue(command.contains("-p com.google.android.apps.immersiveviewxr"))
            assertFalse(command.contains("com.google.android.apps.maps/"))
        }
    }

    @Test fun placeSearchEncodesQuotesAndShellCharacters() {
        val command = AuraCommands.mapsXrSearch("a'b; & 東京")
        assertTrue(command.contains("'geo:0,0?q=a%27b%3B+%26+%E6%9D%B1%E4%BA%AC'"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun placeSearchRejectsEmptyQuery() { AuraCommands.mapsXrSearch(" ") }

    @Test fun dimmingUsesCalibratedBroadcastForDevAndMacro1ForUser() {
        listOf("1.0", "0.7", "0.5", "0.3", "0.1").forEachIndexed { level, alpha ->
            val command = AuraCommands.transparency(level)
            assertEquals(
                "su 0 am broadcast -a com.android.systemui.xr.SET_PASSTHROUGH_DIMMING_ALPHA -p com.android.systemui --ef com.android.systemui.xr.PASSTHROUGH_OPACITY $alpha",
                command,
            )
        }
        assertEquals("input keyevent KEYCODE_MACRO_1", AuraCommands.transparencyCycleCommand)
    }

    @Test(expected = IllegalArgumentException::class)
    fun dimmingRejectsNegativeLevels() { AuraCommands.transparency(-1) }

    @Test(expected = IllegalArgumentException::class)
    fun dimmingRejectsLevelsAboveFour() { AuraCommands.transparency(99) }

    @Test fun controllerCommandsUseVerifiedUserBuildFallbacks() {
        assertEquals("input keyevent KEYCODE_BACK", AuraCommands.backCommand)
        assertTrue(AuraCommands.launcherCommand.contains("su 0 am broadcast -a SYSTEM_INTENT_ACTION_LAUNCHER"))
        assertTrue(AuraCommands.launcherCommand.contains("input keyevent KEYCODE_ALL_APPS"))
        assertTrue(AuraCommands.recenterCommand.contains("su 0 am broadcast -a ix.moohan.sysui.KEYBOARD_SHORTCUT --es SHORTCUT RECENTER"))
        assertTrue(AuraCommands.recenterCommand.contains("input keycombination KEYCODE_META_LEFT KEYCODE_R"))
        assertTrue(AuraCommands.apps.first { it.label == "Gemini" }.command.contains("su 0 am start"))
        assertTrue(AuraCommands.apps.first { it.label == "Gemini" }.command.contains("KEYCODE_ASSIST"))
        assertEquals("su 0 cmd media_session volume --stream 3 --set 15", AuraCommands.mediaVolume(99))
        assertEquals("input keyevent KEYCODE_VOLUME_DOWN", AuraCommands.volumeDownCommand)
        assertEquals("input keyevent KEYCODE_VOLUME_UP", AuraCommands.volumeUpCommand)
        assertTrue(AuraCommands.mapsXrNormal.startsWith("if su 0 true"))
        assertTrue(AuraCommands.mapsXrNormal.contains("-p com.google.android.apps.immersiveviewxr"))
        assertTrue(AuraCommands.openUrl("example.com/a'b").contains("'\\''"))
    }

    @Test fun puckEditionModeResolvesAutoAndManualOverrides() {
        assertFalse(resolveEffectiveUserMode(PuckEditionMode.AUTO, true))
        assertTrue(resolveEffectiveUserMode(PuckEditionMode.AUTO, false))
        assertFalse(resolveEffectiveUserMode(PuckEditionMode.AUTO, null))
        assertTrue(resolveEffectiveUserMode(PuckEditionMode.USER, true))
        assertFalse(resolveEffectiveUserMode(PuckEditionMode.USER_DEBUG, false))
        assertEquals(false, parseRootProbeOutput("TYPE=user MODE=USER"))
        assertEquals(false, parseRootProbeOutput("TYPE=user MODE=ROOT"))
        assertEquals(true, parseRootProbeOutput("TYPE=userdebug MODE=ROOT"))
        assertEquals(false, parseRootProbeOutput("TYPE=userdebug MODE=USER"))
        assertEquals(null, parseRootProbeOutput(""))
    }
}
