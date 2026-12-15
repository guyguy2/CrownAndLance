package com.happypuppy.crownandlance

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.badlogic.gdx.backends.android.AndroidApplication
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration

class AndroidLauncher : AndroidApplication() {
    @Volatile
    private var cachedInsetsPx: SafeInsets = SafeInsets()

    @Volatile
    private var hasAppliedInsets: Boolean = false

    @Volatile
    private var firstFrameRendered: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        val splashStartMs = SystemClock.uptimeMillis()
        splashScreen.setKeepOnScreenCondition {
            !firstFrameRendered && (SystemClock.uptimeMillis() - splashStartMs) < SPLASH_MAX_HOLD_MS
        }
        super.onCreate(savedInstanceState)

        configureEdgeToEdge()

        val config = AndroidApplicationConfiguration().apply {
            useAccelerometer = false
            useCompass = false
            useImmersiveMode = false
        }

        val bridge = PlatformBridge(
            hapticDriver = AndroidHapticDriver(applicationContext),
            safeInsetsPxProvider = { readWindowSafeInsetsPx() },
            systemReducedMotionProvider = { readSystemReducedMotion() },
            appVersionName = BuildConfig.VERSION_NAME,
            appVersionCode = BuildConfig.VERSION_CODE,
            onRateApp = { openPlayStore() },
            onOpenPrivacyPolicy = { openExternalUrl(AppStoreLinks.PRIVACY_POLICY_URL) },
            rateAppSubtitle = "Rate on Google Play",
            onFirstFrameRendered = { firstFrameRendered = true },
        )

        initialize(CrownAndLanceGdxGame(bridge), config)

        val decorView = window.decorView
        decorView.setOnApplyWindowInsetsListener { view, windowInsets ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val insets = windowInsets.getInsets(
                    WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout(),
                )
                cachedInsetsPx = SafeInsets(
                    left = insets.left.toFloat(),
                    top = insets.top.toFloat(),
                    right = insets.right.toFloat(),
                    bottom = insets.bottom.toFloat(),
                )
            } else {
                @Suppress("DEPRECATION")
                val top = windowInsets.systemWindowInsetTop.toFloat()
                @Suppress("DEPRECATION")
                val bottom = windowInsets.systemWindowInsetBottom.toFloat()
                @Suppress("DEPRECATION")
                val left = windowInsets.systemWindowInsetLeft.toFloat()
                @Suppress("DEPRECATION")
                val right = windowInsets.systemWindowInsetRight.toFloat()
                cachedInsetsPx = SafeInsets(left = left, top = top, right = right, bottom = bottom)
            }
            hasAppliedInsets = true
            view.onApplyWindowInsets(windowInsets)
        }
        decorView.requestApplyInsets()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            configureEdgeToEdge()
        }
    }

    private fun configureEdgeToEdge() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                } else {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                @Suppress("DEPRECATION")
                window.setDecorFitsSystemWindows(false)
            }
            window.insetsController?.setSystemBarsAppearance(
                0,
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                    WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
            )
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                )
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            @Suppress("DEPRECATION")
            window.statusBarColor = Color.TRANSPARENT
            @Suppress("DEPRECATION")
            window.navigationBarColor = Color.TRANSPARENT
        }
    }

    private fun readWindowSafeInsetsPx(): SafeInsets {
        if (hasAppliedInsets) return cachedInsetsPx
        val rootInsets = window?.decorView?.rootWindowInsets ?: return SafeInsets()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val insets = rootInsets.getInsets(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout(),
            )
            SafeInsets(
                left = insets.left.toFloat(),
                top = insets.top.toFloat(),
                right = insets.right.toFloat(),
                bottom = insets.bottom.toFloat(),
            )
        } else {
            @Suppress("DEPRECATION")
            SafeInsets(
                left = rootInsets.systemWindowInsetLeft.toFloat(),
                top = rootInsets.systemWindowInsetTop.toFloat(),
                right = rootInsets.systemWindowInsetRight.toFloat(),
                bottom = rootInsets.systemWindowInsetBottom.toFloat(),
            )
        }
    }

    private fun readSystemReducedMotion(): Boolean {
        val animScale = try {
            Settings.Global.getFloat(
                contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1.0f,
            )
        } catch (_: Exception) {
            1.0f
        }
        return animScale == 0f
    }

    private fun openPlayStore() {
        runOnUiThread {
            val marketIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse(AppStoreLinks.playStoreMarketUri(packageName)),
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                startActivity(marketIntent)
            } catch (_: ActivityNotFoundException) {
                openExternalUrl(AppStoreLinks.playStoreWebUrl(packageName))
            }
        }
    }

    private fun openExternalUrl(url: String) {
        runOnUiThread {
            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                startActivity(webIntent)
            } catch (_: ActivityNotFoundException) {
                // No browser installed; ignore safely.
            }
        }
    }

    companion object {
        private const val SPLASH_MAX_HOLD_MS = 1_200L
    }
}
