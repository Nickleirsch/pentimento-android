package com.nickleirsch.pentimento.data

import com.nickleirsch.pentimento.text.Diff
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/**
 * Everything that touches the poem's history goes through here, so the rules about
 * *when* a draft becomes a version live in exactly one place.
 */
class PoemRepository(private val db: PentimentoDatabase) {

    private val poemDao = db.poems()
    private val versionDao = db.versions()
    private val cutLineDao = db.cutLines()
    private val alternateDao = db.alternates()

    fun observePoems(): Flow<List<Poem>> = poemDao.observeAll()
    fun observePoem(id: String): Flow<Poem?> = poemDao.observe(id)
    fun observeVersions(poemId: String): Flow<List<Version>> = versionDao.observeForPoem(poemId)
    fun observeCutLines(poemId: String): Flow<List<CutLine>> = cutLineDao.observeForPoem(poemId)
    fun observeAlternates(poemId: String): Flow<List<Alternate>> = alternateDao.observeForPoem(poemId)

    suspend fun poem(id: String): Poem? = poemDao.get(id)
    suspend fun version(id: String): Version? = versionDao.get(id)
    suspend fun search(needle: String): List<Poem> =
        if (needle.isBlank()) emptyList() else poemDao.search(needle.trim())

    suspend fun createPoem(): String {
        val poem = Poem(id = UUID.randomUUID().toString())
        poemDao.upsert(poem)
        return poem.id
    }

    suspend fun deletePoem(id: String) {
        val poem = poemDao.get(id) ?: return
        versionDao.deleteForPoem(id)
        cutLineDao.deleteForPoem(id)
        alternateDao.deleteForPoem(id)
        poemDao.delete(poem)
    }

    /**
     * Write the working draft so closing the app doesn't cost the poet the page. This is
     * the desk, not the archive. It creates no version and shows up in no timeline.
     */
    suspend fun saveDraft(poemId: String, title: String, text: String) {
        poemDao.updateDraft(poemId, title, text, System.currentTimeMillis())
    }

    /**
     * Commit the draft to history. Nothing else in the app does this; a version exists
     * because the poet decided it should, which is what makes the timeline worth reading.
     *
     * Saving an unchanged, unnamed draft is a no-op rather than a duplicate entry.
     */
    suspend fun save(poemId: String, name: String? = null, note: String? = null): Version? {
        val poem = poemDao.get(poemId) ?: return null
        if (poem.text.isBlank() && poem.title.isBlank()) return null

        val latest = versionDao.latest(poemId)
        val unchanged = latest != null && latest.text == poem.text && latest.title == poem.title
        if (unchanged && name == null && note == null) return latest

        val version = Version(
            poemId = poemId,
            title = poem.title,
            text = poem.text,
            createdAt = System.currentTimeMillis(),
            name = name,
            note = note,
        )
        versionDao.insert(version)
        if (latest != null) harvest(poemId, latest.text, poem.text, latest.id)
        return version
    }

    /** Attach a name to a snapshot after the fact, or rename one. */
    suspend fun nameVersion(versionId: String, name: String?, note: String? = null) {
        val version = versionDao.get(versionId) ?: return
        versionDao.update(version.copy(name = name?.takeIf { it.isNotBlank() }, note = note ?: version.note))
    }

    /**
     * Restoring never rewrites history. The old draft is copied forward as the live text
     * and the intervening work stays exactly where it is in the timeline.
     *
     * Unsaved work on the desk is committed first. That's the one place the app saves for
     * you, and only because the poet asked for something that would otherwise destroy it.
     */
    suspend fun restore(versionId: String): Boolean {
        val version = versionDao.get(versionId) ?: return false
        val poem = poemDao.get(version.poemId) ?: return false
        val latest = versionDao.latest(version.poemId)
        val unsaved = latest == null || latest.text != poem.text || latest.title != poem.title
        if (unsaved) save(version.poemId, name = "Unsaved work, kept before restoring")
        poemDao.updateDraft(version.poemId, version.title, version.text, System.currentTimeMillis())
        return true
    }

    // --- graveyard -------------------------------------------------------------------

