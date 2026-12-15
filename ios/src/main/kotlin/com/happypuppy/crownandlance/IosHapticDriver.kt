package com.happypuppy.crownandlance

import org.robovm.apple.dispatch.DispatchQueue
import org.robovm.apple.foundation.NSThread
import org.robovm.apple.uikit.UIImpactFeedbackGenerator
import org.robovm.apple.uikit.UIImpactFeedbackStyle
import org.robovm.apple.uikit.UINotificationFeedbackGenerator
import org.robovm.apple.uikit.UINotificationFeedbackType

class IosHapticDriver : HapticDriver {
    private var lightImpact: UIImpactFeedbackGenerator? = null
    private var mediumImpact: UIImpactFeedbackGenerator? = null
    private var rigidImpact: UIImpactFeedbackGenerator? = null
    private var notificationGenerator: UINotificationFeedbackGenerator? = null

    override fun trigger(kind: HapticKind) {
        if (NSThread.isCurrentThreadMainThread()) {
            triggerOnMainThread(kind)
        } else {
            try {
                DispatchQueue.getMainQueue().async { triggerOnMainThread(kind) }
            } catch (_: Throwable) {
                // Ignore dispatch failures when main queue is unavailable.
            }
        }
    }

    private fun triggerOnMainThread(kind: HapticKind) {
        try {
            when (kind) {
                HapticKind.UI_TAP, HapticKind.JOUST_SPUR, HapticKind.GOLD_COIN -> {
                    val gen = lightImpact ?: createImpactGenerator(UIImpactFeedbackStyle.Light).also { lightImpact = it }
                    gen.prepare()
                    gen.impactOccurred()
                }
                HapticKind.MARCH_DRUM, HapticKind.SWORD_PARRY, HapticKind.SWORD_HIT -> {
                    val gen = mediumImpact ?: createImpactGenerator(UIImpactFeedbackStyle.Medium).also { mediumImpact = it }
                    gen.prepare()
                    gen.impactOccurred()
                }
                HapticKind.LANCE_IMPACT, HapticKind.SIEGE_IMPACT -> {
                    val gen = rigidImpact ?: createImpactGenerator(UIImpactFeedbackStyle.Rigid).also { rigidImpact = it }
                    gen.prepare()
                    gen.impactOccurred()
                }
                HapticKind.VICTORY -> {
                    val gen = notificationGenerator ?: UINotificationFeedbackGenerator().also { notificationGenerator = it }
                    gen.prepare()
                    gen.notificationOccurred(UINotificationFeedbackType.Success)
                }
            }
        } catch (_: Throwable) {
            // Ignore hardware/simulator haptic failures.
        }
    }

    @Suppress("DEPRECATION")
    private fun createImpactGenerator(style: UIImpactFeedbackStyle): UIImpactFeedbackGenerator =
        UIImpactFeedbackGenerator(style)
}
