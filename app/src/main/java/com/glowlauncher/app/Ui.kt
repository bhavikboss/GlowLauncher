package com.glowlauncher.app

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Typeface
import android.os.BatteryManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.BasicText
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** (label, android typeface family name) */
val FONT_CHOICES = listOf(
    "Light" to "sans-serif-light",
    "Thin" to "sans-serif-thin",
    "Regular" to "sans-serif",
    "Medium" to "sans-serif-medium",
    "Black" to "sans-serif-black",
    "Condensed" to "sans-serif-condensed",
    "Serif" to "serif",
    "Mono" to "monospace",
    "Cursive" to "cursive",
    "Casual" to "casual"
)

fun fontFamilyFor(ctx: Context, name: String): FontFamily = try {
    val tf = if (name.startsWith("custom:"))
        Typeface.createFromFile(File(ctx.filesDir, "custom_font.ttf"))
    else Typeface.create(name, Typeface.NORMAL)
    FontFamily(tf)
} catch (_: Throwable) {
    FontFamily.Default
}

fun hAlign(a: Int): Alignment.Horizontal = when (a) {
    0 -> Alignment.Start
    1 -> Alignment.CenterHorizontally
    else -> Alignment.End
}

/** Text with a real blurred glow. Reads font / colour / glow from the live settings. */
@Composable
fun GlowText(
    text: String,
    size: TextUnit,
    modifier: Modifier = Modifier,
    color: Color? = null,
    glow: Boolean = true,
    glowScale: Float = 1f,
    maxLines: Int = 1,
    align: Int? = null
) {
    val cfg = LocalCfg.current
    val ctx = LocalContext.current
    val density = LocalDensity.current.density
    val family = remember(cfg.fontName) { fontFamilyFor(ctx, cfg.fontName) }
    val a = align ?: cfg.align
    val base = TextStyle(
        color = color ?: Color(cfg.textColor),
        fontSize = size,
        fontFamily = family,
        letterSpacing = cfg.letterSpacing.sp,
        textAlign = when (a) { 0 -> TextAlign.Start; 1 -> TextAlign.Center; else -> TextAlign.End }
    )
    Box(
        modifier,
        contentAlignment = when (a) { 0 -> Alignment.CenterStart; 1 -> Alignment.Center; else -> Alignment.CenterEnd }
    ) {
        if (glow && cfg.glowOn && cfg.glowRadius > 0f) {
            val gc = Color(cfg.glowColor)
            val r = cfg.glowRadius * density * glowScale
            if (cfg.glowBoost) {
                BasicText(
                    text,
                    style = base.copy(shadow = Shadow(gc, Offset.Zero, r * 1.7f)),
                    maxLines = maxLines, overflow = TextOverflow.Ellipsis, softWrap = maxLines > 1
                )
            }
            BasicText(
                text,
                style = base.copy(shadow = Shadow(gc.copy(alpha = cfg.glowAlpha), Offset.Zero, r)),
                maxLines = maxLines, overflow = TextOverflow.Ellipsis, softWrap = maxLines > 1
            )
        } else {
            BasicText(text, style = base, maxLines = maxLines, overflow = TextOverflow.Ellipsis, softWrap = maxLines > 1)
        }
    }
}

/** Tap + long-press with a soft fade on press instead of a ripple. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.pressable(onClick: () -> Unit, onLong: (() -> Unit)? = null): Modifier {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val a by animateFloatAsState(if (pressed) 0.45f else 1f, tween(90), label = "press")
    return this
        .graphicsLayer { alpha = a }
        .combinedClickable(interactionSource = src, indication = null, onClick = onClick, onLongClick = onLong)
}

@Composable
fun BackgroundLayer(modifier: Modifier = Modifier) {
    val c = LocalCfg.current
    when (c.bgMode) {
        0 -> Box(modifier.background(Color.Black.copy(alpha = c.dim)))
        1 -> Box(modifier.background(Color.Black))
        2 -> Box(modifier.background(Color(0xFF121212)))
        3 -> Box(modifier.background(Brush.verticalGradient(listOf(Color(c.bgColor), Color(c.bgColor2)))))
        else -> Box(modifier.background(Color(c.bgColor)))
    }
}

// ---------- clock / battery ----------

@Composable
fun rememberNow(everySecond: Boolean): State<LocalDateTime> {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return produceState(LocalDateTime.now(), everySecond) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = LocalDateTime.now()
                val t = System.currentTimeMillis()
                delay(if (everySecond) 1000L - t % 1000L else 60000L - t % 60000L)
            }
        }
    }
}

data class Batt(val level: Int, val charging: Boolean)

@Composable
fun rememberBattery(): State<Batt> {
    val ctx = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return produceState(Batt(100, false)) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val i = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                if (i != null) {
                    val lvl = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                    val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                    val st = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                    val charging = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL
                    if (lvl >= 0) value = Batt(lvl * 100 / scale.coerceAtLeast(1), charging)
                }
                delay(60_000L)
            }
        }
    }
}

fun timeText(now: LocalDateTime, c: Cfg): String {
    val p = buildString {
        append(if (c.clock24) "HH:mm" else "h:mm")
        if (c.showSeconds) append(":ss")
        if (!c.clock24 && c.showAmPm) append(" a")
    }
    return now.format(DateTimeFormatter.ofPattern(p, Locale.getDefault()))
}

fun dateText(now: LocalDateTime, c: Cfg): String = try {
    now.format(DateTimeFormatter.ofPattern(c.dateFormat, Locale.getDefault()))
} catch (_: Throwable) {
    now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()))
}
