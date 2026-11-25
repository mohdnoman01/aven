package com.aven.core.designsystem.components

import android.app.Activity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import com.aven.core.designsystem.theme.AvenNight
import com.aven.core.designsystem.theme.AvenViolet
import com.aven.core.designsystem.theme.AvenVioletDeep
import com.aven.core.designsystem.theme.AvenVoid

@Composable
fun AvenGradientBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val view = LocalView.current

    DisposableEffect(Unit) {
        val window = (view.context as? Activity)?.window
        val previousColor = window?.statusBarColor
        window?.statusBarColor = AvenVoid.toArgb()
        onDispose {
            if (window != null && previousColor != null) {
                window.statusBarColor = previousColor
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to AvenVoid,
                    0.55f to AvenNight,
                    1f to AvenVioletDeep
                )
            )
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    0f to AvenViolet.copy(alpha = 0.22f),
                    0.55f to AvenViolet.copy(alpha = 0.07f),
                    1f to Color.Transparent,
                    center = Offset(size.width * 0.5f, size.height * 0.22f),
                    radius = size.width * 0.85f
                ),
                radius = size.width * 0.85f,
                center = Offset(size.width * 0.5f, size.height * 0.22f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    0f to AvenVioletDeep,
                    0.6f to AvenViolet.copy(alpha = 0.08f),
                    1f to Color.Transparent,
                    center = Offset(size.width, size.height),
                    radius = size.width * 0.9f
                ),
                radius = size.width * 0.9f,
                center = Offset(size.width, size.height)
            )
        }
        content()
    }
}
