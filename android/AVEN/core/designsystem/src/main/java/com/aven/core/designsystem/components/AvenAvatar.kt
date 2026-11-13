package com.aven.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import com.aven.core.designsystem.theme.Dimens
import com.aven.core.designsystem.theme.MintAccent
import com.aven.core.designsystem.theme.DarkIndigoBackground

@Composable
fun AvenAvatar(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = Dimens.avatarMedium
) {
    val initial = name.firstOrNull()?.uppercase() ?: "A"
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MintAccent),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            color = DarkIndigoBackground
        )
    }
}
