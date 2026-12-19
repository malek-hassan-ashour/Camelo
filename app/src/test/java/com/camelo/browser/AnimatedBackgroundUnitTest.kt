package com.camelo.browser

import androidx.compose.ui.graphics.Color
import com.camelo.browser.ui.theme.BackgroundFreezeInputs
import com.camelo.browser.ui.theme.BackgroundFreezeReason
import com.camelo.browser.ui.theme.BackgroundMotionPolicy
import com.camelo.browser.ui.theme.HomeAnimatedPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimatedBackgroundUnitTest {

    private fun baseInputs() = BackgroundFreezeInputs(
        animatedBackgroundEnabled = true,
        pauseMotionOnPowerSave = true,
        isHomeVisible = true,
        isAppResumed = true,
        isBatterySaverOn = false,
        batteryPercent = 80,
        isThermalThrottling = false,
        isReduceMotionOn = false,
        isLowRamDevice = false,
    )

    @Test
    fun `animates only when all preconditions are healthy`() {
        val inputs = baseInputs()
        assertTrue(BackgroundMotionPolicy.shouldAnimate(inputs))
        assertEquals(BackgroundFreezeReason.NONE, BackgroundMotionPolicy.evaluateFreezeReason(inputs))
    }

    @Test
    fun `freezes when user disables animated background`() {
        val inputs = baseInputs().copy(animatedBackgroundEnabled = false)
        assertFalse(BackgroundMotionPolicy.shouldAnimate(inputs))
        assertEquals(BackgroundFreezeReason.USER_DISABLED, BackgroundMotionPolicy.evaluateFreezeReason(inputs))
    }

    @Test
    fun `freezes when home is hidden or app is paused`() {
        assertEquals(
            BackgroundFreezeReason.HOME_NOT_VISIBLE,
            BackgroundMotionPolicy.evaluateFreezeReason(baseInputs().copy(isHomeVisible = false)),
        )
        assertEquals(
            BackgroundFreezeReason.APP_NOT_RESUMED,
            BackgroundMotionPolicy.evaluateFreezeReason(baseInputs().copy(isAppResumed = false)),
        )
    }

    @Test
    fun `freezes on reduce motion and low ram regardless of power save toggle`() {
        assertEquals(
            BackgroundFreezeReason.REDUCE_MOTION,
            BackgroundMotionPolicy.evaluateFreezeReason(
                baseInputs().copy(isReduceMotionOn = true, pauseMotionOnPowerSave = false),
            ),
        )
        assertEquals(
            BackgroundFreezeReason.LOW_RAM,
            BackgroundMotionPolicy.evaluateFreezeReason(
                baseInputs().copy(isLowRamDevice = true, pauseMotionOnPowerSave = false),
            ),
        )
    }

    @Test
    fun `freezes on battery saver, under 20 percent battery, and thermal throttling`() {
        assertEquals(
            BackgroundFreezeReason.BATTERY_SAVER,
            BackgroundMotionPolicy.evaluateFreezeReason(baseInputs().copy(isBatterySaverOn = true)),
        )
        assertEquals(
            BackgroundFreezeReason.LOW_BATTERY,
            BackgroundMotionPolicy.evaluateFreezeReason(baseInputs().copy(batteryPercent = 19)),
        )
        assertTrue(BackgroundMotionPolicy.shouldAnimate(baseInputs().copy(batteryPercent = 20)))
        assertTrue(BackgroundMotionPolicy.shouldAnimate(baseInputs().copy(batteryPercent = -1))) // unknown
        assertEquals(
            BackgroundFreezeReason.THERMAL_THROTTLING,
            BackgroundMotionPolicy.evaluateFreezeReason(baseInputs().copy(isThermalThrottling = true)),
        )
    }

    @Test
    fun `power save conditions are ignored when pauseMotionOnPowerSave is false`() {
        val inputs = baseInputs().copy(
            pauseMotionOnPowerSave = false,
            isBatterySaverOn = true,
            batteryPercent = 10,
            isThermalThrottling = true,
        )
        assertTrue(BackgroundMotionPolicy.shouldAnimate(inputs))
    }

    @Test
    fun `frame throttling enforces 30 fps cap`() {
        assertTrue(BackgroundMotionPolicy.shouldAdvanceFrame(lastFrameNanos = 0L, currentFrameNanos = 1_000L))
        assertFalse(BackgroundMotionPolicy.shouldAdvanceFrame(lastFrameNanos = 10_000_000L, currentFrameNanos = 26_000_000L)) // 16ms < 33.3ms
        assertTrue(BackgroundMotionPolicy.shouldAdvanceFrame(lastFrameNanos = 10_000_000L, currentFrameNanos = 44_000_000L)) // 34ms >= 33.3ms
    }

    @Test
    fun `light and dark palettes match spec bounds and drift smoothly over time`() {
        assertEquals(Color(0xFFB8D2FF), HomeAnimatedPalette.LightBaseColor)
        assertEquals(Color(0xFF060A14), HomeAnimatedPalette.DarkBaseColor)
        assertEquals(5, HomeAnimatedPalette.LightBlobs.size)
        assertEquals(5, HomeAnimatedPalette.DarkBlobs.size)

        (HomeAnimatedPalette.LightBlobs + HomeAnimatedPalette.DarkBlobs).forEach { blob ->
            assertTrue("Period out of 14..22s: ${blob.periodSeconds}", blob.periodSeconds in 14f..22f)
            assertTrue("Pulse out of 8..10%: ${blob.pulseFraction}", blob.pulseFraction in 0.08f..0.10f)
            assertTrue("Min opacity out of 0.6..0.9: ${blob.minOpacity}", blob.minOpacity in 0.60f..0.90f)
            assertTrue("Max opacity out of 0.6..0.9: ${blob.maxOpacity}", blob.maxOpacity in 0.60f..0.90f)

            val t0 = HomeAnimatedPalette.computeBlobFrame(blob, timeSeconds = 0f, width = 1080f, height = 2400f)
            val t4 = HomeAnimatedPalette.computeBlobFrame(blob, timeSeconds = 4f, width = 1080f, height = 2400f)
            assertNotEquals("Blob ${blob.id} must drift over time", t0.centerX to t0.centerY, t4.centerX to t4.centerY)
        }
    }
}
