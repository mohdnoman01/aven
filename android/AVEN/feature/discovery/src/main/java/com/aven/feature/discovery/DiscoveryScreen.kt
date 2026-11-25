package com.aven.feature.discovery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aven.core.designsystem.components.AvenButton
import com.aven.core.designsystem.components.AvenGlassSurface
import com.aven.core.designsystem.components.AvenGradientBackground
import com.aven.core.designsystem.components.AvenScreenHeader
import com.aven.core.designsystem.components.AvenSectionHeader
import com.aven.core.designsystem.components.AvenTag
import com.aven.core.designsystem.components.AvenTextField
import com.aven.core.designsystem.theme.AvenLavender
import com.aven.core.designsystem.theme.AvenLavenderMuted
import com.aven.core.designsystem.theme.MintAccent
import com.aven.core.designsystem.theme.TextSecondary

private val interests = listOf("Music", "Gaming", "Books", "Fitness", "Art", "Tech")

private data class SuggestedRoom(
    val mark: String,
    val name: String,
    val prompt: String
)

private val suggestedRooms = listOf(
    SuggestedRoom("D", "Design after hours", "Post one screen you are proud of."),
    SuggestedRoom("S", "Sound check", "One track, one line about why it hits."),
    SuggestedRoom("B", "Build log", "What did you ship this week?")
)

@Composable
fun DiscoveryScreen(
    onOpenCommunity: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    val term = query.trim()
    val matches = interests.filter { it.contains(term, ignoreCase = true) }

    AvenGradientBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp)
        ) {
            AvenScreenHeader(
                title = "Discovery",
                subtitle = "Find rooms by what you care about."
            )

            Spacer(Modifier.height(22.dp))
            AvenTextField(
                value = query,
                onValueChange = { query = it },
                label = "Search AVEN",
                placeholder = "Interests and rooms",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
            )

            Spacer(Modifier.height(24.dp))
            AvenSectionHeader(title = "Interests")
            Spacer(Modifier.height(12.dp))
            if (matches.isEmpty()) {
                Text(
                    text = "Nothing here yet. Try another word.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    matches.chunked(3).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            row.forEach { interest ->
                                AvenTag(
                                    text = interest,
                                    selected = query.equals(interest, ignoreCase = true),
                                    onClick = { query = interest }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(28.dp))
            Text(
                text = "SUGGESTED ROOMS",
                style = MaterialTheme.typography.labelLarge,
                color = MintAccent,
                letterSpacing = 1.2.sp
            )
            Spacer(Modifier.height(12.dp))
            suggestedRooms.forEach { room ->
                AvenGlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = room.mark,
                            style = MaterialTheme.typography.titleLarge,
                            color = MintAccent
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = room.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = AvenLavender
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = room.prompt,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            Spacer(Modifier.height(18.dp))
            AvenButton(text = "Open rooms", onClick = onOpenCommunity)
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Start with one room. Leave when it stops feeling good.",
                style = MaterialTheme.typography.bodySmall,
                color = AvenLavenderMuted
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}
