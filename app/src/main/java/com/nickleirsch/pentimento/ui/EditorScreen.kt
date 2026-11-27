package com.nickleirsch.pentimento.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.nickleirsch.pentimento.data.CutLine
import com.nickleirsch.pentimento.data.Poem
import com.nickleirsch.pentimento.data.Version
import com.nickleirsch.pentimento.export.Exporter
import com.nickleirsch.pentimento.net.Datamuse
import com.nickleirsch.pentimento.text.Sound
import com.nickleirsch.pentimento.ui.theme.VerseStyle
import com.nickleirsch.pentimento.ui.theme.soundInk
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    viewModel: EditorViewModel,
    onBack: () -> Unit,
    onTimeline: () -> Unit,
    onGraveyard: () -> Unit,
    onRead: () -> Unit,
) {
    val draft by viewModel.draft.collectAsState()
    val status by viewModel.status.collectAsState()
    val dirty by viewModel.isDirty.collectAsState()
    val alternates by viewModel.alternates.collectAsState()
    val versions by viewModel.versions.collectAsState()
    val cutLines by viewModel.cutLines.collectAsState()
    val lookup by viewModel.wordLookup.collectAsState()
    val textures by viewModel.textures.collectAsState()

    var field by remember { mutableStateOf(TextFieldValue(draft.text)) }
    var showSavePoint by remember { mutableStateOf(false) }
    var showAlternates by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf(false) }
    var showSound by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }

    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val ink = soundInk

    val analysis = remember(draft.text, textures) { Sound.analyze(draft.text, textures) }

    // Adopt text that arrived from somewhere else, such as a restore, a resurrected line, a word
    // swap, without stamping on the cursor when the change came from this field.
    LaunchedEffect(draft.text) {
        if (draft.text != field.text) {
            val caret = field.selection.start.coerceAtMost(draft.text.length)
            field = TextFieldValue(draft.text, TextRange(caret))
        }
    }

    // Leaving keeps the working text, but it does not make a version. That's the poet's call.
    DisposableEffect(Unit) {
        onDispose { viewModel.keepDraft() }
    }

    LaunchedEffect(status) {
        when (val current = status) {
            is EditorViewModel.SaveStatus.Marked ->
                snackbar.showSnackbar("Saved as \"${current.name}\"")
            EditorViewModel.SaveStatus.Saved ->
                snackbar.showSnackbar("Draft saved")
            EditorViewModel.SaveStatus.Orphaned ->
                snackbar.showSnackbar("That line has moved on; the alternate is kept in the tray")
            else -> Unit
        }
    }

    val leave = {
        if (dirty) confirmLeave = true else { viewModel.keepDraft(); onBack() }
    }
    BackHandler(enabled = dirty) { confirmLeave = true }

    var pendingExport by remember { mutableStateOf<Exporter.Format?>(null) }
    val createText = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri -> writeExport(context, uri, pendingExport, viewModel.poem.value, versions, cutLines, draft) }
    val createPdf = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri -> writeExport(context, uri, pendingExport, viewModel.poem.value, versions, cutLines, draft) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { SaveState(dirty = dirty) },
                navigationIcon = {
                    IconButton(onClick = leave) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back to the library")
                    }
                },
                actions = {
                    IconButton(onClick = { showSavePoint = true }, enabled = draft.text.isNotBlank()) {
                        Icon(Icons.Outlined.Bookmark, contentDescription = "Save with a name")
                    }
                    IconButton(onClick = { showExport = true }) {
                        Icon(Icons.Outlined.IosShare, contentDescription = "Export")
                    }
                    // Only offers itself when there is something to save; a permanently
                    // lit Save button trains you to ignore it.
                    AnimatedVisibility(
                        visible = dirty,
                        enter = fadeIn() + scaleIn(initialScale = 0.9f),
                        exit = fadeOut() + scaleOut(targetScale = 0.9f),
                    ) {
                        FilledTonalButton(
                            onClick = { viewModel.save() },
                            // Tonal defaults to secondaryContainer, which is the moss
                            // green, a jarring note in an otherwise rust palette.
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                            contentPadding = PaddingValues(horizontal = Space.lg, vertical = Space.sm),
                            modifier = Modifier.padding(end = Space.sm),
                        ) { Text("Save") }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        bottomBar = {
            EditorToolbar(
                alternateCount = alternates.size,
                cutLineCount = cutLines.size,
                soundOn = showSound,
                onTimeline = { viewModel.keepDraft(); onTimeline() },
                onGraveyard = { viewModel.keepDraft(); onGraveyard() },
                onRead = { viewModel.keepDraft(); onRead() },
                onAlternates = { showAlternates = true },
                onSound = {
                    showSound = !showSound
                    if (!showSound) viewModel.clearTextures()
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Space.gutter),
        ) {
            BasicTextField(
                value = draft.title,
                onValueChange = viewModel::onTitleChanged,
                textStyle = MaterialTheme.typography.displaySmall.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                singleLine = true,
                decorationBox = { inner ->
                    if (draft.title.isEmpty()) {
                        Text(
                            "Untitled",
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.outline,
                        )
                    }
                    inner()
                },
                modifier = Modifier.fillMaxWidth().padding(top = Space.xs, bottom = Space.lg),
            )

            if (showSound) {
                SoundBar(
                    active = textures,
                    analysis = analysis,
                    onToggle = viewModel::toggleTexture,
                )
            }

            SelectionActions(
                field = field,
                onStash = { fragment, lineIndex ->
                    viewModel.stashAlternate(fragment, lineIndex)
                    scope.launch { snackbar.showSnackbar("Stashed \"$fragment\" as an alternate") }
                },
                onLookUp = { word, lineIndex, start, end ->
                    viewModel.lookUp(word, Datamuse.Lens.SYNONYM, lineIndex, start, end)
                },
            )

            BasicTextField(
                value = field,
                onValueChange = {
                    field = it
                    viewModel.onTextChanged(it.text)
                },
                textStyle = VerseStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                visualTransformation = if (analysis.isEmpty) {
                    VisualTransformation.None
                } else {
                    SoundTransformation(analysis.marks, ink)
                },
                decorationBox = { inner ->
                    if (field.text.isEmpty()) {
                        Text(
                            "The first line is the hardest.",
                            style = VerseStyle,
                            color = MaterialTheme.colorScheme.outline,
                        )
                    }
                    inner()
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(160.dp))
        }
    }

    if (showSavePoint) {
        SavePointDialog(
            onDismiss = { showSavePoint = false },
            onConfirm = { name, note ->
                viewModel.save(name = name.ifBlank { "Save point" }, note = note)
                showSavePoint = false
            },
        )
    }

    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text("Leave without saving?") },
            text = {
                Text(
                    "The page is kept as it is, so you'll find it exactly here when you come " +
                        "back. It just won't become a draft you can return to later.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.save()
                    confirmLeave = false
                    onBack()
                }) { Text("Save and leave") }
            },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.keepDraft()
                    confirmLeave = false
                    onBack()
                }) { Text("Leave") }
            },
        )
    }

    if (showAlternates) {
        AlternatesSheet(
            alternates = alternates,
            currentText = draft.text,
            onChoose = viewModel::chooseOption,
            onDelete = viewModel::deleteAlternate,
            onDismiss = { showAlternates = false },
        )
    }

    if (showExport) {
        ExportSheet(
            onDismiss = { showExport = false },
            onPick = { format ->
                showExport = false
                pendingExport = format
                val poem = viewModel.poem.value
                    ?: Poem(id = viewModel.poemId, title = draft.title, text = draft.text)
                val name = Exporter.fileName(poem.copy(title = draft.title), format)
                if (format == Exporter.Format.PDF) createPdf.launch(name) else createText.launch(name)
            },
        )
    }

    lookup?.let { state ->
        WordSheet(
            state = state,
            onLens = viewModel::relookUp,
            onSwap = { candidate ->
                viewModel.swapWord(candidate)
                scope.launch { snackbar.showSnackbar("Swapped in \"$candidate\", both kept") }
            },
            onDismiss = viewModel::dismissLookup,
        )
    }
}

