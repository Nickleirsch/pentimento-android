package com.nickleirsch.pentimento.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.nickleirsch.pentimento.text.Sound
import com.nickleirsch.pentimento.ui.theme.SoundInk

/**
 * Paints the analysis onto the text the poet is still typing into. Offsets pass through
 * untouched. Nothing is inserted or hidden, so the cursor and selection behave exactly as
 * they do with the highlighting off.
 */
class SoundTransformation(
    private val marks: List<Sound.Mark>,
    private val ink: SoundInk,
) : VisualTransformation {

    override fun filter(text: AnnotatedString): TransformedText {
        if (marks.isEmpty()) return TransformedText(text, OffsetMapping.Identity)
        val length = text.length
        val painted = buildAnnotatedString {
            append(text)
            // Backgrounds first, then sibilance, so the underline reads over a tinted word.
            marks.sortedBy { it.texture.ordinal }.forEach { mark ->
                val start = mark.start.coerceIn(0, length)
                val end = mark.end.coerceIn(start, length)
                if (start == end) return@forEach
                addStyle(styleFor(mark.texture, ink), start, end)
            }
        }
        return TransformedText(painted, OffsetMapping.Identity)
    }

    private fun styleFor(texture: Sound.Texture, ink: SoundInk): SpanStyle = when (texture) {
        Sound.Texture.ALLITERATION -> SpanStyle(background = ink.alliteration.copy(alpha = 0.22f))
        Sound.Texture.ASSONANCE -> SpanStyle(background = ink.assonance.copy(alpha = 0.20f))
        Sound.Texture.SIBILANCE -> SpanStyle(
            color = ink.sibilance,
            textDecoration = TextDecoration.Underline,
        )
    }
}

/** The same three inks, for read-only renderings of a poem. */
fun paintSound(text: String, analysis: Sound.Analysis, ink: SoundInk): AnnotatedString =
    SoundTransformation(analysis.marks, ink).filter(AnnotatedString(text)).text

@Composable
fun SoundBar(
    active: Set<Sound.Texture>,
    analysis: Sound.Analysis,
    onToggle: (Sound.Texture) -> Unit,
) {
    val ink = com.nickleirsch.pentimento.ui.theme.soundInk
    // On its own tone, so the chips read as instruments held against the poem rather
    // than as part of it.
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().padding(bottom = Space.md),
    ) {
        Column(Modifier.padding(horizontal = Space.md, vertical = Space.md)) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Space.sm),
            ) {
                TextureChip("Alliteration", Sound.Texture.ALLITERATION, active, ink.alliteration, onToggle)
                TextureChip("Assonance", Sound.Texture.ASSONANCE, active, ink.assonance, onToggle)
                TextureChip("Sibilance", Sound.Texture.SIBILANCE, active, ink.sibilance, onToggle)
            }
            Text(
                text = summarise(active, analysis),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Space.sm),
            )
        }
    }
}

@Composable
private fun TextureChip(
    label: String,
    texture: Sound.Texture,
    active: Set<Sound.Texture>,
    tint: Color,
    onToggle: (Sound.Texture) -> Unit,
) {
    val selected = texture in active
    FilterChip(
        selected = selected,
        onClick = { onToggle(texture) },
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = tint.copy(alpha = 0.24f),
            selectedLabelColor = MaterialTheme.colorScheme.onSurface,
        ),
    )
}

private fun summarise(active: Set<Sound.Texture>, analysis: Sound.Analysis): String {
    if (active.isEmpty()) return "Pick a texture to see where the poem repeats itself."
    val parts = buildList {
        if (Sound.Texture.ALLITERATION in active) {
            add(count(analysis.alliterationRuns, "alliterative run", "alliterative runs"))
        }
        if (Sound.Texture.ASSONANCE in active) {
            add(count(analysis.assonanceRuns, "assonance chain", "assonance chains"))
        }
        if (Sound.Texture.SIBILANCE in active) {
            add(
                when (analysis.sibilantLines) {
                    0 -> "no line thick with sibilance"
                    1 -> "sibilance thick in 1 line"
                    else -> "sibilance thick in ${analysis.sibilantLines} lines"
                },
            )
        }
    }
    return parts.joinToString(" · ") + ". Spelling, not pronunciation, so trust your ear."
}

private fun count(n: Int, singular: String, plural: String): String =
    if (n == 1) "1 $singular" else "$n $plural"
