package com.nickleirsch.pentimento.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nickleirsch.pentimento.speech.Reader
import com.nickleirsch.pentimento.ui.theme.VerseStyle
import kotlin.math.roundToInt

/**
 * Hearing it is where the sound problems actually show up. The line being spoken lifts off
 * the page, and tapping any line starts the reading from there.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReadAloudScreen(
    viewModel: EditorViewModel,
    onBack: () -> Unit,
) {
    val draft by viewModel.draft.collectAsState()
    val context = LocalContext.current
    val reader = remember { Reader(context) }

    val speaking by reader.isSpeaking.collectAsState()
    val ready by reader.isReady.collectAsState()
    val currentLine by reader.currentLine.collectAsState()
    var rate by remember { mutableFloatStateOf(0.9f) }

    val lines = remember(draft.text) { draft.text.lines() }
    val listState = rememberLazyListState()

    DisposableEffect(Unit) {
        onDispose { reader.shutdown() }
    }

    LaunchedEffect(currentLine) {
        if (currentLine >= 0) listState.animateScrollToItem(currentLine.coerceAtMost(lines.lastIndex.coerceAtLeast(0)))
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            BackTopBar(
                title = draft.title.ifBlank { "Read aloud" },
                subtitle = "read aloud",
                onBack = { reader.stop(); onBack() },
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Column(
                        Modifier
                            .navigationBarsPadding()
                            .padding(horizontal = Space.gutter, vertical = Space.md),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "pace",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Slider(
                                value = rate,
                                onValueChange = { rate = it },
                                valueRange = 0.5f..1.5f,
                                // Slider defaults paint the inactive track with
                                // secondaryContainer, the moss green, against a rust
                                // thumb. Match the history scrubber instead.
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary,
                                    inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant,
                                ),
                                modifier = Modifier.weight(1f).padding(horizontal = Space.md),
                            )
                            Text(
                                text = "${(rate * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(
                            Modifier.fillMaxWidth().padding(top = Space.sm),
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            // The one control you reach for while listening, so it gets
                            // room rather than the default 40dp icon-button target.
                            FilledIconButton(
                                onClick = {
                                    if (speaking) reader.stop() else reader.speak(lines, 0, rate)
                                },
                                enabled = ready && lines.any { it.isNotBlank() },
                                modifier = Modifier.size(60.dp),
                            ) {
                                Icon(
                                    if (speaking) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                                    contentDescription = if (speaking) "Stop" else "Read the poem aloud",
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }
                        if (!ready) {
                            Text(
                                text = "Waiting for the voice engine…",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(top = Space.sm),
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = Space.gutter),
        ) {
            itemsIndexed(lines) { index, line ->
                SpokenLine(
                    text = line,
                    active = index == currentLine,
                    onClick = { reader.speak(lines, index, rate) },
                )
            }
            item { Spacer(Modifier.height(60.dp)) }
        }
    }
}

@Composable
private fun SpokenLine(text: String, active: Boolean, onClick: () -> Unit) {
    val background by animateColorAsState(
        targetValue = if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        label = "spoken-line",
    )
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(background)
            .clickable(onClick = onClick)
            .padding(horizontal = Space.md, vertical = Space.xs),
    ) {
        Text(
            text = text.ifBlank { " " },
            style = VerseStyle,
            color = if (active) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurface,
        )
    }
}
