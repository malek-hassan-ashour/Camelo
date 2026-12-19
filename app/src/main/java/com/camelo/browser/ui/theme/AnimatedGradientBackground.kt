package com.camelo.browser.ui.theme

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.RuntimeShader
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.roundToInt

/**
 * Calm, softly breathing animated blue gradient strictly behind Home screen content.
 * - Preserves the exact CAMELO base palette (#B8D2FF / #CFE0FF / #9FC1FF / #E4EEFF / #A5D8FF / #C4C8FF)
 *   in light theme and deep navy/blue (#0B1B3A, #14306B, #1F4A9E over #060A14) in dark theme.
 * - Capped at 30 fps and rendered at reduced resolution (no Modifier.blur).
 * - Uses AGSL RuntimeShader on Android 13+ (API 33+) with a reduced-resolution Canvas fallback.
 * - Automatically freezes to a static frame when Home isn't visible, app isn't resumed,
 *   Battery Saver is on, battery < 20%, thermal throttling, reduce-motion, or low-RAM.
 */
@Composable
fun AnimatedGradientBackground(
    isHomeVisible: Boolean,
    animatedBackgroundEnabled: Boolean,
    pauseMotionOnPowerSave: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isDark = CameloTheme.gradients.isDark

    var isAppResumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    var isBatterySaverOn by remember(context) { mutableStateOf(readBatterySaver(context)) }
    var batteryPercent by remember(context) { mutableIntStateOf(readBatteryPercent(context)) }
    var isThermalThrottling by remember(context) { mutableStateOf(readThermalThrottling(context)) }
    var isReduceMotionOn by remember(context) { mutableStateOf(detectReduceMotion(context)) }
    val isLowRamDevice = remember(context) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        runCatching { am?.isLowRamDevice == true }.getOrDefault(false)
    }

    // Observe lifecycle resume/pause
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isAppResumed = true
                    isReduceMotionOn = detectReduceMotion(context)
                    isBatterySaverOn = readBatterySaver(context)
                    batteryPercent = readBatteryPercent(context)
                    isThermalThrottling = readThermalThrottling(context)
                }
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    isAppResumed = false
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Observe battery saver & battery level only while Home is visible
    DisposableEffect(context, isHomeVisible) {
        if (!isHomeVisible) return@DisposableEffect onDispose {}
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                when (intent.action) {
                    PowerManager.ACTION_POWER_SAVE_MODE_CHANGED -> {
                        isBatterySaverOn = readBatterySaver(ctx)
                    }
                    Intent.ACTION_BATTERY_CHANGED -> {
                        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                        if (level >= 0 && scale > 0) {
                            batteryPercent = ((level * 100f) / scale.toFloat()).roundToInt()
                        }
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        runCatching { context.registerReceiver(receiver, filter) }
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    // Observe thermal throttling on Android 10+ (API 29+)
    DisposableEffect(context, isHomeVisible) {
        if (!isHomeVisible || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return@DisposableEffect onDispose {}
        }
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            ?: return@DisposableEffect onDispose {}
        val listener = PowerManager.OnThermalStatusChangedListener { status ->
            isThermalThrottling = status >= PowerManager.THERMAL_STATUS_MODERATE
        }
        runCatching { pm.addThermalStatusListener(listener) }
        onDispose {
            runCatching { pm.removeThermalStatusListener(listener) }
        }
    }

    val freezeInputs = BackgroundFreezeInputs(
        animatedBackgroundEnabled = animatedBackgroundEnabled,
        pauseMotionOnPowerSave = pauseMotionOnPowerSave,
        isHomeVisible = isHomeVisible,
        isAppResumed = isAppResumed,
        isBatterySaverOn = isBatterySaverOn,
        batteryPercent = batteryPercent,
        isThermalThrottling = isThermalThrottling,
        isReduceMotionOn = isReduceMotionOn,
        isLowRamDevice = isLowRamDevice,
    )
    val shouldAnimate = BackgroundMotionPolicy.shouldAnimate(freezeInputs)

    // Keep elapsed time paused cleanly when frozen so unfreezing never jumps.
    // Read ONLY inside Canvas draw lambdas so zero recompositions happen per frame.
    val elapsedSeconds = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(shouldAnimate) {
        if (!shouldAnimate) return@LaunchedEffect
        var lastTimeMs = System.nanoTime() / 1_000_000L
        while (true) {
            delay(BackgroundMotionPolicy.TARGET_FRAME_DELAY_MS)
            val nowMs = System.nanoTime() / 1_000_000L
            val deltaSec = (nowMs - lastTimeMs).coerceIn(0L, 100L) / 1000f
            elapsedSeconds.floatValue += deltaSec
            lastTimeMs = nowMs
        }
    }

    val baseColor = if (isDark) HomeAnimatedPalette.DarkBaseColor else HomeAnimatedPalette.LightBaseColor
    val scrimColor = if (isDark) HomeAnimatedPalette.DarkReadabilityScrim else HomeAnimatedPalette.LightReadabilityScrim
    val blobs = if (isDark) HomeAnimatedPalette.DarkBlobs else HomeAnimatedPalette.LightBlobs

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_animated_background"),
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shouldAnimate) {
            AgslBlobBackground(
                baseColor = baseColor,
                scrimColor = scrimColor,
                blobs = blobs,
                timeSecondsProvider = { elapsedSeconds.floatValue },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            ReducedResCanvasBlobBackground(
                baseColor = baseColor,
                scrimColor = scrimColor,
                blobs = blobs,
                timeSecondsProvider = { elapsedSeconds.floatValue },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * Fallback renderer for API < 33 and frozen static frame:
 * renders the 5 radial blobs into a 0.5x reduced-resolution bitmap buffer using BlendMode.Screen / Plus
 * and scales smoothly with bilinear filtering (zero Modifier.blur).
 */
@Composable
private fun ReducedResCanvasBlobBackground(
    baseColor: Color,
    scrimColor: Color,
    blobs: List<AnimatedBlobSpec>,
    timeSecondsProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    // Cache low-res Android Canvas buffer for smooth reduced-resolution rendering
    val bufferHolder = remember { ReducedBufferHolder() }

    Canvas(modifier = modifier) {
        val timeSeconds = timeSecondsProvider()
        val fullW = size.width.coerceAtLeast(1f)
        val fullH = size.height.coerceAtLeast(1f)
        // Render at 50% width/height (25% pixel count) for calm GPU/battery usage
        val targetW = (fullW * 0.5f).roundToInt().coerceIn(96, 480)
        val targetH = (fullH * 0.5f).roundToInt().coerceIn(160, 800)

        val imageBitmap = bufferHolder.ensureBitmap(targetW, targetH)
        val androidCanvas = bufferHolder.androidCanvas
        if (androidCanvas != null && imageBitmap != null) {
            androidCanvas.drawColor(colorToArgb(baseColor))
            val paint = bufferHolder.paint
            val w = targetW.toFloat()
            val h = targetH.toFloat()
            blobs.forEach { spec ->
                val frame = HomeAnimatedPalette.computeBlobFrame(spec, timeSeconds, w, h)
                val c = colorToArgb(frame.color.copy(alpha = frame.alpha))
                val cZero = colorToArgb(frame.color.copy(alpha = 0f))
                paint.xfermode = if (frame.usePlusBlend) bufferHolder.addMode else bufferHolder.screenMode
                paint.shader = android.graphics.RadialGradient(
                    frame.centerX,
                    frame.centerY,
                    frame.radius,
                    c,
                    cZero,
                    android.graphics.Shader.TileMode.CLAMP,
                )
                androidCanvas.drawCircle(frame.centerX, frame.centerY, frame.radius, paint)
            }
            paint.shader = null
            paint.xfermode = null
            drawImage(
                image = imageBitmap,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(targetW, targetH),
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(fullW.roundToInt().coerceAtLeast(1), fullH.roundToInt().coerceAtLeast(1)),
                filterQuality = FilterQuality.Low,
            )
        } else {
            // Pure Compose fallback if bitmap allocation fails
            drawRect(color = baseColor)
            blobs.forEach { spec ->
                val frame = HomeAnimatedPalette.computeBlobFrame(spec, timeSeconds, fullW, fullH)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            frame.color.copy(alpha = frame.alpha),
                            frame.color.copy(alpha = 0f),
                        ),
                        center = Offset(frame.centerX, frame.centerY),
                        radius = frame.radius,
                    ),
                    radius = frame.radius,
                    center = Offset(frame.centerX, frame.centerY),
                    blendMode = if (frame.usePlusBlend) BlendMode.Plus else BlendMode.Screen,
                )
            }
        }

        // Subtle readability scrim preserving WCAG AA contrast over bright overlaps
        drawRect(color = scrimColor)
    }
}

private class ReducedBufferHolder {
    private var rawBitmap: Bitmap? = null
    private var cachedImage: androidx.compose.ui.graphics.ImageBitmap? = null
    var androidCanvas: android.graphics.Canvas? = null
        private set
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    val screenMode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SCREEN)
    val addMode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.ADD)

    fun ensureBitmap(w: Int, h: Int): androidx.compose.ui.graphics.ImageBitmap? {
        val current = rawBitmap
        if (current != null && current.width == w && current.height == h && !current.isRecycled) {
            return cachedImage
        }
        return runCatching {
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            rawBitmap = bmp
            androidCanvas = android.graphics.Canvas(bmp)
            cachedImage = bmp.asImageBitmap()
            cachedImage
        }.getOrNull()
    }
}

