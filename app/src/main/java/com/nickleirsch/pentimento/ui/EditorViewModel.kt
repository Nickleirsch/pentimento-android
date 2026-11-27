package com.nickleirsch.pentimento.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nickleirsch.pentimento.data.Alternate
import com.nickleirsch.pentimento.data.CutLine
import com.nickleirsch.pentimento.data.Poem
import com.nickleirsch.pentimento.data.PoemRepository
import com.nickleirsch.pentimento.data.Version
import com.nickleirsch.pentimento.net.Datamuse
import com.nickleirsch.pentimento.text.Sound
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Holds the live draft.
 *
 * A version is only ever created because the poet asked for one. What the model does
 * automatically is narrower and duller: it keeps the working text on disk so closing the
 * app doesn't cost anything. That draft is the desk; the timeline is the archive, and
 * only the poet puts things in it.
 */
@OptIn(FlowPreview::class)
class EditorViewModel(
    private val repository: PoemRepository,
    val poemId: String,
) : ViewModel() {

    private val _draft = MutableStateFlow(Draft("", ""))
    val draft: StateFlow<Draft> = _draft.asStateFlow()

    private val _status = MutableStateFlow<SaveStatus>(SaveStatus.Idle)
    val status: StateFlow<SaveStatus> = _status.asStateFlow()

    private val _wordLookup = MutableStateFlow<WordLookup?>(null)
    val wordLookup: StateFlow<WordLookup?> = _wordLookup.asStateFlow()

    /** Which sonic textures the poet has asked to see. Empty means the page is left alone. */
    private val _textures = MutableStateFlow<Set<Sound.Texture>>(emptySet())
    val textures: StateFlow<Set<Sound.Texture>> = _textures.asStateFlow()

    val poem: StateFlow<Poem?> = repository.observePoem(poemId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val versions: StateFlow<List<Version>> = repository.observeVersions(poemId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val cutLines: StateFlow<List<CutLine>> = repository.observeCutLines(poemId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val alternates: StateFlow<List<Alternate>> = repository.observeAlternates(poemId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** True when the page differs from the last version the poet chose to keep. */
    val isDirty: StateFlow<Boolean> = combine(_draft, versions) { draft, versions ->
        val latest = versions.lastOrNull()
        when {
            latest != null -> draft.text != latest.text || draft.title != latest.title
            else -> draft.text.isNotBlank() || draft.title.isNotBlank()
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private var loaded = false
    private var lookupJob: Job? = null
    private var lastPersisted = Draft("", "")

    init {
        viewModelScope.launch {
            repository.poem(poemId)?.let {
                _draft.value = Draft(it.title, it.text)
                lastPersisted = _draft.value
            }
            loaded = true
        }
        // Keep the working text on disk. This is not a version and never appears in history.
        viewModelScope.launch {
            _draft.drop(1).debounce(DRAFT_PERSIST_MS).distinctUntilChanged().collect { draft ->
                if (!loaded) return@collect
                repository.saveDraft(poemId, draft.title, draft.text)
                repository.reanchor(poemId, draft.text)
                lastPersisted = draft
            }
        }
        // A restore or a resurrected line happens on another screen. Adopt those, but never
        // over the top of edits still under the poet's hands.
        viewModelScope.launch {
            poem.collect { stored ->
                if (!loaded || stored == null) return@collect
                val current = _draft.value
                if (stored.text == current.text && stored.title == current.title) return@collect
                if (current == lastPersisted) {
                    _draft.value = Draft(stored.title, stored.text)
                    lastPersisted = _draft.value
                }
            }
        }
    }

    fun onTextChanged(text: String) {
        _draft.value = _draft.value.copy(text = text)
        _status.value = SaveStatus.Idle
    }

    fun onTitleChanged(title: String) {
        _draft.value = _draft.value.copy(title = title)
        _status.value = SaveStatus.Idle
    }

    /** Persist the working text without committing a version, used when leaving the screen. */
    fun keepDraft() {
        val draft = _draft.value
        viewModelScope.launch { repository.saveDraft(poemId, draft.title, draft.text) }
    }

    /** The save. The only thing in the app that writes to the timeline. */
    fun save(name: String? = null, note: String? = null) {
        val draft = _draft.value
        viewModelScope.launch {
            repository.saveDraft(poemId, draft.title, draft.text)
            val version = repository.save(poemId, name = name?.trim()?.ifBlank { null }, note = note?.trim())
            _status.value = when {
                version == null -> SaveStatus.Idle
                name != null -> SaveStatus.Marked(name)
                else -> SaveStatus.Saved
            }
        }
    }

    fun restore(versionId: String) {
        viewModelScope.launch {
            repository.restore(versionId)
            repository.poem(poemId)?.let {
                _draft.value = Draft(it.title, it.text)
                lastPersisted = _draft.value
            }
        }
    }

    fun renameVersion(versionId: String, name: String?, note: String?) {
        viewModelScope.launch { repository.nameVersion(versionId, name, note) }
    }

    // --- sound -----------------------------------------------------------------------

    fun toggleTexture(texture: Sound.Texture) {
        _textures.value = if (texture in _textures.value) {
            _textures.value - texture
        } else {
            _textures.value + texture
        }
    }

    fun clearTextures() {
        _textures.value = emptySet()
    }

    // --- graveyard -------------------------------------------------------------------

    fun resurrect(line: CutLine, atLineIndex: Int? = null) {
        viewModelScope.launch {
            val stored = repository.poem(poemId) ?: return@launch
            val lines = stored.text.lines().toMutableList()
            val at = atLineIndex?.coerceIn(0, lines.size) ?: lines.size
            lines.add(at, line.text)
            val updated = lines.joinToString("\n")
            repository.saveDraft(poemId, stored.title, updated)
            _draft.value = Draft(stored.title, updated)
            lastPersisted = _draft.value
        }
    }

    fun forget(line: CutLine) {
        viewModelScope.launch { repository.forgetCutLine(line.id) }
    }

    // --- alternates ------------------------------------------------------------------

    fun stashAlternate(fragment: String, lineIndex: Int, candidates: List<String> = emptyList()) {
        if (fragment.isBlank()) return
        viewModelScope.launch {
            repository.stashAlternate(poemId, lineIndex, listOf(fragment.trim()) + candidates)
        }
    }

    fun chooseOption(alternateId: String, optionIndex: Int) {
        viewModelScope.launch {
            val updated = repository.chooseOption(alternateId, optionIndex)
            if (updated != null) {
                _draft.value = _draft.value.copy(text = updated)
                lastPersisted = _draft.value
            } else {
                _status.value = SaveStatus.Orphaned
            }
        }
    }

    fun deleteAlternate(id: String) {
        viewModelScope.launch { repository.deleteAlternate(id) }
    }

    // --- word lookup -----------------------------------------------------------------

    fun lookUp(word: String, lens: Datamuse.Lens, lineIndex: Int, start: Int, end: Int) {
        lookupJob?.cancel()
        _wordLookup.value = WordLookup(word, lens, lineIndex, start, end, loading = true)
        lookupJob = viewModelScope.launch {
            val result = Datamuse.lookup(word, lens)
            _wordLookup.value = _wordLookup.value?.copy(loading = false, result = result)
        }
    }

    fun relookUp(lens: Datamuse.Lens) {
        val current = _wordLookup.value ?: return
        lookUp(current.word, lens, current.lineIndex, current.start, current.end)
    }

    /**
     * Swap a word in place. The word that was there is not thrown away. Both readings are
     * kept as an alternate, so the swap is a proposal the ear can still overrule.
     */
    fun swapWord(candidate: String) {
        val lookup = _wordLookup.value ?: return
        val text = _draft.value.text
        if (lookup.start !in 0..text.length || lookup.end !in lookup.start..text.length) return
        if (text.substring(lookup.start, lookup.end) != lookup.word) return

        val updated = text.replaceRange(lookup.start, lookup.end, candidate)
        _draft.value = _draft.value.copy(text = updated)
        viewModelScope.launch {
            repository.saveDraft(poemId, _draft.value.title, updated)
            lastPersisted = _draft.value
            repository.stashAlternate(
                poemId = poemId,
                lineIndex = lookup.lineIndex,
                options = listOf(lookup.word, candidate),
                activeIndex = 1,
            )
        }
        _wordLookup.value = null
    }

    fun dismissLookup() {
        lookupJob?.cancel()
        _wordLookup.value = null
    }

    data class Draft(val title: String, val text: String)

    data class WordLookup(
        val word: String,
        val lens: Datamuse.Lens,
        val lineIndex: Int,
        val start: Int,
        val end: Int,
        val loading: Boolean,
        val result: Datamuse.Result? = null,
    )

    sealed interface SaveStatus {
        data object Idle : SaveStatus
        data object Saved : SaveStatus
        data class Marked(val name: String) : SaveStatus
        /** The line an alternate was pinned to has been rewritten past recognition. */
        data object Orphaned : SaveStatus
    }

    private companion object {
        const val DRAFT_PERSIST_MS = 500L
    }
}