@Composable
private fun EditorToolbar(
    alternateCount: Int,
    cutLineCount: Int,
    soundOn: Boolean,
    onTimeline: () -> Unit,
    onGraveyard: () -> Unit,
    onRead: () -> Unit,
    onAlternates: () -> Unit,
    onSound: () -> Unit,
) {
    ActionBar {
        BarAction(Icons.Outlined.History, "History", Modifier.weight(1f), onClick = onTimeline)
        BarAction(
            Icons.Outlined.Delete, "Cut", Modifier.weight(1f),
            badge = cutLineCount, onClick = onGraveyard,
        )
        BarAction(
            Icons.Outlined.Tune, "Alternates", Modifier.weight(1f),
            badge = alternateCount, onClick = onAlternates,
        )
        BarAction(
            Icons.Outlined.GraphicEq, "Sound", Modifier.weight(1f),
            active = soundOn, onClick = onSound,
        )
        BarAction(Icons.Outlined.RecordVoiceOver, "Aloud", Modifier.weight(1f), onClick = onRead)
    }
}

/**
 * Whether the page is safe. A filled dot means there is work the history doesn't have yet;
 * a hollow one means everything on the page is already a draft you can get back to.
 */
@Composable
private fun SaveState(dirty: Boolean) {
    val colour by animateColorAsState(
        targetValue = if (dirty) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.outline,
        label = "save-state",
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(7.dp)) {
            if (dirty) drawCircle(colour) else drawCircle(colour, style = Stroke(width = 1.4.dp.toPx()))
        }
        Text(
            text = if (dirty) "unsaved changes" else "saved",
            style = MaterialTheme.typography.labelSmall,
            color = colour,
            modifier = Modifier.padding(start = Space.sm),
        )
    }
}

