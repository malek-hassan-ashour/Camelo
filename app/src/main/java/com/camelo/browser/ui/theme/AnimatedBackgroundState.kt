package com.camelo.browser.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Immutable
data class BackgroundFreezeInputs(
    val animatedBackgroundEnabled: Boolean,
    val pauseMotionOnPowerSave: Boolean,
    val isHomeVisible: Boolean,
    val isAppResumed: Boolean,
    val isBatterySaverOn: Boolean,
    val batteryPercent: Int, // 0..100, or -1 if unknown
    val isThermalThrottling: Boolean,
    val isReduceMotionOn: Boolean,
    val isLowRamDevice: Boolean,
)

enum class BackgroundFreezeReason {
    NONE,
    USER_DISABLED,
    HOME_NOT_VISIBLE,
    APP_NOT_RESUMED,
    REDUCE_MOTION,
    LOW_RAM,
    BATTERY_SAVER,
    LOW_BATTERY,
    THERMAL_THROTTLING,
}

/**
 * Pure freeze-rule engine deciding whether the Home background should animate or freeze
 * to a static frame matching the exact same gradient palette.
 */
object BackgroundMotionPolicy {
    const val LOW_BATTERY_THRESHOLD_PERCENT = 20
    const val TARGET_FPS = 30
    const val MIN_FRAME_INTERVAL_NANOS = 1_000_000_000L / TARGET_FPS // ~33.3 ms
    const val TARGET_FRAME_DELAY_MS = 34L // True ~29.4 fps cap without spinning 60/120Hz Choreographer

    fun evaluateFreezeReason(inputs: BackgroundFreezeInputs): BackgroundFreezeReason = when {
        !inputs.animatedBackgroundEnabled -> BackgroundFreezeReason.USER_DISABLED
        !inputs.isHomeVisible -> BackgroundFreezeReason.HOME_NOT_VISIBLE
        !inputs.isAppResumed -> BackgroundFreezeReason.APP_NOT_RESUMED
        inputs.isReduceMotionOn -> BackgroundFreezeReason.REDUCE_MOTION
        inputs.isLowRamDevice -> BackgroundFreezeReason.LOW_RAM
        inputs.pauseMotionOnPowerSave && inputs.isBatterySaverOn -> BackgroundFreezeReason.BATTERY_SAVER
        inputs.pauseMotionOnPowerSave && inputs.batteryPercent in 0 until LOW_BATTERY_THRESHOLD_PERCENT ->
            BackgroundFreezeReason.LOW_BATTERY
        inputs.pauseMotionOnPowerSave && inputs.isThermalThrottling -> BackgroundFreezeReason.THERMAL_THROTTLING
        else -> BackgroundFreezeReason.NONE
    }

    fun shouldAnimate(inputs: BackgroundFreezeInputs): Boolean =
        evaluateFreezeReason(inputs) == BackgroundFreezeReason.NONE

    fun shouldAdvanceFrame(lastFrameNanos: Long, currentFrameNanos: Long): Boolean {
        if (lastFrameNanos <= 0L) return true
        return (currentFrameNanos - lastFrameNanos) >= MIN_FRAME_INTERVAL_NANOS
    }
}

@Immutable
data class AnimatedBlobSpec(
    val id: String,
    val color: Color,
    val anchorXFraction: Float,
    val anchorYFraction: Float,
    val ampXFraction: Float,
    val ampYFraction: Float,
    val baseRadiusFraction: Float,
    val pulseFraction: Float,      // 0.08..0.10 (8% to 10%)
    val minOpacity: Float,         // 0.60..0.90
    val maxOpacity: Float,
    val opacityScale: Float,       // Keeps cyan & lavender accents visually subtle
    val periodSeconds: Float,      // 14..22 seconds per cycle
    val freqX: Float,
    val freqY: Float,
    val phaseRad: Float,
    val usePlusBlend: Boolean,
)

@Immutable
data class AnimatedBlobFrame(
    val centerX: Float,
    val centerY: Float,
    val radius: Float,
    val alpha: Float,
    val color: Color,
    val usePlusBlend: Boolean,
)

object HomeAnimatedPalette {
    // Light theme base & 5 soft radial blobs
    val LightBaseColor = Color(0xFFB8D2FF)
    val LightStaticTop = Color(0xFFC9DDFF)
    val LightStaticMid = Color(0xFFA9C8FF)
    val LightStaticLeftHighlight = Color(0xFFE4EEFF)
    val LightReadabilityScrim = Color(0x1AEAF2FF)