    /**
     * Any line that was in the last saved version and survives nowhere in the new one drops
     * into the graveyard. Short fragments are ignored. A half-typed word is not a lost line.
     * Because this runs on save, a line you write and cut in the same sitting is never
     * collected; only lines that were once part of a draft the poet stood behind.
     */
    private suspend fun harvest(poemId: String, oldText: String, newText: String, fromVersionId: String?) {
        if (oldText.isBlank()) return
        val already = cutLineDao.textsFor(poemId).toMutableSet()
        val now = System.currentTimeMillis()
        val cuts = Diff.droppedLines(oldText, newText)
            .filter { it.isWorthKeeping() }
            .filter { already.add(it) }
            .map { CutLine(poemId = poemId, text = it, cutAt = now, fromVersionId = fromVersionId) }
        if (cuts.isNotEmpty()) cutLineDao.insertAll(cuts)
    }

    private fun String.isWorthKeeping(): Boolean =
        length >= MIN_CUT_LINE_CHARS && trim().split(Regex("\\s+")).size >= MIN_CUT_LINE_WORDS

    suspend fun forgetCutLine(id: String) = cutLineDao.delete(id)

    // --- alternates ------------------------------------------------------------------

    suspend fun stashAlternate(
        poemId: String,
        lineIndex: Int,
        options: List<String>,
        activeIndex: Int = 0,
    ): Alternate {
        val distinct = options.distinct()
        val alternate = Alternate(
            poemId = poemId,
            lineIndex = lineIndex,
            options = distinct,
            activeIndex = activeIndex.coerceIn(0, (distinct.size - 1).coerceAtLeast(0)),
        )
        alternateDao.upsert(alternate)
        return alternate
    }

    suspend fun addOption(alternateId: String, option: String) {
        val alternate = alternateDao.get(alternateId) ?: return
        if (option in alternate.options) return
        alternateDao.upsert(alternate.copy(options = alternate.options + option))
    }

    suspend fun deleteAlternate(id: String) = alternateDao.delete(id)

    /**
     * Swap in a candidate. Returns the poem text with the swap applied, or null if the line
     * has moved out from under the alternate (in which case it is marked orphaned, not lost).
     */
    suspend fun chooseOption(alternateId: String, optionIndex: Int): String? {
        val alternate = alternateDao.get(alternateId) ?: return null
        val poem = poemDao.get(alternate.poemId) ?: return null
        val option = alternate.options.getOrNull(optionIndex) ?: return null

        val lines = poem.text.lines().toMutableList()
        val target = anchorOf(alternate, lines)
        if (target < 0) {
            alternateDao.upsert(alternate.copy(lineIndex = -1))
            return null
        }
        lines[target] = lines[target].replaceFirst(alternate.active, option)
        val updated = lines.joinToString("\n")
        alternateDao.upsert(alternate.copy(activeIndex = optionIndex, lineIndex = target))
        poemDao.updateDraft(alternate.poemId, poem.title, updated, System.currentTimeMillis())
        return updated
    }

    /**
     * Re-find each alternate's line after the poem has been edited around it: prefer the
     * remembered index, then search outward from it, so a stanza inserted above doesn't
     * orphan everything below.
     */
    suspend fun reanchor(poemId: String, text: String) {
        val lines = text.lines()
        val updated = alternateDao.forPoem(poemId).mapNotNull { alternate ->
            val found = anchorOf(alternate, lines)
            if (found == alternate.lineIndex) null else alternate.copy(lineIndex = found)
        }
        if (updated.isNotEmpty()) alternateDao.upsertAll(updated)
    }

    private fun anchorOf(alternate: Alternate, lines: List<String>): Int {
        val needle = alternate.active
        if (needle.isBlank()) return -1
        val hint = alternate.lineIndex
        if (hint in lines.indices && lines[hint].contains(needle)) return hint
        val start = hint.coerceIn(0, (lines.size - 1).coerceAtLeast(0))
        for (offset in 0..lines.size) {
            val before = start - offset
            val after = start + offset
            if (before in lines.indices && lines[before].contains(needle)) return before
            if (after in lines.indices && lines[after].contains(needle)) return after
        }
        return -1
    }

    companion object {
        private const val MIN_CUT_LINE_CHARS = 12
        private const val MIN_CUT_LINE_WORDS = 2
    }
}
