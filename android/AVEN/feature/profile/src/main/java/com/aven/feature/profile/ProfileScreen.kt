package com.aven.feature.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aven.core.designsystem.components.AvenAvatar
import com.aven.core.designsystem.components.AvenButton
import com.aven.core.designsystem.components.AvenGlassSurface
import com.aven.core.designsystem.components.AvenGradientBackground
import com.aven.core.designsystem.components.AvenIconButton
import com.aven.core.designsystem.components.AvenScreenHeader
import com.aven.core.designsystem.components.AvenStatePanel
import com.aven.core.designsystem.icons.AvenIcons
import com.aven.core.designsystem.theme.AvenLavender
import com.aven.core.designsystem.theme.AvenLavenderMuted
import com.aven.core.designsystem.theme.MintAccent
import com.aven.core.designsystem.theme.TextSecondary
import com.aven.core.model.User

@Composable
fun ProfileScreen(
    user: User?,
    onOpenSettings: () -> Unit
) {
    AvenGradientBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp)
        ) {
            AvenScreenHeader(
                title = "Profile",
                subtitle = "Your space, your rules.",
                action = {
                    AvenIconButton(
                        icon = AvenIcons.Settings,
                        contentDescription = "Settings",
                        onClick = onOpenSettings,
                        tint = AvenLavender
                    )
                }
            )

            if (user == null) {
                Spacer(Modifier.height(24.dp))
                AvenStatePanel(
                    eyebrow = "Nothing here yet",
                    title = "Make this space yours.",
                    message = "Your profile will show up here when you sign in."
                )
                return@Column
            }

            Spacer(Modifier.height(32.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AvenAvatar(name = user.username, size = 76.dp)
                Spacer(Modifier.width(18.dp))
                Column {
                    Text(
                        text = user.username,
                        style = MaterialTheme.typography.headlineMedium,
                        color = AvenLavender
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "@${user.username}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AvenLavenderMuted
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "AVEN MEMBER",
                        style = MaterialTheme.typography.labelSmall,
                        color = MintAccent,
                        letterSpacing = 1.sp
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            Text(
                text = "Here for small rooms, real replies and people who show up.",
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary
            )

            Spacer(Modifier.height(24.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                ProfileStat(value = "3", label = "rooms", modifier = Modifier.weight(1f))
                ProfileStat(value = "12", label = "friends", modifier = Modifier.weight(1f))
                ProfileStat(value = "2", label = "moments", modifier = Modifier.weight(1f))
            }

            Spacer(Modifier.height(28.dp))
            AvenButton(text = "Edit profile", onClick = {})

            Spacer(Modifier.height(20.dp))
            AvenGlassSurface(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenSettings)
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = AvenIcons.Settings,
                        contentDescription = null,
                        tint = AvenLavenderMuted
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Settings",
                            style = MaterialTheme.typography.bodyLarge,
                            color = AvenLavender
                        )
                        Text(
                            text = "Privacy, notifications and account",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(
                text = "You control what you share and who sees it.",
                style = MaterialTheme.typography.bodySmall,
                color = AvenLavenderMuted,
                textAlign = TextAlign.Start,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ProfileStat(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            color = AvenLavender
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = AvenLavenderMuted
        )
    }
}
