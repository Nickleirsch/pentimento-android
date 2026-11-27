package com.nickleirsch.pentimento.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nickleirsch.pentimento.data.CutLine
import com.nickleirsch.pentimento.ui.theme.VerseStyle
import kotlinx.coroutines.launch

/**
 * Lines that were cut but not lost. Poets hoard good lines that don't fit yet. This is
 * where they wait, and it's what makes deleting one feel survivable.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GraveyardScreen(
    viewModel: EditorViewModel,
    onBack: () -> Unit,
) {
    val cutLines by viewModel.cutLines.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            BackTopBar(
                title = "Cut lines",
                subtitle = if (cutLines.isEmpty()) null else waitingLabel(cutLines.size),
                onBack = onBack,
            )
        },
    ) { padding ->
        if (cutLines.isEmpty()) {
            EmptyState(
                headline = "Nothing has been cut yet",
                body = "Lines you delete land here on their own. You can always take one back.",
                modifier = Modifier.padding(padding),
            )
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(
                start = Space.gutter,
                end = Space.gutter,
                top = Space.sm,
                bottom = Space.huge,
            ),
            verticalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            items(cutLines, key = { it.id }) { line ->
                CutLineCard(
                    line = line,
                    onRestore = {
                        viewModel.resurrect(line)
                        scope.launch { snackbar.showSnackbar("Added to the end of the poem") }
                    },
                    onForget = { viewModel.forget(line) },
                )
            }
        }
    }
}

private fun waitingLabel(count: Int) = if (count == 1) "1 line waiting" else "$count lines waiting"

@Composable
private fun CutLineCard(line: CutLine, onRestore: () -> Unit, onForget: () -> Unit) {
    PaperCard {
        Column(Modifier.padding(start = Space.lg, end = Space.sm, top = Space.lg, bottom = Space.xs)) {
            Text(
                text = line.text,
                style = VerseStyle,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(end = Space.sm),
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = Space.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "cut ${relativeTime(line.cutAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onRestore, modifier = Modifier.size(40.dp)) {
                    Icon(
                        Icons.AutoMirrored.Outlined.Undo,
                        contentDescription = "Put this line back",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = onForget, modifier = Modifier.size(40.dp)) {
                    Icon(
                        Icons.Outlined.DeleteForever,
                        contentDescription = "Forget this line for good",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
