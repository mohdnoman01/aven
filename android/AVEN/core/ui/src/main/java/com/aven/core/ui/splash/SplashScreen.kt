

package com.aven.core.ui.splash

import android.app.Activity
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import androidx.annotation.RawRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.delay

/**
 * Adapter function for backward compatibility with AppNavigation.
 */
@Composable
fun SplashScreen(
    onSplashFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    AvenSplashScreen(
        modifier = modifier,
        onFinished = onSplashFinished
    )
}

/**
 * AVEN cinematic opening screen (~3.9s).
 *
 * Ek hi master timeline (0..3900 ms) chalti hai, aur har element apni time-window se
 * apna progress nikalta hai. Timeline sirf draw phase mein read hoti hai, isliye
 * animation ke dauran recomposition nahi hota.
 *
 * Usage:
 *   setContent { AvenSplashScreen(onFinished = { /* navigate */ }) }
 *   Sound: res/raw/aven_splash.mp3 rakho, phir AvenSplashScreen(soundRes = R.raw.aven_splash, ...)
 *   Experiment: AvenSplashScreen(backdrop = AvenBackdrop.PlumGlow, accent = AvenAccent.Star, ...)
 */
@Composable
fun AvenSplashScreen(
    modifier: Modifier = Modifier,
    logoSize: Dp = 178.dp, // 1 SVG unit = 1dp, Figma frame (393dp) ke hisaab se
    appName: String = "AVEN",
    tagline: String = "A PLACE TO FIND YOUR PEOPLE",
    backdrop: AvenBackdrop = AvenBackdrop.Classic,
    accent: AvenAccent = AvenAccent.GlowDot,
    @RawRes soundRes: Int? = null, // res/raw/aven_splash.mp3 -> R.raw.aven_splash
    onFinished: () -> Unit,
) {
    val currentOnFinished by rememberUpdatedState(onFinished)
    val context = LocalContext.current
    val view = LocalView.current
    val timeline = remember { Animatable(0f) }
    var nameWidthPx by remember { mutableIntStateOf(0) }

    DisposableEffect(backdrop) {
        val window = (view.context as? Activity)?.window
        val previousColor = window?.statusBarColor
        window?.statusBarColor = backdrop.top.toArgb()
        onDispose {
            if (window != null && previousColor != null) {
                window.statusBarColor = previousColor
            }
        }
    }

    LaunchedEffect(Unit) {
        val player = soundRes?.let { createPlayer(context, it) } // pehle prepare, phir dono ek saath
        try {
            player?.start()
            timeline.animateTo(TOTAL_MS, tween(TOTAL_MS.toInt(), easing = LinearEasing))
            delay(250)
            currentOnFinished()
        } finally {
            player?.release()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(0f to backdrop.top, 0.55f to backdrop.mid, 1f to backdrop.bottom),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) { drawGlow(timeline.value, backdrop) }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Canvas(
                    Modifier
                        .size(logoSize)
                        .graphicsLayer {
                            // Row ke hisaab se logo left mein baitha hai; shuru mein usse
                            // screen ke center par laane ke liye right shift, phir slide-in.
                            val slide = progress(timeline.value, SLIDE, EaseInOutCubic)
                            translationX = (nameWidthPx + NAME_GAP.toPx()) / 2f * (1f - slide)
                        },
                ) { drawLogo(timeline.value, accent) }

                Spacer(Modifier.width(NAME_GAP))

                BasicText(
                    text = appName,
                    style = TextStyle(
                        color = Color(0xFFF3E8FF),
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                    ),
                    modifier = Modifier
                        .onSizeChanged { nameWidthPx = it.width }
                        .graphicsLayer {
                            val k = progress(timeline.value, NAME)
                            alpha = k
                            translationX = -24.dp.toPx() * (1f - k) // logo ke peeche se nikalta hai
                        },
                )
            }

            Spacer(Modifier.height(4.dp))

            BasicText(
                text = tagline,
                style = TextStyle(
                    color = Color(0xFFCDBFE6),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp,
                ),
                modifier = Modifier.graphicsLayer {
                    val k = progress(timeline.value, TAGLINE)
                    alpha = k
                    translationY = 8.dp.toPx() * (1f - k)
                },
            )
        }
    }
}

