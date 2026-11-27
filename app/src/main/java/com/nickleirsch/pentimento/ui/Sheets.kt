package com.nickleirsch.pentimento.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nickleirsch.pentimento.data.Alternate
import com.nickleirsch.pentimento.net.Datamuse

/**
 * The tray of undecided lines. Each entry holds every candidate reading of one fragment;
 * tapping one swaps it into the poem, and the others stay here for when the ear changes
 * its mind.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AlternatesSheet(
    alternates: List<Alternate>,
    currentText: String,
    onChoose: (String, Int) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = Space.gutter).heightIn(max = 520.dp)) {
            Text("Alternates", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Candidates held side by side. Nothing is decided until you tap one.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Space.xs, bottom = Space.lg),
            )
            if (alternates.isEmpty()) {
                Text(
                    "Select a word or a phrase in the poem and choose \"Keep both\" to start one.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = Space.huge),
                )
            }
            val lines = currentText.lines()
            LazyColumn {
                items(alternates, key = { it.id }) { alternate ->
                    Column(Modifier.padding(vertical = Space.md)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (alternate.isOrphaned) {
                                    "line since rewritten"
                                } else {
                                    lines.getOrNull(alternate.lineIndex)?.trim()
                                        ?.takeIf { it.isNotBlank() } ?: "line ${alternate.lineIndex + 1}"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontStyle = if (alternate.isOrphaned) FontStyle.Italic else FontStyle.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { onDelete(alternate.id) }) {
                                Icon(
                                    Icons.Outlined.Close,
                                    contentDescription = "Discard this set",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                            alternate.options.forEachIndexed { index, option ->
                                FilterChip(
                                    selected = index == alternate.activeIndex,
                                    onClick = { onChoose(alternate.id, index) },
                                    label = { Text(option) },
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
            Spacer(Modifier.height(Space.lg).navigationBarsPadding())
        }
    }
}

/**
 * The word lookup. Same gesture, several lenses. A poet swapping a line-end word usually
 * cares about the rhyme, not the definition.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WordSheet(
    state: EditorViewModel.WordLookup,
    onLens: (Datamuse.Lens) -> Unit,
    onSwap: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = Space.gutter).heightIn(max = 520.dp)) {
            Text(state.word, style = MaterialTheme.typography.headlineSmall)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(top = Space.md, bottom = Space.md),
                horizontalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                Datamuse.Lens.entries.forEach { lens ->
                    FilterChip(
                        selected = lens == state.lens,
                        onClick = { onLens(lens) },
                        label = { Text(lens.label) },
                    )
                }
            }
            when {
                state.loading -> Row(
                    Modifier.fillMaxWidth().padding(vertical = Space.xxl),
                    horizontalArrangement = Arrangement.Center,
                ) { CircularProgressIndicator() }

                state.result is Datamuse.Result.Found -> {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(Space.sm),
                        modifier = Modifier.padding(bottom = Space.sm),
                    ) {
                        state.result.words.forEach { word ->
                            SuggestionChip(
                                onClick = { onSwap(word.text) },
                                label = {
                                    Text(
                                        if (word.syllables != null) "${word.text} · ${word.syllables}"
                                        else word.text,
                                    )
                                },
                            )
                        }
                    }
                    Text(
                        "Tap to swap it in. \"${state.word}\" is kept alongside it in the alternates " +
                            "tray, so you can put it back with one tap.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                state.result is Datamuse.Result.Offline -> Text(
                    "No connection, so no word list right now. The poem is unaffected.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = Space.xxl),
                )

                else -> Text(
                    "Nothing found for that one.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = Space.xxl),
                )
            }
            Spacer(Modifier.height(Space.lg).navigationBarsPadding())
        }
    }
}