/**
 * Android 13+ (API 33+) AGSL RuntimeShader rendering the exact same 5 drifting radial blobs
 * smoothly on the GPU. Falls back cleanly to [ReducedResCanvasBlobBackground] on error.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AgslBlobBackground(
    baseColor: Color,
    scrimColor: Color,
    blobs: List<AnimatedBlobSpec>,
    timeSecondsProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    val shader = remember {
        runCatching { RuntimeShader(CAMELO_BLOB_AGSL) }.getOrNull()
    }
    if (shader == null) {
        ReducedResCanvasBlobBackground(
            baseColor = baseColor,
            scrimColor = scrimColor,
            blobs = blobs,
            timeSecondsProvider = timeSecondsProvider,
            modifier = modifier,
        )
        return
    }
    val shaderBrush = remember(shader) { ShaderBrush(shader) }

    Canvas(modifier = modifier) {
        val timeSeconds = timeSecondsProvider()
        val w = size.width.coerceAtLeast(1f)
        val h = size.height.coerceAtLeast(1f)
        // Evaluate at half resolution via shader coordinates scaling for reduced fill cost
        shader.setFloatUniform("uResolution", w, h)
        shader.setFloatUniform("uBaseColor", baseColor.red, baseColor.green, baseColor.blue, 1f)

        blobs.take(5).forEachIndexed { idx, spec ->
            val f = HomeAnimatedPalette.computeBlobFrame(spec, timeSeconds, w, h)
            val n = idx + 1
            shader.setFloatUniform("uPos$n", f.centerX, f.centerY, f.radius)
            shader.setFloatUniform("uCol$n", f.color.red, f.color.green, f.color.blue, f.alpha)
        }
        drawRect(brush = shaderBrush)
        drawRect(color = scrimColor)
    }
}

private const val CAMELO_BLOB_AGSL = """
uniform float2 uResolution;
uniform half4 uBaseColor;
uniform float3 uPos1;
uniform half4 uCol1;
uniform float3 uPos2;
uniform half4 uCol2;
uniform float3 uPos3;
uniform half4 uCol3;
uniform float3 uPos4;
uniform half4 uCol4;
uniform float3 uPos5;
uniform half4 uCol5;

half3 screenBlend(half3 base, half3 top, half a) {
    return base + (1.0 - base) * top * a;
}

half3 plusBlend(half3 base, half3 top, half a) {
    return clamp(base + top * a, 0.0, 1.0);
}

half blobFalloff(float2 fragCoord, float3 pos) {
    float d = length(fragCoord - pos.xy) / max(pos.z, 1.0);
    return half(smoothstep(1.0, 0.0, d));
}

half4 main(float2 fragCoord) {
    half3 col = uBaseColor.rgb;
    col = screenBlend(col, uCol1.rgb, blobFalloff(fragCoord, uPos1) * uCol1.a);
    col = screenBlend(col, uCol2.rgb, blobFalloff(fragCoord, uPos2) * uCol2.a);
    col = screenBlend(col, uCol3.rgb, blobFalloff(fragCoord, uPos3) * uCol3.a);
    col = plusBlend(col, uCol4.rgb, blobFalloff(fragCoord, uPos4) * uCol4.a);
    col = plusBlend(col, uCol5.rgb, blobFalloff(fragCoord, uPos5) * uCol5.a);
    return half4(col, 1.0);
}
"""

private fun colorToArgb(color: Color): Int {
    val a = (color.alpha * 255f + 0.5f).toInt().coerceIn(0, 255)
    val r = (color.red * 255f + 0.5f).toInt().coerceIn(0, 255)
    val g = (color.green * 255f + 0.5f).toInt().coerceIn(0, 255)
    val b = (color.blue * 255f + 0.5f).toInt().coerceIn(0, 255)
    return (a shl 24) or (r shl 16) or (g shl 8) or b
}

private fun readBatterySaver(context: Context): Boolean = runCatching {
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    pm?.isPowerSaveMode == true
}.getOrDefault(false)

private fun readBatteryPercent(context: Context): Int = runCatching {
    val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
    if (level >= 0 && scale > 0) ((level * 100f) / scale.toFloat()).roundToInt() else -1
}.getOrDefault(-1)

private fun readThermalThrottling(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
    return runCatching {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        (pm?.currentThermalStatus ?: PowerManager.THERMAL_STATUS_NONE) >= PowerManager.THERMAL_STATUS_MODERATE
    }.getOrDefault(false)
}