/** Sound skip hoti hai agar user ka music already chal raha ho. Prepared player ya null. */
private fun createPlayer(context: Context, @RawRes resId: Int): MediaPlayer? {
    val audio = context.getSystemService(AudioManager::class.java)
    if (audio?.isMusicActive == true) return null
    val attrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION) // UI sound, silent mode mein usually mute
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    return MediaPlayer.create(context, resId, attrs, AudioManager.AUDIO_SESSION_ID_GENERATE)
        ?.apply { setVolume(0.9f, 0.9f) }
}

enum class AvenAccent { GlowDot, Star }

/** Background ke 3 vertical colors + logo ke peeche ka bloom + neeche-right ka corner glow. */
class AvenBackdrop(
    val top: Color,
    val mid: Color,
    val bottom: Color,
    val bloom: Color,
    val corner: Color,
) {
    companion object {
        val Classic = AvenBackdrop(Color(0xFF060111), Color(0xFF0A0120), Color(0xFF170140), Color(0xFF7537E0), Color(0xFF1A004A))
        val InkViolet = AvenBackdrop(Color(0xFF040109), Color(0xFF0A0316), Color(0xFF110626), Color(0xFF6D3BD6), Color(0xFF170638))
        val PlumGlow = AvenBackdrop(Color(0xFF07020F), Color(0xFF12041C), Color(0xFF260A37), Color(0xFF8B3FD0), Color(0xFF4A0F4E))
        val Twilight = AvenBackdrop(Color(0xFF050719), Color(0xFF0C0B2A), Color(0xFF1C0E4D), Color(0xFF5B4BE0), Color(0xFF2A1170))
    }
}

// ---------------------------------------------------------------- timeline

private const val VIEWBOX = 178f
private const val TOTAL_MS = 3900f
private val NAME_GAP = 6.dp // logo box ke khaali margin ke baad visible gap ~34dp banta hai

private class Win(val start: Float, val end: Float)

private val GLOW = Win(0f, 1200f)
private val SETTLE = Win(0f, 2400f)
private val RING = Win(300f, 1100f)
private val BODY = Win(800f, 1400f)
private val FOOT = Win(1100f, 1500f)
private val SPARK = Win(1900f, 2400f)
private val PULSE = Win(2200f, 2800f)
private val TWINKLE = Win(2400f, 2800f)
private val SLIDE = Win(2300f, 3000f)   // logo center se left
private val NAME = Win(2500f, 3100f)    // AVEN fade + slide
private val TAGLINE = Win(3000f, 3600f) // tagline fade-up (phir hold)

private val BackOut = Easing { x ->
    val c1 = 1.70158f
    val c3 = c1 + 1f
    val p = x - 1f
    1f + c3 * p * p * p + c1 * p * p
}

private fun progress(t: Float, w: Win, easing: Easing = EaseOutCubic): Float =
    easing.transform(((t - w.start) / (w.end - w.start)).coerceIn(0f, 1f))

// ---------------------------------------------------------------- artwork (Figma SVG se)

private class Piece(val path: Path, val brush: Brush)
private class Person(val head: Piece, val torso: Piece, val pivot: Offset, val window: Win)

private fun p(d: String): Path = PathParser().parsePathString(d).toPath()

private fun lin(x1: Float, y1: Float, x2: Float, y2: Float, vararg stops: Pair<Float, Color>) =
    Brush.linearGradient(*stops, start = Offset(x1, y1), end = Offset(x2, y2))

