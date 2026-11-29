package com.aven.core.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.aven.core.designsystem.components.AvenLoader

@Composable
fun LoadingView(
    modifier: Modifier = Modifier
) {
    AvenLoader(modifier = modifier)
}
