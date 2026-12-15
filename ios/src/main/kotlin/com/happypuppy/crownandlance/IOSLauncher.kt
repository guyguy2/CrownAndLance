package com.happypuppy.crownandlance

import com.badlogic.gdx.backends.iosrobovm.IOSApplication
import com.badlogic.gdx.backends.iosrobovm.IOSApplicationConfiguration
import com.badlogic.gdx.graphics.glutils.HdpiMode
import org.robovm.apple.dispatch.DispatchQueue
import org.robovm.apple.foundation.NSAutoreleasePool
import org.robovm.apple.foundation.NSBundle
import org.robovm.apple.foundation.NSThread
import org.robovm.apple.foundation.NSURL
import org.robovm.apple.uikit.UIAccessibilityGlobals
import org.robovm.apple.uikit.UIApplication
import org.robovm.apple.uikit.UIApplicationOpenURLOptions
import org.robovm.objc.ObjCClass
import org.robovm.objc.block.VoidBooleanBlock

class IOSLauncher : IOSApplication.Delegate() {
    internal var iosApplication: IOSApplication? = null
        private set

    override fun createApplication(): IOSApplication {
        val config = IOSApplicationConfiguration().apply {
            useAccelerometer = false
            useCompass = false
            useHaptics = false
            allowIpod = true
            statusBarVisible = false
            orientationPortrait = false
            orientationLandscape = true
            hdpiMode = HdpiMode.Logical
        }
        val (versionName, versionCode) = readBundleVersion()
        val bridge = PlatformBridge(
            hapticDriver = IosHapticDriver(),
            safeInsetsPxProvider = { readSafeAreaInsets() },
            systemReducedMotionProvider = { readSystemReducedMotion() },
            appVersionName = versionName,
            appVersionCode = versionCode,
            onRateApp = { openRateApp() },
            onOpenPrivacyPolicy = { openExternalUrl(AppStoreLinks.PRIVACY_POLICY_URL) },
            rateAppSubtitle = APP_STORE_RATE_SUBTITLE,
        )
        return IOSApplication(CrownAndLanceGdxGame(bridge), config).also { iosApplication = it }
    }

    private fun openRateApp() {
        runOnMainThread {
            try {
                val reviewUrl = AppStoreLinks.appleWriteReviewUrl(APPLE_APP_ID)
                if (reviewUrl != null) {
                    UIApplication.getSharedApplication().openURL(
                        NSURL(reviewUrl),
                        UIApplicationOpenURLOptions(),
                        VoidBooleanBlock { },
                    )
                } else {
                    @Suppress("DEPRECATION")
                    org.robovm.apple.storekit.SKStoreReviewController.requestReview()
                }
            } catch (_: Throwable) {
                // Best-effort rating link.
            }
        }
    }

    private fun openExternalUrl(url: String) {
        runOnMainThread {
            try {
                UIApplication.getSharedApplication().openURL(
                    NSURL(url),
                    UIApplicationOpenURLOptions(),
                    VoidBooleanBlock { },
                )
            } catch (_: Throwable) {
                // Ignore.
            }
        }
    }

    private fun runOnMainThread(block: () -> Unit) {
        if (NSThread.isCurrentThreadMainThread()) block()
        else DispatchQueue.getMainQueue().async { block() }
    }

    private fun readBundleVersion(): Pair<String, Int> {
        return try {
            val bundle = NSBundle.getMainBundle()
            val vName = bundle.getInfoDictionaryObject("CFBundleShortVersionString")
                ?.toString()?.takeIf { it.isNotBlank() } ?: DEFAULT_VERSION_NAME
            val vCode = bundle.getInfoDictionaryObject("CFBundleVersion")
                ?.toString()?.toIntOrNull() ?: DEFAULT_VERSION_CODE
            vName to vCode
        } catch (_: Throwable) {
            DEFAULT_VERSION_NAME to DEFAULT_VERSION_CODE
        }
    }

    private fun readSafeAreaInsets(): SafeInsets {
        return try {
            val insets = iosApplication?.uiWindow?.safeAreaInsets ?: return SafeInsets()
            SafeInsets(
                left = insets.left.toFloat(),
                top = insets.top.toFloat(),
                right = insets.right.toFloat(),
                bottom = insets.bottom.toFloat(),
            )
        } catch (_: Throwable) {
            SafeInsets()
        }
    }

    private fun readSystemReducedMotion(): Boolean {
        return try {
            UIAccessibilityGlobals.isReduceMotionEnabled()
        } catch (_: Throwable) {
            false
        }
    }

    companion object {
        private const val DEFAULT_VERSION_NAME = "1.0.0"
        private const val DEFAULT_VERSION_CODE = 1
        private const val APP_STORE_RATE_SUBTITLE = "Rate on App Store"
        private const val APPLE_APP_ID = ""

        @JvmStatic
        fun main(argv: Array<String>) {
            val pool = NSAutoreleasePool()
            ObjCClass.getByType(IOSSceneDelegate::class.java)
            UIApplication.main<UIApplication, IOSLauncher>(argv, null, IOSLauncher::class.java)
            pool.close()
        }
    }
}
