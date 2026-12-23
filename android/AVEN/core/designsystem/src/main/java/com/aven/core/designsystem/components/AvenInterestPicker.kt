package com.aven.core.designsystem.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aven.core.designsystem.theme.AvenLavenderMuted
import com.aven.core.designsystem.theme.MintAccent

data class InterestOption(
    val id: String,
    val label: String,
    val categoryId: String,
    val categoryLabel: String
)

/**
 * Searchable, grouped interest picker. [selected] holds up to [maxSelected]
 * ids; tapping toggles. Rendering is lazy so large catalogs stay smooth.
 */
@Composable
fun AvenInterestPicker(
    options: List<InterestOption>,
    selected: List<String>,
    maxSelected: Int,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }

    Column(modifier = modifier) {
        AvenTextField(
            value = query,
            onValueChange = { query = it },
            label = "Search interests",
            placeholder = "Type to search"
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "${selected.size}/$maxSelected chosen",
            style = MaterialTheme.typography.bodySmall,
            color = AvenLavenderMuted
        )
        Spacer(Modifier.height(12.dp))

        val term = query.trim().lowercase()
        val filtered = if (term.isEmpty()) options else options.filter {
            it.label.lowercase().contains(term) || it.id.contains(term)
        }
        val grouped = filtered.groupBy { it.categoryId to it.categoryLabel }
            .entries.sortedBy { it.key.second }

        if (filtered.isEmpty()) {
            Text(
                text = "No interests match your search.",
                style = MaterialTheme.typography.bodyMedium,
                color = AvenLavenderMuted
            )
            return@Column
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth().height(320.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            grouped.forEach { (category, itemsInCategory) ->
                item(key = "cat-${category.first}") {
                    Text(
                        text = category.second.uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MintAccent,
                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                    )
                }
                items(itemsInCategory, key = { it.id }) { option ->
                    val isSelected = option.id in selected
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (!isSelected || selected.size > 1) {
                                    onToggle(option.id)
                                }
                            }
                            .padding(vertical = 6.dp, horizontal = 4.dp)
                    ) {
                        Text(
                            text = if (isSelected) "●" else "○",
                            color = if (isSelected) MintAccent else AvenLavenderMuted,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Spacer(Modifier.padding(horizontal = 4.dp))
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                        if (isSelected) {
                            TextButton(onClick = { onToggle(option.id) }) {
                                Text("Remove", color = AvenLavenderMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}
