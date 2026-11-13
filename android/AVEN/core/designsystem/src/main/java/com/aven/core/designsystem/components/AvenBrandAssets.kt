package com.aven.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * AVEN Brand Colors matching the master reference image.
 */
object AvenBrandColors {
    val DarkBackground = Color(0xFF0D0B18)
    val DarkCardBackground = Color(0xFF160D2A)
    val DarkAppIconBackgroundStart = Color(0xFF2E124D)
    val DarkAppIconBackgroundEnd = Color(0xFF0F071D)

    val GradientPurpleStart = Color(0xFFE9D5FF)
    val GradientPurpleMid = Color(0xFFA855F7)
    val GradientPurpleEnd = Color(0xFF6B21A8)

    val SingleColorWhite = Color(0xFFFFFFFF)
    val SingleColorPurple = Color(0xFFC084FC)
}

/**
 * 1. MONOCHROME / SINGLE-COLOR LOGO
 * Faithful vector path drawing of the AVEN logo (A-arch, 3 human figures, orbit swoosh, and 4-point star).
 */
@Composable
fun AvenMonochromeLogo(
    modifier: Modifier = Modifier,
    tint: Color = AvenBrandColors.SingleColorWhite
) {
    Canvas(
        modifier = modifier.aspectRatio(1f)
    ) {
        drawAvenLogoGeometry(tintBrush = Brush.linearGradient(listOf(tint, tint)))
    }
}

/**
 * 2. PRIMARY LOGO (GRADIENT)
 * Multi-stop purple gradient logo matching the master reference image.
 */
@Composable
fun AvenPrimaryLogo(
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier.aspectRatio(1f)
    ) {
        val gradient = Brush.linearGradient(
            colors = listOf(
                AvenBrandColors.GradientPurpleStart,
                AvenBrandColors.GradientPurpleMid,
                AvenBrandColors.GradientPurpleEnd
            ),
            start = Offset(0f, 0f),
            end = Offset(size.width, size.height)
        )
        drawAvenLogoGeometry(tintBrush = gradient)
    }
}

/**
 * 3. TRANSPARENT LOGO
 * Reusable transparent-background logo mark for overlays.
 */
@Composable
fun AvenTransparentLogo(
    modifier: Modifier = Modifier,
    tint: Color = Color.White
) {
    AvenMonochromeLogo(
        modifier = modifier,
        tint = tint
    )
}

/**
 * 4. DARK APP ICON COMPONENT
 * Represents the Dark App Icon variant shown on the right side of the reference.
 */
@Composable
fun AvenDarkAppIcon(
    modifier: Modifier = Modifier,
    size: Dp = 96.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.22f))
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        AvenBrandColors.DarkAppIconBackgroundStart,
                        AvenBrandColors.DarkAppIconBackgroundEnd
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        AvenPrimaryLogo(
            modifier = Modifier
                .size(size * 0.65f)
        )
    }
}

/**
 * 5. HORIZONTAL AVEN WORDMARK
 * Logo mark + "A V E N" stylized typography + Tagline "A Place to Find Your People".
 */
@Composable
fun AvenHorizontalWordmark(
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
    iconSize: Dp = 56.dp,
    showTagline: Boolean = true,
    taglineText: String = "A Place to Find Your People"
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        AvenMonochromeLogo(
            modifier = Modifier.size(iconSize),
            tint = tint
        )

        Spacer(modifier = Modifier.width(14.dp))

        Column(
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = "A  V  E  N",
                color = tint,
                fontSize = (iconSize.value * 0.44f).sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.SansSerif,
                letterSpacing = 5.sp
            )

            if (showTagline) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "—  ${taglineText.uppercase()}  —",
                    color = tint.copy(alpha = 0.75f),
                    fontSize = (iconSize.value * 0.14f).sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.4.sp
                )
            }
        }
    }
}

/**
 * Internal helper to draw the exact geometry of AVEN Logo.
 */
private fun DrawScope.drawAvenLogoGeometry(tintBrush: Brush) {
    val w = size.width
    val h = size.height

    val scaleX = w / 100f
    val scaleY = h / 100f

    fun x(valX: Float) = valX * scaleX
    fun y(valY: Float) = valY * scaleY

    // 1. Outer 'A' Arch Path
    val archPath = Path().apply {
        fillType = PathFillType.EvenOdd

        moveTo(x(18f), y(85f))
        cubicTo(x(28f), y(55f), x(38f), y(24f), x(50f), y(15f))
        cubicTo(x(62f), y(24f), x(72f), y(55f), x(82f), y(85f))
        lineTo(x(68f), y(85f))
        cubicTo(x(60f), y(62f), x(54f), y(38f), x(50f), y(30f))
        cubicTo(x(46f), y(38f), x(40f), y(62f), x(32f), y(85f))
        close()
    }
    drawPath(path = archPath, brush = tintBrush)

    // 2. Three Human Figures
    // Center Person Head
    drawCircle(
        brush = tintBrush,
        radius = x(6.5f),
        center = Offset(x(50f), y(38f))
    )
    val centerBodyPath = Path().apply {
        moveTo(x(42f), y(78f))
        cubicTo(x(42f), y(52f), x(58f), y(52f), x(58f), y(78f))
        close()
    }
    drawPath(path = centerBodyPath, brush = tintBrush)

    // Left Person Head
    drawCircle(
        brush = tintBrush,
        radius = x(5f),
        center = Offset(x(36f), y(46f))
    )
    val leftBodyPath = Path().apply {
        moveTo(x(29f), y(78f))
        cubicTo(x(29f), y(58f), x(43f), y(58f), x(43f), y(78f))
        close()
    }
    drawPath(path = leftBodyPath, brush = tintBrush)

    // Right Person Head
    drawCircle(
        brush = tintBrush,
        radius = x(5f),
        center = Offset(x(64f), y(46f))
    )
    val rightBodyPath = Path().apply {
        moveTo(x(57f), y(78f))
        cubicTo(x(57f), y(58f), x(71f), y(58f), x(71f), y(78f))
        close()
    }
    drawPath(path = rightBodyPath, brush = tintBrush)

    // 3. Orbit Swoosh Arc
    val swooshPath = Path().apply {
        moveTo(x(10f), y(66f))
        cubicTo(x(15f), y(82f), x(40f), y(74f), x(88f), y(36f))
        cubicTo(x(92f), y(32f), x(82f), y(38f), x(38f), y(64f))
        cubicTo(x(20f), y(74f), x(12f), y(70f), x(10f), y(66f))
        close()
    }
    drawPath(path = swooshPath, brush = tintBrush)

    // 4. Four-point Spark Star
    val sparkCenterX = x(90f)
    val sparkCenterY = y(25f)
    val sparkRadius = x(7f)

    val sparkPath = Path().apply {
        moveTo(sparkCenterX, sparkCenterY - sparkRadius)
        quadraticBezierTo(sparkCenterX, sparkCenterY, sparkCenterX + sparkRadius, sparkCenterY)
        quadraticBezierTo(sparkCenterX, sparkCenterY, sparkCenterX, sparkCenterY + sparkRadius)
        quadraticBezierTo(sparkCenterX, sparkCenterY, sparkCenterX - sparkRadius, sparkCenterY)
        quadraticBezierTo(sparkCenterX, sparkCenterY, sparkCenterX, sparkCenterY - sparkRadius)
        close()
    }
    drawPath(path = sparkPath, brush = tintBrush)
}
