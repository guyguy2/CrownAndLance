package com.happypuppy.crownandlance

enum class HapticKind {
    UI_TAP,
    MARCH_DRUM,
    GOLD_COIN,
    JOUST_SPUR,
    LANCE_IMPACT,
    SWORD_PARRY,
    SWORD_HIT,
    SIEGE_IMPACT,
    VICTORY,
}

interface HapticDriver {
    fun trigger(kind: HapticKind)
}

object NoOpHapticDriver : HapticDriver {
    override fun trigger(kind: HapticKind) = Unit
}

data class SafeInsets(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 0f,
    val bottom: Float = 0f,
)

interface PreferencesStore {
    fun getString(key: String, defaultValue: String = ""): String
    fun putString(key: String, value: String)
    fun flush()
}

class InMemoryPreferencesStore : PreferencesStore {
    private val map = HashMap<String, String>()
    override fun getString(key: String, defaultValue: String): String = map[key] ?: defaultValue
    override fun putString(key: String, value: String) {
        map[key] = value
    }
    override fun flush() = Unit
}

data class PlatformBridge(
    val hapticDriver: HapticDriver = NoOpHapticDriver,
    val safeInsetsPxProvider: () -> SafeInsets = { SafeInsets() },
    val systemReducedMotionProvider: () -> Boolean = { false },
    val appVersionName: String = "1.0.0",
    val appVersionCode: Int = 1,
    val onRateApp: () -> Unit = {},
    val onOpenPrivacyPolicy: () -> Unit = {},
    val rateAppSubtitle: String = "Rate Crown & Lance on Google Play",
    val onFirstFrameRendered: () -> Unit = {},
    val storeFactory: () -> PreferencesStore = { GdxPreferencesStore() },
)
