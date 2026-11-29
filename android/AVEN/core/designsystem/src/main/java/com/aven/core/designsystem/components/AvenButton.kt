package com.aven.core.designsystem.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.aven.core.designsystem.theme.Dimens
import com.aven.core.designsystem.theme.DarkIndigoBackground
import com.aven.core.designsystem.theme.MintAccent

@Composable
fun AvenButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(Dimens.buttonHeight),
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = MintAccent,
            contentColor = DarkIndigoBackground,
            disabledContainerColor = MintAccent.copy(alpha = 0.24f),
            disabledContentColor = DarkIndigoBackground.copy(alpha = 0.55f)
        )
    ) {
        Text(text = text)
    }
}
