package com.happypuppy.crownandlance

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

class AndroidHapticDriver(
    context: Context,
) : HapticDriver {
    private val vibrator: Vibrator? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(VibratorManager::class.java)
            manager?.defaultVibrator?.takeIf { it.hasVibrator() }
        } else {
            @Suppress("DEPRECATION")
            (context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)?.takeIf { it.hasVibrator() }
        }
    } catch (_: Throwable) {
        null
    }

    override fun trigger(kind: HapticKind) {
        val vib = vibrator ?: return
        val (durationMs, amplitude) = when (kind) {
            HapticKind.UI_TAP -> 12L to 80
            HapticKind.MARCH_DRUM -> 22L to 120
            HapticKind.GOLD_COIN -> 16L to 110
            HapticKind.JOUST_SPUR -> 14L to 135
            HapticKind.LANCE_IMPACT -> 48L to 240
            HapticKind.SWORD_PARRY -> 24L to 180
            HapticKind.SWORD_HIT -> 28L to 190
            HapticKind.SIEGE_IMPACT -> 52L to 255
            HapticKind.VICTORY -> 42L to 210
        }
        try {
            vib.vibrate(VibrationEffect.createOneShot(durationMs, amplitude))
        } catch (_: Throwable) {
            // Ignore hardware/permission vibration failures.
        }
    }
}
