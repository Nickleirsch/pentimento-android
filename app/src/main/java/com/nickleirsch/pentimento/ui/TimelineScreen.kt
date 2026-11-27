package com.nickleirsch.pentimento.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import com.nickleirsch.pentimento.data.Version
import com.nickleirsch.pentimento.ui.theme.VerseStyle
import kotlin.math.roundToInt

/**
 * The poem's whole life on one axis. Dragging the scrubber moves through drafts;
 * save-points are the notches you can feel.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimelineScreen(
    viewModel: EditorViewModel,
    onBack: () -> Unit,
    onCompare: (String, String) -> Unit,
) {
    val versions by viewModel.versions.collectAsState()
    var position by remember { mutableFloatStateOf(0f) }
    var renaming by remember { mutableStateOf<Version?>(null) }
    var confirmRestore by remember { mutableStateOf<Version?>(null) }

    // Land on the newest draft whenever the list grows.
    LaunchedEffect(versions.size) {
        position = (versions.size - 1).coerceAtLeast(0).toFloat()
    }

    val index = position.roundToInt().coerceIn(0, (versions.size - 1).coerceAtLeast(0))
    val current = versions.getOrNull(index)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            BackTopBar(
                title = "History",
                subtitle = if (versions.isEmpty()) null else draftsLabel(versions.size),
                onBack = onBack,
            )
        },
    ) { padding ->
        if (versions.isEmpty()) {
            EmptyState(
                headline = "No drafts saved yet",
                body = "Every draft you save lands here, and stays. Nothing arrives on its own.",
                modifier = Modifier.padding(padding),
            )
            return@Scaffold
        }

        Column(Modifier.fillMaxSize().padding(padding)) {
          PaperCard(modifier = Modifier.padding(horizontal = Space.gutter, vertical = Space.sm)) {
            Column(Modifier.padding(horizontal = Space.lg, vertical = Space.md)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = current?.name ?: "Draft ${index + 1} of ${versions.size}",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = current?.let { exactTime(it.createdAt) }.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (current != null) {
                        IconButton(onClick = { renaming = current }) {
                            Icon(
                                Icons.Outlined.Bookmark,
                                contentDescription = "Name this draft",
                                tint = if (current.isSavePoint) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Slider(
                    value = position,
                    onValueChange = { position = it },
                    valueRange = 0f..(versions.size - 1).coerceAtLeast(0).toFloat(),
                    steps = (versions.size - 2).coerceAtLeast(0),
                    colors = SliderDefaults.colors(
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                SavePointRail(
                    versions = versions,
                    selected = index,
                    onSelect = { position = it.toFloat() },
                )

                current?.note?.takeIf { it.isNotBlank() }?.let { note ->
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodyMedium,
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Space.sm),
                    )
                }
            }
          }

            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = Space.gutter, vertical = Space.lg)
                    .verticalScroll(rememberScrollState()),
            ) {
                Column {
                    current?.title?.takeIf { it.isNotBlank() }?.let { title ->
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier.padding(bottom = 10.dp),
                        )
                    }
                    Text(
                        text = current?.text.orEmpty(),
                        style = VerseStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(40.dp))
                }
            }

            Row(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = Space.gutter, vertical = Space.md),
                horizontalArrangement = Arrangement.spacedBy(Space.md),
            ) {
                OutlinedButton(
                    onClick = {
                        val previous = versions.getOrNull(index - 1) ?: versions.first()
                        val chosen = current ?: return@OutlinedButton
                        onCompare(previous.id, chosen.id)
                    },
                    enabled = versions.size > 1,
                    modifier = Modifier.weight(1f),
                ) { Text("Compare") }
                Button(
                    onClick = { confirmRestore = current },
                    enabled = current != null,
                    modifier = Modifier.weight(1f),
                ) { Text("Bring back") }
            }
        }
    }

    renaming?.let { version ->
        RenameDialog(
            version = version,
            onDismiss = { renaming = null },
            onConfirm = { name, note ->
                viewModel.renameVersion(version.id, name, note)
                renaming = null
            },
        )
    }

    confirmRestore?.let { version ->
        AlertDialog(
            onDismissRequest = { confirmRestore = null },
            title = { Text("Bring this draft back?") },
            text = {
                Text(
                    "It becomes the working draft. What's on the page right now is kept in the " +
                        "history first, so nothing is traded away.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.restore(version.id)
                    confirmRestore = null
                    onBack()
                }) { Text("Bring it back") }
            },
            dismissButton = { TextButton(onClick = { confirmRestore = null }) { Text("Cancel") } },
        )
    }
}

private fun draftsLabel(count: Int) = if (count == 1) "1 draft" else "$count drafts"

/** Named drafts, in order, as tappable stops along the scrubber. */
@Composable
private fun SavePointRail(versions: List<Version>, selected: Int, onSelect: (Int) -> Unit) {
    val named = versions.withIndex().filter { it.value.isSavePoint }
    if (named.isEmpty()) return
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        named.forEach { (index, version) ->
            val active = index == selected
            Box(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable { onSelect(index) }
                    .background(
                        color = if (active) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant,
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = version.name.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun RenameDialog(
    version: Version,
    onDismiss: () -> Unit,
    onConfirm: (String?, String?) -> Unit,
) {
    var name by remember { mutableStateOf(version.name.orEmpty()) }
    var note by remember { mutableStateOf(version.note.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (version.isSavePoint) "Rename this draft" else "Name this draft") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text("before I changed the ending") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Why (optional)") },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name.ifBlank { null }, note.ifBlank { null }) }) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