    val LightBlobs: List<AnimatedBlobSpec> = listOf(
        // 1. Light sky blue near top, drifting left-right (15.5s cycle)
        AnimatedBlobSpec(
            id = "sky_top",
            color = Color(0xFFCFE0FF),
            anchorXFraction = 0.50f,
            anchorYFraction = 0.14f,
            ampXFraction = 0.24f,
            ampYFraction = 0.04f,
            baseRadiusFraction = 0.72f,
            pulseFraction = 0.09f,
            minOpacity = 0.68f,
            maxOpacity = 0.88f,
            opacityScale = 1.0f,
            periodSeconds = 15.5f,
            freqX = 1.0f,
            freqY = 0.5f,
            phaseRad = 0.0f,
            usePlusBlend = false,
        ),
        // 2. Periwinkle in middle, drifting up-down (18.0s cycle)
        AnimatedBlobSpec(
            id = "periwinkle_mid",
            color = Color(0xFF9FC1FF),
            anchorXFraction = 0.56f,
            anchorYFraction = 0.50f,
            ampXFraction = 0.06f,
            ampYFraction = 0.16f,
            baseRadiusFraction = 0.76f,
            pulseFraction = 0.10f,
            minOpacity = 0.62f,
            maxOpacity = 0.84f,
            opacityScale = 0.90f,
            periodSeconds = 18.0f,
            freqX = 0.5f,
            freqY = 1.0f,
            phaseRad = (PI / 3.0).toFloat(),
            usePlusBlend = false,
        ),
        // 3. Near-white blue at left edge near shortcuts, slow pulse (14.5s cycle)
        AnimatedBlobSpec(
            id = "frost_left",
            color = Color(0xFFE4EEFF),
            anchorXFraction = 0.08f,
            anchorYFraction = 0.36f,
            ampXFraction = 0.07f,
            ampYFraction = 0.08f,
            baseRadiusFraction = 0.58f,
            pulseFraction = 0.10f,
            minOpacity = 0.64f,
            maxOpacity = 0.90f,
            opacityScale = 0.95f,
            periodSeconds = 14.5f,
            freqX = 1.0f,
            freqY = 1.0f,
            phaseRad = (PI / 1.7).toFloat(),
            usePlusBlend = false,
        ),
        // 4. Soft cyan accent, low opacity, wandering diagonally (20.5s cycle)
        AnimatedBlobSpec(
            id = "cyan_diag",
            color = Color(0xFFA5D8FF),
            anchorXFraction = 0.78f,
            anchorYFraction = 0.74f,
            ampXFraction = 0.22f,
            ampYFraction = 0.18f,
            baseRadiusFraction = 0.60f,
            pulseFraction = 0.08f,
            minOpacity = 0.60f,
            maxOpacity = 0.76f,
            opacityScale = 0.42f,
            periodSeconds = 20.5f,
            freqX = 1.0f,
            freqY = 1.0f,
            phaseRad = (PI * 0.9).toFloat(),
            usePlusBlend = true,
        ),
        // 5. Faint lavender, very low opacity (22.0s cycle)
        AnimatedBlobSpec(
            id = "lavender_faint",
            color = Color(0xFFC4C8FF),
            anchorXFraction = 0.26f,
            anchorYFraction = 0.80f,
            ampXFraction = 0.18f,
            ampYFraction = 0.10f,
            baseRadiusFraction = 0.62f,
            pulseFraction = 0.09f,
            minOpacity = 0.60f,
            maxOpacity = 0.72f,
            opacityScale = 0.28f,
            periodSeconds = 22.0f,
            freqX = 2.0f,
            freqY = 1.0f,
            phaseRad = (PI * 1.35).toFloat(),
            usePlusBlend = true,
        ),
    )

    // Dark theme base & 5 deep navy/blue blobs over near-black
    val DarkBaseColor = Color(0xFF060A14)
    val DarkReadabilityScrim = Color(0x28060A14)

