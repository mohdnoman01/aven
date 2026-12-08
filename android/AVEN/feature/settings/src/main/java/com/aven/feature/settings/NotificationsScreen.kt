package com.aven.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aven.core.designsystem.components.AvenGradientBackground
import com.aven.core.designsystem.components.AvenScreenHeader
import com.aven.core.designsystem.icons.AvenIcons
import com.aven.core.designsystem.theme.AvenLavender
import com.aven.core.designsystem.theme.AvenViolet
import com.aven.core.designsystem.theme.TextSecondary

@Composable
fun NotificationsScreen(onBack: () -> Unit) {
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
            Spacer(Modifier.height(96.dp))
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
                text = "Replies, room invites and mentions will show here - without the noise.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }
    }
}
