package com.aven.feature.onboarding

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aven.core.designsystem.components.AvenButton
import com.aven.core.designsystem.components.AvenGradientBackground
import com.aven.core.designsystem.components.AvenLogoIcon
import com.aven.core.designsystem.components.AvenWordmarkHorizontal
import com.aven.core.designsystem.theme.AvenLavender
import com.aven.core.designsystem.theme.AvenLavenderMuted
import com.aven.core.designsystem.theme.AvenViolet
import com.aven.core.designsystem.theme.AvenVioletSoft
import com.aven.core.designsystem.theme.MintAccent
import com.aven.core.designsystem.theme.TextSecondary

private data class WelcomePage(
    val eyebrow: String,
    val title: String,
    val message: String,
    val accent: Color
)

private val pages = listOf(
    WelcomePage(
        eyebrow = "A quieter social space",
        title = "Find your people.",
        message = "AVEN brings together small communities and real conversations, without the noise.",
        accent = AvenVioletSoft
    ),
    WelcomePage(
        eyebrow = "Belong somewhere",
        title = "Join communities that fit.",
        message = "Start with what you care about. Meet people who show up for the same things.",
        accent = MintAccent
    ),
    WelcomePage(
        eyebrow = "Talk with intent",
        title = "Conversations, not noise.",
        message = "Your space is designed for thoughtful chats and the people you choose to keep close.",
        accent = AvenLavender
    )
)

@Composable
fun WelcomeScreen(
    onGetStarted: () -> Unit,
    onSignIn: () -> Unit
) {
    var pageIndex by rememberSaveable { mutableIntStateOf(0) }
    val page = pages[pageIndex]
    val isLastPage = pageIndex == pages.lastIndex

    AvenGradientBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AvenWordmarkHorizontal(
                    iconSize = 38.dp,
                    tint = AvenLavender,
                    showTagline = false
                )
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onGetStarted) {
                    Text(text = "Skip", color = AvenLavenderMuted)
                }
            }

            Spacer(Modifier.height(28.dp))
            WelcomeArtwork(accent = page.accent, page = pageIndex)
            Spacer(Modifier.height(28.dp))

            Text(
                text = page.eyebrow.uppercase(),
                style = MaterialTheme.typography.labelLarge,
                color = page.accent,
                letterSpacing = 1.3.sp
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = page.title,
                style = MaterialTheme.typography.headlineLarge,
                color = AvenLavender
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = page.message,
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary
            )

            Spacer(Modifier.height(32.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                pages.indices.forEach { index ->
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .size(if (index == pageIndex) 12.dp else 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(Modifier.fillMaxSize()) {
                            drawCircle(
                                color = if (index == pageIndex) page.accent else AvenLavenderMuted.copy(
                                    alpha = 0.35f
                                )
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            AvenButton(
                text = if (isLastPage) "Enter AVEN" else "Next",
                onClick = {
                    if (isLastPage) onGetStarted() else pageIndex++
                }
            )
            if (pageIndex > 0) {
                TextButton(
                    onClick = { pageIndex-- },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(text = "Back", color = AvenLavenderMuted)
                }
            }
            Spacer(Modifier.height(8.dp))
            TextButton(
                onClick = onSignIn,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = "Already have an account? Sign in", color = MintAccent)
            }
            Text(
                text = "A place to find your people.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun WelcomeArtwork(accent: Color, page: Int) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(250.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                brush = Brush.radialGradient(
                    0f to accent.copy(alpha = 0.32f),
                    0.55f to AvenViolet.copy(alpha = 0.12f),
                    1f to Color.Transparent,
                    center = center,
                    radius = size.minDimension * 0.55f
                ),
                radius = size.minDimension * 0.55f,
                center = center
            )
            drawCircle(
                color = AvenLavender.copy(alpha = 0.18f),
                radius = size.minDimension * 0.33f,
                center = center,
                style = Stroke(width = 1.5f)
            )
            drawCircle(
                color = AvenVioletSoft.copy(alpha = 0.28f),
                radius = size.minDimension * 0.43f,
                center = center,
                style = Stroke(width = 1f)
            )
            repeat(3) { index ->
                val angle = (page * 0.8f + index * 2.1f)
                val radius = size.minDimension * (0.33f + index * 0.05f)
                drawCircle(
                    color = if (index == 1) accent else AvenLavender,
                    radius = if (index == 1) 3.5f else 2f,
                    center = Offset(
                        center.x + kotlin.math.cos(angle) * radius,
                        center.y + kotlin.math.sin(angle) * radius
                    )
                )
            }
        }
        AvenLogoIcon(
            modifier = Modifier.size(118.dp),
            tint = AvenLavender
        )
    }
}