    val DarkBlobs: List<AnimatedBlobSpec> = listOf(
        AnimatedBlobSpec(
            id = "navy_top",
            color = Color(0xFF14306B),
            anchorXFraction = 0.50f,
            anchorYFraction = 0.16f,
            ampXFraction = 0.24f,
            ampYFraction = 0.05f,
            baseRadiusFraction = 0.76f,
            pulseFraction = 0.09f,
            minOpacity = 0.64f,
            maxOpacity = 0.86f,
            opacityScale = 0.90f,
            periodSeconds = 15.5f,
            freqX = 1.0f,
            freqY = 0.5f,
            phaseRad = 0.0f,
            usePlusBlend = false,
        ),
        AnimatedBlobSpec(
            id = "royal_mid",
            color = Color(0xFF1F4A9E),
            anchorXFraction = 0.56f,
            anchorYFraction = 0.52f,
            ampXFraction = 0.07f,
            ampYFraction = 0.15f,
            baseRadiusFraction = 0.70f,
            pulseFraction = 0.10f,
            minOpacity = 0.60f,
            maxOpacity = 0.80f,
            opacityScale = 0.68f,
            periodSeconds = 18.0f,
            freqX = 0.5f,
            freqY = 1.0f,
            phaseRad = (PI / 3.0).toFloat(),
            usePlusBlend = false,
        ),
        AnimatedBlobSpec(
            id = "deep_left",
            color = Color(0xFF0B1B3A),
            anchorXFraction = 0.12f,
            anchorYFraction = 0.36f,
            ampXFraction = 0.08f,
            ampYFraction = 0.08f,
            baseRadiusFraction = 0.64f,
            pulseFraction = 0.10f,
            minOpacity = 0.66f,
            maxOpacity = 0.90f,
            opacityScale = 1.0f,
            periodSeconds = 14.5f,
            freqX = 1.0f,
            freqY = 1.0f,
            phaseRad = (PI / 1.7).toFloat(),
            usePlusBlend = false,
        ),
        AnimatedBlobSpec(
            id = "cobalt_diag",
            color = Color(0xFF1F4A9E),
            anchorXFraction = 0.78f,
            anchorYFraction = 0.74f,
            ampXFraction = 0.22f,
            ampYFraction = 0.16f,
            baseRadiusFraction = 0.58f,
            pulseFraction = 0.08f,
            minOpacity = 0.60f,
            maxOpacity = 0.75f,
            opacityScale = 0.42f,
            periodSeconds = 20.5f,
            freqX = 1.0f,
            freqY = 1.0f,
            phaseRad = (PI * 0.9).toFloat(),
            usePlusBlend = true,
        ),
        AnimatedBlobSpec(
            id = "indigo_faint",
            color = Color(0xFF14306B),
            anchorXFraction = 0.26f,
            anchorYFraction = 0.80f,
            ampXFraction = 0.16f,
            ampYFraction = 0.10f,
            baseRadiusFraction = 0.62f,
            pulseFraction = 0.09f,
            minOpacity = 0.60f,
            maxOpacity = 0.72f,
            opacityScale = 0.38f,
            periodSeconds = 22.0f,
            freqX = 2.0f,
            freqY = 1.0f,
            phaseRad = (PI * 1.35).toFloat(),
            usePlusBlend = true,
        ),
    )

    /**
     * Evaluates a smooth Lissajous position, 8–10% size pulse, and 0.6–0.9 eased opacity
     * for [spec] at [timeSeconds].
     */
    fun computeBlobFrame(
        spec: AnimatedBlobSpec,
        timeSeconds: Float,
        width: Float,
        height: Float,
    ): AnimatedBlobFrame {
        val omega = (2.0 * PI).toFloat() / spec.periodSeconds
        val angle = timeSeconds * omega + spec.phaseRad

        val dx = sin(angle * spec.freqX) * spec.ampXFraction * width
        val dy = cos(angle * spec.freqY) * spec.ampYFraction * height

        // Smoothly eased 0..1 wave for size pulse and opacity
        val wave = (sin(angle * 0.9f) + 1f) * 0.5f
        val eased = wave * wave * (3f - 2f * wave) // smoothstep

        val baseDim = maxOf(width, height).coerceAtLeast(1f)
        val radius = baseDim * spec.baseRadiusFraction * (1f + (eased - 0.5f) * 2f * spec.pulseFraction)
        val rawOpacity = spec.minOpacity + (spec.maxOpacity - spec.minOpacity) * eased
        val effectiveAlpha = (rawOpacity * spec.opacityScale).coerceIn(0f, 1f)

        return AnimatedBlobFrame(
            centerX = spec.anchorXFraction * width + dx,
            centerY = spec.anchorYFraction * height + dy,
            radius = radius.coerceAtLeast(1f),
            alpha = effectiveAlpha,
            color = spec.color,
            usePlusBlend = spec.usePlusBlend,
        )
    }
}