private object Art {
    val foot = Piece(p("M106.538 112.419L129.713 97.8914L149.775 134.901H135.593C123.487 135.593 116.915 129.021 106.538 112.419Z"), lin(117.952f, 103.426f, 137.667f, 136.631f, 0f to Color(0xFF4713BB), 0.26f to Color(0xFF7537E0), 0.65f to Color(0xFFD2AAFF), 1f to Color(0xFFFFFFFF)))
    val body = Piece(p("M39.0875 120.374L75.4069 52.9267C79.5576 45.3172 83.7084 41.5125 90.2805 41.5125C96.8526 41.5125 100.657 45.3172 105.154 53.2725L128.329 97.5456C116.223 80.9432 102.387 65.0326 91.6641 65.0326C85.092 64.6867 81.633 69.1832 77.4823 75.0632L48.0809 122.103L39.0875 120.374Z"), lin(86.8215f, 41.5125f, 67.4528f, 123.141f, 0f to Color(0xFFFFFFFF), 0.27f to Color(0xFFEDDAFF), 0.52f to Color(0xFFBF88FF), 0.77f to Color(0xFF7834ED), 1f to Color(0xFF380CB0)))
    val ringLinear = Piece(p("M120.379 69.175C134.563 69.8668 144.249 74.3631 143.903 83.7015C143.558 96.8446 123.838 109.296 102.044 118.634C79.2108 128.319 47.0376 136.62 32.5077 128.665C20.3994 122.093 28.0103 109.642 48.7673 100.649C39.7726 106.875 33.8915 114.138 37.005 118.98C43.924 129.356 77.1351 117.251 96.1624 109.988C114.844 102.724 134.909 92.0024 138.022 84.3933C141.136 76.0924 134.563 70.9044 120.379 69.175Z"), lin(67.7944f, 133.507f, 104.108f, 80.235f, 0f to Color(0xFFA361F4), 0.19f to Color(0xFFD2A9FF), 0.49f to Color(0xFFEEDCFF), 0.8f to Color(0xFFFFFFFF), 1f to Color(0xFFFAF5FF)))
    val ringGlow = Piece(p("M120.379 69.175C134.563 69.8668 144.249 74.3631 143.903 83.7015C143.558 96.8446 123.838 109.296 102.044 118.634C79.2108 128.319 47.0376 136.62 32.5077 128.665C20.3994 122.093 28.0103 109.642 48.7673 100.649C39.7726 106.875 33.8915 114.138 37.005 118.98C43.924 129.356 77.1351 117.251 96.1624 109.988C114.844 102.724 134.909 92.0024 138.022 84.3933C141.136 76.0924 134.563 70.9044 120.379 69.175Z"), Brush.radialGradient(0f to Color(0xFF5520CD), 0.47f to Color(0xFF8D47E9), 1f to Color(0x00D5AFFF), center = Offset(44.27f, 116.559f), radius = 22.83f))
    val spark = Piece(p("M141.467 51.2C142.505 59.495 143.197 60.1863 151.5 61.5688C143.197 62.6056 142.505 63.6425 141.467 71.9375C140.083 63.6425 139.391 62.6056 131.088 61.5688C139.391 60.1863 140.083 59.495 141.467 51.2Z"), lin(136.191f, 51.2f, 145.62f, 71.826f, 0f to Color(0xFFFFFFFF), 0.4f to Color(0xFFF1DFFF), 1f to Color(0xFFAC69F4)))
    val sparkPivot = Offset(141.467f, 61.569f)
    // SVG draw order: left, right, centre
    val people = listOf(
        Person(Piece(p("M73.6791 99.9655C76.162 99.9655 78.1749 97.9529 78.1749 95.4702C78.1749 92.9876 76.162 90.975 73.6791 90.975C71.1961 90.975 69.1832 92.9876 69.1832 95.4702C69.1832 97.9529 71.1961 99.9655 73.6791 99.9655Z"), lin(71.4311f, 90.975f, 75.4765f, 99.9659f, 0f to Color(0xFFFFFFFF), 0.4f to Color(0xFFF1DFFF), 1f to Color(0xFFAC69F4))), Piece(p("M61.575 121.75C63.3041 113.105 63.6499 106.19 69.1833 102.732C72.2958 100.657 76.0999 101.003 79.2124 104.115L76.4458 118.292L61.575 121.75Z"), lin(66.8662f, 101.424f, 74.7813f, 121.047f, 0f to Color(0xFFE5C8FF), 0.28f to Color(0xFFB778FB), 0.62f to Color(0xFF7431E1), 1f to Color(0xFF390AA6))), Offset(70f, 121f), Win(1400f, 1850f)),
        Person(Piece(p("M109.998 96.5068C112.385 96.5068 114.32 94.5717 114.32 92.1847C114.32 89.7976 112.385 87.8625 109.998 87.8625C107.611 87.8625 105.676 89.7976 105.676 92.1847C105.676 94.5717 107.611 96.5068 109.998 96.5068Z"), lin(107.837f, 87.8625f, 111.727f, 96.5065f, 0f to Color(0xFFFFFFFF), 0.4f to Color(0xFFF1DFFF), 1f to Color(0xFFAC69F4))), Piece(p("M102.738 101.348C106.541 95.8153 113.801 96.1611 117.95 102.731L105.849 111.375L102.738 101.348Z"), lin(107.301f, 97.4778f, 111.827f, 111.631f, 0f to Color(0xFFE5C8FF), 0.28f to Color(0xFFB778FB), 0.62f to Color(0xFF7431E1), 1f to Color(0xFF390AA6))), Offset(110f, 111f), Win(1600f, 2050f)),
        Person(Piece(p("M91.3229 92.0167C94.6659 92.0167 97.3758 89.3071 97.3758 85.9646C97.3758 82.6221 94.6659 79.9125 91.3229 79.9125C87.98 79.9125 85.27 82.6221 85.27 85.9646C85.27 89.3071 87.98 92.0167 91.3229 92.0167Z"), lin(88.2965f, 79.9125f, 93.7429f, 92.0172f, 0f to Color(0xFFFFFFFF), 0.4f to Color(0xFFF1DFFF), 1f to Color(0xFFAC69F4))), Piece(p("M75.4125 119.338C76.796 111.383 77.4878 102.738 82.3301 97.2042C86.4807 92.7083 93.0524 92.0167 97.8947 94.7833C102.391 97.55 103.775 103.775 105.85 111.038C96.8571 114.842 86.4807 117.608 75.4125 119.338Z"), lin(84.5437f, 93.1449f, 92.6626f, 120.101f, 0f to Color(0xFFE5C8FF), 0.28f to Color(0xFFB778FB), 0.62f to Color(0xFF7431E1), 1f to Color(0xFF390AA6))), Offset(90.5f, 119f), Win(1500f, 1950f)),
    )
}

