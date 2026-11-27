package com.nickleirsch.pentimento.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.nickleirsch.pentimento.data.Version
import com.nickleirsch.pentimento.text.Diff
import com.nickleirsch.pentimento.ui.theme.VerseStyle

/**
 * Two drafts read against each other. Kept lines sit plainly on the page; a revised line
 * shows its earlier self above it in faded ink, with only the words that actually moved
 * picked out. No red, no green, no gutters full of plus signs.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompareScreen(
    viewModel: EditorViewModel,
    leftId: String,
    rightId: String,
    onBack: () -> Unit,
) {
    val versions by viewModel.versions.collectAsState()
    var left by remember(leftId) { mutableStateOf(leftId) }
    var right by remember(rightId) { mutableStateOf(rightId) }

    val leftVersion = versions.firstOrNull { it.id == left } ?: versions.firstOrNull()
    val rightVersion = versions.firstOrNull { it.id == right } ?: versions.lastOrNull()

    val changes = remember(leftVersion?.id, rightVersion?.id) {
        Diff.lines(leftVersion?.text.orEmpty(), rightVersion?.text.orEmpty())
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            BackTopBar(title = "What changed", onBack = onBack)
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(Modifier.padding(vertical = Space.sm)) {
                    VersionPicker(
                        label = "from",
                        versions = versions,
                        selectedId = leftVersion?.id,
                        onSelect = { left = it },
                    )
                    VersionPicker(
                        label = "to",
                        versions = versions,
                        selectedId = rightVersion?.id,
                        onSelect = { right = it },
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            val unchanged = changes.all { it is Diff.LineChange.Kept }
            if (unchanged) {
                EmptyState(
                    headline = "Not a word apart",
                    body = "These two drafts read identically.",
                    modifier = Modifier.weight(1f),
                )
                return@Column
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = Space.gutter),
                contentPadding = PaddingValues(top = Space.lg, bottom = Space.huge),
            ) {
                itemsIndexed(changes) { _, change -> ChangeRow(change) }
                item { Spacer(Modifier.height(48.dp)) }
            }
        }
    }
}

@Composable
private fun ChangeRow(change: Diff.LineChange) {
    val faded = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = MaterialTheme.colorScheme.primary
    when (change) {
        is Diff.LineChange.Kept -> Text(
            text = change.text.ifBlank { " " },
            style = VerseStyle,
            color = MaterialTheme.colorScheme.onSurface,
        )

        is Diff.LineChange.Added -> MarkedLine(rule = accent) {
            Text(
                text = change.text.ifBlank { " " },
                style = VerseStyle,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Label("new line", accent)
        }

        is Diff.LineChange.Removed -> MarkedLine(rule = faded) {
            Text(
                text = change.text,
                style = VerseStyle.copy(textDecoration = TextDecoration.LineThrough),
                color = faded,
            )
            Label("cut", faded)
        }

        is Diff.LineChange.Revised -> MarkedLine(rule = accent) {
            Text(
                text = struckOld(change.words, faded),
                style = VerseStyle,
                color = faded,
            )
            Text(
                text = highlightedNew(change.words, accent),
                style = VerseStyle,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

/** The earlier reading, with only the departed words struck through. */
private fun struckOld(words: List<Diff.WordChange>, faded: Color): AnnotatedString =
    buildAnnotatedString {
        words.filter { it.kind != Diff.WordChange.Kind.ADDED }.forEach { word ->
            if (word.kind == Diff.WordChange.Kind.REMOVED) {
                withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough, color = faded)) {
                    append(word.text)
                }
            } else {
                append(word.text)
            }
        }
    }

/** The line as it stands, with the arrivals leaning into the accent. */
private fun highlightedNew(words: List<Diff.WordChange>, accent: Color): AnnotatedString =
    buildAnnotatedString {
        words.filter { it.kind != Diff.WordChange.Kind.REMOVED }.forEach { word ->
            if (word.kind == Diff.WordChange.Kind.ADDED) {
                withStyle(SpanStyle(color = accent, fontStyle = FontStyle.Italic)) {
                    append(word.text)
                }
            } else {
                append(word.text)
            }
        }
    }

/** A hairline in the margin, the way an editor marks a page. */
@Composable
private fun MarkedLine(rule: Color, content: @Composable () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(vertical = 3.dp),
    ) {
        Box(
            Modifier
                .padding(end = 12.dp, top = 4.dp, bottom = 4.dp)
                .width(2.dp)
                .fillMaxHeight()
                .background(rule.copy(alpha = 0.5f), RoundedCornerShape(1.dp)),
        )
        Column(Modifier.weight(1f)) { content() }
    }
}

@Composable
private fun Label(text: String, color: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = color.copy(alpha = 0.8f),
        modifier = Modifier.padding(top = 1.dp),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VersionPicker(
    label: String,
    versions: List<Version>,
    selectedId: String?,
    onSelect: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Space.gutter, vertical = Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(36.dp),
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Space.sm),
        ) {
            versions.forEachIndexed { index, version ->
                FilterChip(
                    selected = version.id == selectedId,
                    onClick = { onSelect(version.id) },
                    label = {
                        Text(version.name ?: "${index + 1}", maxLines = 1)
                    },
                )
            }
        }
    }
}
