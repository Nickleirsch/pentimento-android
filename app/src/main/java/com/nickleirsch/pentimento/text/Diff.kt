package com.nickleirsch.pentimento.text

/**
 * A manuscript diff, not a code diff.
 *
 * Two passes: lines are matched first, then any deleted/inserted lines that sit next to
 * each other and still resemble one another are re-read as a *revision* of one line
 * rather than a deletion and an unrelated arrival. That second pass is what makes the
 * compare view read like a marked-up page instead of a changelog.
 */
object Diff {

    sealed interface LineChange {
        data class Kept(val text: String, val oldIndex: Int, val newIndex: Int) : LineChange
        data class Added(val text: String, val newIndex: Int) : LineChange
        data class Removed(val text: String, val oldIndex: Int) : LineChange
        data class Revised(
            val oldText: String,
            val newText: String,
            val oldIndex: Int,
            val newIndex: Int,
            val words: List<WordChange>,
        ) : LineChange
    }

    data class WordChange(val text: String, val kind: Kind) {
        enum class Kind { KEPT, ADDED, REMOVED }
    }

    /** Below this, two lines are strangers rather than one line rewritten. */
    private const val REVISION_THRESHOLD = 0.34

    fun lines(old: String, new: String): List<LineChange> {
        val oldLines = old.lines()
        val newLines = new.lines()
        val script = lcsScript(oldLines, newLines)
        return pairRevisions(script, oldLines, newLines)
    }

    /**
     * Word-level diff of a single line. Whitespace rides along with the token before it so
     * that reassembling the tokens reproduces the line exactly.
     */
    fun words(old: String, new: String): List<WordChange> {
        val oldTokens = tokenize(old)
        val newTokens = tokenize(new)
        val script = lcsScript(oldTokens.map { it.key }, newTokens.map { it.key })
        val out = mutableListOf<WordChange>()
        for (op in script) {
            when (op) {
                is Op.Keep -> out += WordChange(newTokens[op.newIndex].raw, WordChange.Kind.KEPT)
                is Op.Insert -> out += WordChange(newTokens[op.newIndex].raw, WordChange.Kind.ADDED)
                is Op.Delete -> out += WordChange(oldTokens[op.oldIndex].raw, WordChange.Kind.REMOVED)
            }
        }
        return out
    }

    /** 0..1: how much of two lines is shared, by word. Used to decide "revised" vs "unrelated". */
    fun similarity(a: String, b: String): Double {
        val aWords = a.normalizedWords()
        val bWords = b.normalizedWords()
        if (aWords.isEmpty() && bWords.isEmpty()) return 1.0
        if (aWords.isEmpty() || bWords.isEmpty()) return 0.0
        val common = lcsScript(aWords, bWords).count { it is Op.Keep }
        return (2.0 * common) / (aWords.size + bWords.size)
    }

    /** Lines present in [old] that survive nowhere in [new]: candidates for the graveyard. */
    fun droppedLines(old: String, new: String): List<String> {
        val surviving = new.lines().map { it.trim() }.filter { it.isNotBlank() }.toMutableSet()
        return old.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() && it !in surviving }
    }

    // --- internals -------------------------------------------------------------------

    private sealed interface Op {
        data class Keep(val oldIndex: Int, val newIndex: Int) : Op
        data class Insert(val newIndex: Int) : Op
        data class Delete(val oldIndex: Int) : Op
    }

    private data class Token(val raw: String, val key: String)

    private fun tokenize(line: String): List<Token> {
        val tokens = mutableListOf<Token>()
        val matcher = Regex("\\S+\\s*")
        for (match in matcher.findAll(line)) {
            val raw = match.value
            tokens += Token(raw, raw.trim().lowercase().trim { !it.isLetterOrDigit() && it != '\'' })
        }
        return tokens
    }

    private fun String.normalizedWords(): List<String> =
        tokenize(this).map { it.key }.filter { it.isNotEmpty() }

    /** Classic LCS table. Poems are short; O(n*m) is free here. */
    private fun <T> lcsScript(old: List<T>, new: List<T>): List<Op> {
        val n = old.size
        val m = new.size
        val table = Array(n + 1) { IntArray(m + 1) }
        for (i in n - 1 downTo 0) {
            for (j in m - 1 downTo 0) {
                table[i][j] = if (old[i] == new[j]) {
                    table[i + 1][j + 1] + 1
                } else {
                    maxOf(table[i + 1][j], table[i][j + 1])
                }
            }
        }
        val script = mutableListOf<Op>()
        var i = 0
        var j = 0
        while (i < n && j < m) {
            when {
                old[i] == new[j] -> { script += Op.Keep(i, j); i++; j++ }
                table[i + 1][j] >= table[i][j + 1] -> { script += Op.Delete(i); i++ }
                else -> { script += Op.Insert(j); j++ }
            }
        }
        while (i < n) { script += Op.Delete(i); i++ }
        while (j < m) { script += Op.Insert(j); j++ }
        return script
    }

    /**
     * Walk the raw edit script and fuse adjacent delete/insert runs into revisions where the
     * lines are recognisably the same line. Leftovers stay honest deletions and additions.
     */
    private fun pairRevisions(
        script: List<Op>,
        oldLines: List<String>,
        newLines: List<String>,
    ): List<LineChange> {
        val out = mutableListOf<LineChange>()
        var index = 0
        while (index < script.size) {
            when (val op = script[index]) {
                is Op.Keep -> {
                    out += LineChange.Kept(newLines[op.newIndex], op.oldIndex, op.newIndex)
                    index++
                }
                else -> {
                    val deletes = mutableListOf<Int>()
                    val inserts = mutableListOf<Int>()
                    while (index < script.size) {
                        val next = script[index]
                        if (next is Op.Delete) deletes += next.oldIndex
                        else if (next is Op.Insert) inserts += next.newIndex
                        else break
                        index++
                    }
                    out += fuse(deletes, inserts, oldLines, newLines)
                }
            }
        }
        return out
    }

    private fun fuse(
        deletes: List<Int>,
        inserts: List<Int>,
        oldLines: List<String>,
        newLines: List<String>,
    ): List<LineChange> {
        val out = mutableListOf<LineChange>()
        val usedInserts = mutableSetOf<Int>()
        val unmatchedDeletes = mutableListOf<Int>()

        for (oldIndex in deletes) {
            val oldText = oldLines[oldIndex]
            val best = inserts
                .filter { it !in usedInserts }
                .maxByOrNull { similarity(oldText, newLines[it]) }
            val score = best?.let { similarity(oldText, newLines[it]) } ?: 0.0
            if (best != null && score >= REVISION_THRESHOLD) {
                usedInserts += best
                out += LineChange.Revised(
                    oldText = oldText,
                    newText = newLines[best],
                    oldIndex = oldIndex,
                    newIndex = best,
                    words = words(oldText, newLines[best]),
                )
            } else {
                unmatchedDeletes += oldIndex
            }
        }
        unmatchedDeletes.forEach { out += LineChange.Removed(oldLines[it], it) }
        inserts.filter { it !in usedInserts }.forEach { out += LineChange.Added(newLines[it], it) }
        return out.sortedBy { change ->
            when (change) {
                is LineChange.Kept -> change.newIndex
                is LineChange.Added -> change.newIndex
                is LineChange.Revised -> change.newIndex
                is LineChange.Removed -> change.oldIndex
            }
        }
    }
}
