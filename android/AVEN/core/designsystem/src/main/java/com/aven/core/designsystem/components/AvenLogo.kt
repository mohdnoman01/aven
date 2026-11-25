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
import androidx.compose.ui.graphics.Brush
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

@Composable
fun AvenCommunityIcon(
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier.aspectRatio(1f)
    ) {
        val scale = minOf(size.width / 163f, size.height / 121f)
        val offsetX = (size.width - 163f * scale) / 2f - 178f * scale
        val offsetY = (size.height - 121f * scale) / 2f - 231f * scale

        fun px(value: Float) = offsetX + value * scale
        fun py(value: Float) = offsetY + value * scale

        fun headBrush(x1: Float, y1: Float, x2: Float, y2: Float) = Brush.linearGradient(
            colorStops = arrayOf(
                0f to Color.White,
                0.4f to Color(0xFFF1DFFF),
                1f to Color(0xFFAC69F4)
            ),
            start = Offset(px(x1), py(y1)),
            end = Offset(px(x2), py(y2))
        )

        fun bodyBrush(x1: Float, y1: Float, x2: Float, y2: Float) = Brush.linearGradient(
            colorStops = arrayOf(
                0f to Color(0xFFE5C8FF),
                0.28f to Color(0xFFB778FB),
                0.62f to Color(0xFF7431E1),
                1f to Color(0xFF390AA6)
            ),
            start = Offset(px(x1), py(y1)),
            end = Offset(px(x2), py(y2))
        )

        drawCircle(
            brush = headBrush(206.5f, 263f, 218.2f, 289f),
            radius = 13f * scale,
            center = Offset(px(213f), py(276f))
        )

        val leftBody = Path().apply {
            moveTo(px(178f), py(352f))
            cubicTo(px(183f), py(327f), px(184f), py(307f), px(200f), py(297f))
            cubicTo(px(209f), py(291f), px(220f), py(292f), px(229f), py(301f))
            lineTo(px(221f), py(342f))
            close()
        }
        drawPath(path = leftBody, brush = bodyBrush(193.3f, 293.218f, 216.192f, 349.966f))

        drawCircle(
            brush = headBrush(311.75f, 254f, 323f, 279f),
            radius = 12.5f * scale,
            center = Offset(px(318f), py(266.5f))
        )

        val rightBody = Path().apply {
            moveTo(px(297f), py(293f))
            cubicTo(px(308f), py(277f), px(329f), py(278f), px(341f), py(297f))
            lineTo(px(306f), py(322f))
            close()
        }
        drawPath(path = rightBody, brush = bodyBrush(310.2f, 281.808f, 323.286f, 322.74f))

        drawCircle(
            brush = headBrush(255.25f, 231f, 271f, 266f),
            radius = 17.5f * scale,
            center = Offset(px(264f), py(248.5f))
        )

        val centerBody = Path().apply {
            moveTo(px(218f), py(345f))
            cubicTo(px(222f), py(322f), px(224f), py(297f), px(238f), py(281f))
            cubicTo(px(250f), py(268f), px(269f), py(266f), px(283f), py(274f))
            cubicTo(px(296f), py(282f), px(300f), py(300f), px(306f), py(321f))
            cubicTo(px(280f), py(332f), px(250f), py(340f), px(218f), py(345f))
            close()
        }
        drawPath(path = centerBody, brush = bodyBrush(244.4f, 269.262f, 267.879f, 347.205f))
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
