package com.aven.core.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aven.core.designsystem.theme.AvenBorder
import com.aven.core.designsystem.theme.AvenLavender
import com.aven.core.designsystem.theme.AvenSurface
import com.aven.core.designsystem.theme.AvenViolet

@Composable
fun AvenTag(
    text: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val shape = CircleShape
    val color = if (selected) AvenViolet.copy(alpha = 0.34f) else AvenSurface
    val border = BorderStroke(1.dp, if (selected) AvenViolet else AvenBorder)
    val content: @Composable () -> Unit = {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) AvenLavender else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = color,
            border = border
        ) {
            content()
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = color,
            border = border
        ) {
            content()
        }
    }
}