// ---------------------------------------------------------------- drawing

private fun DrawScope.drawGlow(t: Float, b: AvenBackdrop) {
    val intro = progress(t, GLOW)
    val beat = sin(PI.toFloat() * progress(t, PULSE, EaseInOutSine))
    val alpha = 0.22f * intro + 0.12f * beat
    val c = Offset(size.width / 2f, size.height / 2f)
    val r = size.width * 0.8f
    drawCircle(
        brush = Brush.radialGradient(
            0f to b.bloom.copy(alpha = alpha), 1f to Color.Transparent,
            center = c, radius = r,
        ),
        radius = r, center = c,
    )
    val corner = Offset(size.width, size.height)
    drawCircle(
        brush = Brush.radialGradient(
            0f to b.corner, 1f to Color.Transparent,
            center = corner, radius = size.width * 0.9f,
        ),
        radius = size.width * 0.9f, center = corner,
    )
}

private fun DrawScope.drawLogo(t: Float, accent: AvenAccent) {
    val fit = size.minDimension / VIEWBOX
    val settle = lerp(0.9f, 1f, progress(t, SETTLE))
    withTransform({
        scale(settle, settle, pivot = center)
        scale(fit, fit, pivot = Offset.Zero)
    }) {
        drawFoot(t)
        drawBody(t)
        Art.people.forEach { drawPerson(t, it) }
        drawRing(t)
        if (accent == AvenAccent.Star) drawSpark(t) else drawGlowDot(t)
    }
}