/**
 * Appears only while something is selected. Anything can be stashed as an alternate; a
 * single word also gets the lookup.
 */
@Composable
private fun SelectionActions(
    field: TextFieldValue,
    onStash: (String, Int) -> Unit,
    onLookUp: (String, Int, Int, Int) -> Unit,
) {
    val selected = field.selectedText()
    if (selected.isBlank()) {
        Spacer(Modifier.height(4.dp))
        return
    }
    val lineIndex = field.lineIndexOfSelection()
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = Space.md),
        horizontalArrangement = Arrangement.spacedBy(Space.sm),
    ) {
        AssistChip(
            onClick = { onStash(selected, lineIndex) },
            label = { Text("Keep both") },
        )
        if (selected.trim().split(Regex("\\s+")).size == 1) {
            AssistChip(
                onClick = {
                    onLookUp(selected, lineIndex, field.selection.min, field.selection.max)
                },
                label = { Text("Other words") },
            )
        }
    }
}

fun TextFieldValue.selectedText(): String =
    if (selection.collapsed) "" else text.substring(selection.min, selection.max)

fun TextFieldValue.lineIndexOfSelection(): Int =
    text.take(selection.min).count { it == '\n' }

@Composable
private fun SavePointDialog(onDismiss: () -> Unit, onConfirm: (String, String?) -> Unit) {
    var name by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save with a name") },
        text = {
            Column {
                Text(
                    "Give this draft a name you'll recognise later.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text("the one I read at the open mic") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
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
            TextButton(onClick = { onConfirm(name, note.ifBlank { null }) }) { Text("Save it") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExportSheet(onDismiss: () -> Unit, onPick: (Exporter.Format) -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = Space.gutter, vertical = Space.sm)) {
            Text("Export", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Nothing is locked in here.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Space.xs, bottom = Space.lg),
            )
            Exporter.Format.entries.forEach { format ->
                Surface(
                    onClick = { onPick(format) },
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth().padding(bottom = Space.sm),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = Space.lg, vertical = Space.md),
                    ) {
                        Text(
                            text = format.label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = ".${format.extension}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(Modifier.height(Space.lg).navigationBarsPadding())
        }
    }
}

private fun writeExport(
    context: android.content.Context,
    uri: Uri?,
    format: Exporter.Format?,
    poem: Poem?,
    versions: List<Version>,
    cutLines: List<CutLine>,
    draft: EditorViewModel.Draft,
) {
    if (uri == null || format == null) return
    val subject = (poem ?: Poem()).copy(title = draft.title, text = draft.text)
    runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            when (format) {
                Exporter.Format.TXT -> out.write(Exporter.asPlainText(subject).toByteArray())
                Exporter.Format.MARKDOWN -> out.write(Exporter.asMarkdown(subject).toByteArray())
                Exporter.Format.HISTORY ->
                    out.write(Exporter.asHistoryMarkdown(subject, versions, cutLines).toByteArray())
                Exporter.Format.PDF -> Exporter.writePdf(out, subject)
            }
        }
    }
}
