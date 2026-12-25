package com.happypuppy.crownandlance

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class R8AndEdgeToEdgeGuardTest {
    private fun resolveAppDir(): File {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        return if (File(cwd, "proguard-rules.pro").exists()) cwd else File(cwd, "app")
    }

    @Test
    fun manifestHasZeroInternetPermissionAndSensorLandscape() {
        val manifestXml = File(resolveAppDir(), "src/main/AndroidManifest.xml").readText()
        assertFalse(
            "AndroidManifest.xml must not request INTERNET permission",
            manifestXml.contains("android.permission.INTERNET"),
        )
        assertTrue(
            "AndroidLauncher must use sensorLandscape orientation",
            manifestXml.contains("sensorLandscape"),
        )
        assertTrue(
            "AndroidManifest.xml must declare android:appCategory=\"game\"",
            manifestXml.contains("android:appCategory=\"game\""),
        )
        assertTrue(
            "AndroidLauncher configChanges must include smallestScreenSize",
            manifestXml.contains("smallestScreenSize"),
        )
    }

    @Test
    fun iosInfoPlistEnforcesMinimumOs15AndArm64() {
        val plistXml = File(resolveAppDir(), "../ios/Info.plist.xml").readText()
        val minOsMatch = Regex("<key>MinimumOSVersion</key>\\s*<string>(\\d+)(?:\\.\\d+)*</string>").find(plistXml)
        val minOsMajor = minOsMatch?.groupValues?.get(1)?.toIntOrNull() ?: 0
        assertTrue("ios/Info.plist.xml MinimumOSVersion ($minOsMajor) must be >= 15.0", minOsMajor >= 15)
        assertTrue(
            "ios/Info.plist.xml must require arm64 in UIRequiredDeviceCapabilities",
            Regex("<key>UIRequiredDeviceCapabilities</key>\\s*<array>[^<]*<string>arm64</string>", RegexOption.DOT_MATCHES_ALL)
                .containsMatchIn(plistXml),
        )
    }

    @Test
    fun buildGradleEnforcesPlayTargetSdkFloor() {
        val gradleKts = File(resolveAppDir(), "build.gradle.kts").readText()
        assertTrue(
            "app/build.gradle.kts must enforce targetSdk >= 36",
            gradleKts.contains("minPlayTargetSdk = 36") || gradleKts.contains("targetSdk = 36"),
        )
    }

    @Test
    fun proguardRulesAvoidBlanketLibgdxKeepWildcards() {
        val proguardRules = File(resolveAppDir(), "proguard-rules.pro").readText()
        val activeLines = proguardRules.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .joinToString("\n")

        assertFalse(activeLines.contains("com.badlogic.gdx.backends.android.**"))
        assertFalse(activeLines.contains("com.badlogic.gdx.graphics.**"))
        assertFalse(activeLines.contains("com.badlogic.gdx.utils.**"))
        assertFalse(activeLines.contains("-dontwarn com.badlogic.gdx.**"))
        assertTrue(
            "proguard-rules.pro must preserve JNI native methods and descriptors",
            activeLines.contains("-keepclasseswithmembernames,includedescriptorclasses") &&
                activeLines.contains("native <methods>;"),
        )
    }

    @Test
    fun api28AndApi35StylesEnforceEdgeToEdgeAndCutoutModes() {
        val stylesV28 = File(resolveAppDir(), "src/main/res/values-v28/styles.xml").readText()
        assertTrue("values-v28/styles.xml must set shortEdges", stylesV28.contains("shortEdges"))

        val stylesV35File = File(resolveAppDir(), "src/main/res/values-v35/styles.xml")
        assertTrue("values-v35/styles.xml must exist", stylesV35File.exists())
        val stylesV35Xml = stylesV35File.readText()
        assertTrue(stylesV35Xml.contains("CrownAndLanceTheme"))
        assertTrue(stylesV35Xml.contains("android:windowBackground"))
        assertTrue(stylesV35Xml.contains("always"))
        assertFalse(stylesV35Xml.contains("android:statusBarColor"))
        assertFalse(stylesV35Xml.contains("android:navigationBarColor"))
    }

    @Test
    fun uiBitmapFontIsHighResWithTightCapHeight() {
        val fntFile = File(resolveAppDir(), "src/main/assets/fonts/arcade_ui.fnt")
        assertTrue("arcade_ui.fnt must exist", fntFile.exists())
        val content = fntFile.readText()
        assertTrue("arcade_ui.fnt should be rendered at >= 64px for crisp high-DPI text", content.contains("size=64"))
        val capXLine = content.lines().firstOrNull { it.startsWith("char id=88 ") }
        assertTrue("arcade_ui.fnt must define glyph 'X'", capXLine != null)
        val heightMatch = Regex("height=(\\d+)").find(capXLine!!)
        val capHeight = heightMatch?.groupValues?.get(1)?.toIntOrNull() ?: 0
        assertTrue("Tight-cropped 'X' glyph height ($capHeight) should be in 40..56px", capHeight in 40..56)
    }
}