private fun DrawScope.draw(piece: Piece, alpha: Float) =
    drawPath(piece.path, piece.brush, alpha = alpha.coerceIn(0f, 1f))

private fun DrawScope.drawFoot(t: Float) {
    val k = progress(t, FOOT)
    withTransform({ translate((1f - k) * 14f, (1f - k) * 10f) }) { draw(Art.foot, k) }
}

private fun DrawScope.drawBody(t: Float) {
    val k = progress(t, BODY, EaseInOutCubic)
    clipRect(0f, 0f, VIEWBOX, lerp(41f, 125f, k)) { draw(Art.body, k * 1.5f) }
}

private fun DrawScope.drawPerson(t: Float, person: Person) {
    val k = progress(t, person.window, BackOut)
    if (k <= 0f) return
    withTransform({ scale(k, k, pivot = person.pivot) }) {
        draw(person.head, k)
        draw(person.torso, k)
    }
}

private fun DrawScope.drawRing(t: Float) {
    val k = progress(t, RING, EaseInOutCubic)
    if (k <= 0f) return
    withTransform({ rotate(lerp(-14f, 0f, k), pivot = Offset(89f, 100f)) }) {
        clipRect(0f, 0f, lerp(20f, 150f, k), VIEWBOX) {
            draw(Art.ringLinear, k * 2f)
            draw(Art.ringGlow, k * 2f)
        }
    }
}

private fun DrawScope.drawSpark(t: Float) {
    val k = progress(t, SPARK, BackOut)
    if (k <= 0f) return
    val twinkle = 0.18f * sin(PI.toFloat() * progress(t, TWINKLE, LinearEasing))
    val s = k * (1f + twinkle)
    withTransform({
        rotate(lerp(-120f, 0f, k), pivot = Art.sparkPivot)
        scale(s, s, pivot = Art.sparkPivot)
    }) { draw(Art.spark, k) }
}

// Tootte tare jaisa dot: upar-left se streak karta hai, sparkle wali jagah par land hota hai,
// ek flash deta hai, phir halka breathe karta hai.
private val DOT_FROM = Offset(52f, 4f)
private val DOT_TO = Offset(141.5f, 61.6f)
private val DOT_TRAVEL = Win(1900f, 2350f)
private val DOT_SETTLE = Win(2350f, 2800f)

private fun DrawScope.drawGlowDot(t: Float) {
    if (t < DOT_TRAVEL.start) return
    val travel = progress(t, DOT_TRAVEL)
    val head = lerp(DOT_FROM, DOT_TO, travel)
    val flash = 1f - progress(t, DOT_SETTLE)
    val breathe = if (t > DOT_SETTLE.start) {
        0.5f + 0.5f * sin(2f * PI.toFloat() * (t - DOT_SETTLE.start) / 900f)
    } else 0f

    if (travel < 1f) { // comet tail: head ke peeche fade hote chhote circles
        for (i in 1..14) {
            val a = 1f - i / 15f
            drawCircle(
                color = Color(0xFFE9D5FF).copy(alpha = (0.55f * a * a * (1f - travel)).coerceIn(0f, 1f)),
                radius = 2.4f * (1f - i / 18f),
                center = lerp(DOT_FROM, DOT_TO, (travel - i * 0.025f).coerceAtLeast(0f)),
            )
        }
    }
    val haloR = 11f * (1f + 0.9f * flash + 0.12f * breathe * (1f - flash))
    val haloA = 0.55f + 0.35f * flash
    drawCircle(
        brush = Brush.radialGradient(
            0f to Color(0xFFD7B8FF).copy(alpha = haloA),
            0.4f to Color(0xFF9B5CF5).copy(alpha = haloA * 0.35f),
            1f to Color.Transparent,
            center = head, radius = haloR,
        ),
        radius = haloR, center = head,
    )
    drawCircle(
        color = Color.White.copy(alpha = (travel * 6f).coerceIn(0f, 1f)),
        radius = 2.2f * (1f + 0.1f * breathe),
        center = head,
    )
}
