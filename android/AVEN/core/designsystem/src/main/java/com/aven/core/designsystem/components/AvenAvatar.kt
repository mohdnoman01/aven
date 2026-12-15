package com.aven.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import coil.compose.rememberAsyncImagePainter
import com.aven.core.designsystem.theme.AvenLavender
import com.aven.core.designsystem.theme.AvenViolet
import com.aven.core.designsystem.theme.AvenVioletSoft
import com.aven.core.designsystem.theme.Dimens

@Composable
fun AvenAvatar(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = Dimens.avatarMedium,
    avatarUrl: String? = null
) {
    val initial = name.firstOrNull()?.uppercase() ?: "A"
    val painter = rememberAsyncImagePainter(model = avatarUrl)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(AvenVioletSoft, AvenViolet))),
        contentAlignment = Alignment.Center
    ) {
        if (!avatarUrl.isNullOrBlank()) {
            Image(
                painter = painter,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = initial,
                color = AvenLavender,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.38f).sp
            )
        }
    }
}
