package com.aven.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.aven.core.designsystem.components.AvenGlassSurface
import com.aven.core.designsystem.components.AvenGradientBackground
import com.aven.core.designsystem.components.AvenScreenHeader
import com.aven.core.designsystem.icons.AvenIcons
import com.aven.core.designsystem.theme.AvenLavender
import com.aven.core.designsystem.theme.AvenViolet
import com.aven.core.designsystem.theme.MintAccent
import com.aven.core.designsystem.theme.TextSecondary

@Composable
fun NotificationsScreen(
    onBack: () -> Unit,
    viewModel: NotificationsViewModel = hiltViewModel()
) {
    val state = viewModel.uiState
    AvenGradientBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp)
        ) {
            AvenScreenHeader(
                title = "Notifications",
                subtitle = "Only what needs you.",
                onBack = onBack
            )
            Spacer(Modifier.height(24.dp))
            when {
                state.isLoading -> Text("Loading...", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                state.items.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .background(AvenViolet.copy(alpha = 0.22f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AvenIcons.Notifications,
                            contentDescription = null,
                            tint = AvenLavender,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(Modifier.height(20.dp))
                    Text(
                        text = "You're all caught up.",
                        style = MaterialTheme.typography.headlineMedium,
                        color = AvenLavender
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Friend and follow requests will show here - without the noise.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
                else -> state.items.forEach { item ->
                    AvenGlassSurface(modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, color = AvenLavender, style = MaterialTheme.typography.titleMedium)
                                Text(item.subtitle, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                            }
                            TextButton(onClick = { viewModel.accept(item) }) { Text("Accept", color = MintAccent) }
                            TextButton(onClick = { viewModel.decline(item) }) { Text("Decline", color = TextSecondary) }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
}
