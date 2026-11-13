package com.aven.core.designsystem.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Single-color / Monochrome AVEN Logo Icon.
 * Rendered using Canvas paths to ensure crisp rendering at any size.
 */
@Composable
fun AvenLogoIcon(
    modifier: Modifier = Modifier,
    tint: Color = Color.White
) {
    Canvas(
        modifier = modifier
            .aspectRatio(1f)
    ) {
        val w = size.width
        val h = size.height

        val scaleX = w / 100f
        val scaleY = h / 100f

        fun x(valX: Float) = valX * scaleX
        fun y(valY: Float) = valY * scaleY

        // 1. Outer 'A' Arch Path
        val archPath = Path().apply {
            fillType = PathFillType.EvenOdd

            // Outer Arch
            moveTo(x(18f), y(85f))
            cubicTo(x(28f), y(55f), x(38f), y(24f), x(50f), y(15f))
            cubicTo(x(62f), y(24f), x(72f), y(55f), x(82f), y(85f))
            lineTo(x(68f), y(85f))
            cubicTo(x(60f), y(62f), x(54f), y(38f), x(50f), y(30f))
            cubicTo(x(46f), y(38f), x(40f), y(62f), x(32f), y(85f))
            close()
        }
        drawPath(path = archPath, color = tint)

        // 2. Three People Silhouettes (Single Color)
        // Center Person
        drawCircle(
            color = tint,
            radius = x(6.5f),
            center = Offset(x(50f), y(38f))
        )
        val centerBodyPath = Path().apply {
            moveTo(x(42f), y(78f))
            cubicTo(x(42f), y(52f), x(58f), y(52f), x(58f), y(78f))
            close()
        }
        drawPath(path = centerBodyPath, color = tint)

        // Left Person
        drawCircle(
            color = tint,
            radius = x(5f),
            center = Offset(x(36f), y(46f))
        )
        val leftBodyPath = Path().apply {
            moveTo(x(29f), y(78f))
            cubicTo(x(29f), y(58f), x(43f), y(58f), x(43f), y(78f))
            close()
        }
        drawPath(path = leftBodyPath, color = tint)

        // Right Person
        drawCircle(
            color = tint,
            radius = x(5f),
            center = Offset(x(64f), y(46f))
        )
        val rightBodyPath = Path().apply {
            moveTo(x(57f), y(78f))
            cubicTo(x(57f), y(58f), x(71f), y(58f), x(71f), y(78f))
            close()
        }
        drawPath(path = rightBodyPath, color = tint)

        // 3. Orbit Swoosh Arc
        val swooshPath = Path().apply {
            moveTo(x(10f), y(66f))
            cubicTo(x(15f), y(82f), x(40f), y(74f), x(88f), y(36f))
            cubicTo(x(92f), y(32f), x(82f), y(38f), x(38f), y(64f))
            cubicTo(x(20f), y(74f), x(12f), y(70f), x(10f), y(66f))
            close()
        }
        drawPath(path = swooshPath, color = tint)

        // 4. Spark Star (4-Pointed Star at top-right of Swoosh)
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
        drawPath(path = sparkPath, color = tint)
    }
}

/**
 * Wordmark (Horizontal) section component:
 * Logo Icon + "A V E N" title + Tagline "A PLACE TO FIND YOUR PEOPLE"
 */
@Composable
fun AvenWordmarkHorizontal(
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
    iconSize: Dp = 64.dp,
    showTagline: Boolean = true
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        AvenLogoIcon(
            modifier = Modifier.size(iconSize),
            tint = tint
        )

        Spacer(modifier = Modifier.width(16.dp))

        Column(
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = "A  V  E  N",
                color = tint,
                fontSize = (iconSize.value * 0.42f).sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.SansSerif,
                letterSpacing = 4.sp
            )

            if (showTagline) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "—  A PLACE TO FIND YOUR PEOPLE  —",
                    color = tint.copy(alpha = 0.75f),
                    fontSize = (iconSize.value * 0.14f).sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.5.sp
                )
            }
        }
    }
}
