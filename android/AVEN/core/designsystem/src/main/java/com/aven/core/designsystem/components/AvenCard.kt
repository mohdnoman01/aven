package com.aven.core.designsystem.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.aven.core.designsystem.theme.DarkIndigoSurface
import com.aven.core.designsystem.theme.Dimens

@Composable
fun AvenCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = DarkIndigoSurface
        )
    ) {
        Column(
            modifier = Modifier.padding(Dimens.paddingMedium),
            content = content
        )
    }
}
