package com.aven.core.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aven.core.designsystem.components.AvenLogoIcon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Animated Splash Screen featuring Pulse & Expand entry animation:
 * 1. Single color Logo Icon pulses into view.
 * 2. Horizontal Wordmark (A V E N + Tagline) expands smoothly out.
 * 3. Triggers [onSplashFinished] after completion to navigate forward.
 */
@Composable
fun SplashScreen(
    onSplashFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Background gradient tones
    val darkBackground = Color(0xFF0D0B18)
    val purpleGlowCenter = Color(0xFF2A1647)

    // Animation states
    val logoScale = remember { Animatable(0.3f) }
    val logoAlpha = remember { Animatable(0f) }
    val wordmarkAlpha = remember { Animatable(0f) }
    val wordmarkTranslationX = remember { Animatable(-30f) }

    // Ambient background pulse animation
    val infiniteTransition = rememberInfiniteTransition(label = "SplashGlowPulse")
    val ambientGlowScale by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "GlowScale"
    )

    LaunchedEffect(Unit) {
        // Step 1: Fade & Scale in Logo Icon (Pulse phase)
        launch {
            logoAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing)
            )
        }
        logoScale.animateTo(
            targetValue = 1.2f,
            animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing)
        )
        logoScale.animateTo(
            targetValue = 1.0f,
            animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing)
        )

        delay(100)

        // Step 2: Expand Wordmark horizontally (Text & Tagline reveal)
        launch {
            wordmarkAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing)
            )
        }
        wordmarkTranslationX.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing)
        )

        // Step 3: Hold briefly then finish splash
        delay(1200)
        onSplashFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(darkBackground),
        contentAlignment = Alignment.Center
    ) {
        // Ambient background glow circle
        Box(
            modifier = Modifier
                .size(320.dp)
                .scale(ambientGlowScale)
                .alpha(0.35f * logoAlpha.value)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(purpleGlowCenter, Color.Transparent)
                    )
                )
        )

        // Main Horizontal Wordmark Layout
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            // Single Color Logo Icon (Pulsing into position)
            AvenLogoIcon(
                modifier = Modifier
                    .size(80.dp)
                    .scale(logoScale.value)
                    .alpha(logoAlpha.value),
                tint = Color.White
            )

            // Horizontal Wordmark Text Section (Expanding horizontally)
            Row(
                modifier = Modifier
                    .alpha(wordmarkAlpha.value)
                    .offset { IntOffset(x = wordmarkTranslationX.value.dp.roundToPx(), y = 0) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(modifier = Modifier.width(20.dp))

                Column(
                    horizontalAlignment = Alignment.Start
                ) {
                    Text(
                        text = "A  V  E  N",
                        color = Color.White,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.SansSerif,
                        letterSpacing = 6.sp
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "—  A PLACE TO FIND YOUR PEOPLE  —",
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 1.8.sp
                    )
                }
            }
        }
    }
}
