package com.nickleirsch.pentimento.text

/**
 * Sonic texture, surfaced on demand.
 *
 * English orthography only, and heuristic throughout. There's no pronouncing dictionary
 * behind this, so it reads spelling and guesses at sound. It is a prompt for the ear, not
 * a verdict: it will miss "chorus" alliterating with "kite" and it will occasionally pair
 * two words a reader would hear apart. Shown, never enforced.
 */
object Sound {

    enum class Texture { ALLITERATION, ASSONANCE, SIBILANCE }

    /** A span of the poem worth looking at, in character offsets into the full text. */
    data class Mark(val start: Int, val end: Int, val texture: Texture, val key: String)

    data class Analysis(
        val marks: List<Mark>,
        val alliterationRuns: Int,
        val assonanceRuns: Int,
        val sibilantLines: Int,
    ) {
        val isEmpty: Boolean get() = marks.isEmpty()

        companion object {
            val NONE = Analysis(emptyList(), 0, 0, 0)
        }
    }

    fun analyze(text: String, textures: Set<Texture>): Analysis {
        if (text.isBlank() || textures.isEmpty()) return Analysis.NONE
        val words = words(text)
        val marks = mutableListOf<Mark>()
        var alliterationRuns = 0
        var assonanceRuns = 0
        var sibilantLines = 0

        if (Texture.ALLITERATION in textures) {
            val runs = runsOf(words, ALLITERATION_WINDOW) { onsetOf(it.text) }
            alliterationRuns = runs.size
            runs.forEach { run ->
                run.words.forEach { marks += Mark(it.start, it.end, Texture.ALLITERATION, run.key) }
            }
        }
        if (Texture.ASSONANCE in textures) {
            val runs = runsOf(words, ASSONANCE_WINDOW) { nucleusOf(it.text) }
            assonanceRuns = runs.size
            runs.forEach { run ->
                run.words.forEach { marks += Mark(it.start, it.end, Texture.ASSONANCE, run.key) }
            }
        }
        if (Texture.SIBILANCE in textures) {
            val (sibilantMarks, lines) = sibilance(text)
            marks += sibilantMarks
            sibilantLines = lines
        }

        return Analysis(
            marks = marks.sortedBy { it.start },
            alliterationRuns = alliterationRuns,
            assonanceRuns = assonanceRuns,
            sibilantLines = sibilantLines,
        )
    }

    // --- words -----------------------------------------------------------------------

    private data class Word(val text: String, val start: Int, val end: Int, val line: Int)

    private data class Run(val key: String, val words: List<Word>)

    private val WORD = Regex("[\\p{L}][\\p{L}'’-]*")

    private fun words(text: String): List<Word> {
        val lineStarts = IntArray(text.length + 1)
        var line = 0
        for (i in text.indices) {
            lineStarts[i] = line
            if (text[i] == '\n') line++
        }
        lineStarts[text.length] = line
        return WORD.findAll(text).map {
            Word(it.value, it.range.first, it.range.last + 1, lineStarts[it.range.first])
        }.toList()
    }

    /**
     * Words sharing a sound key within [window] words of each other. Repetition that's far
     * apart isn't texture, it's coincidence, so the window is what keeps this honest.
     */
    private fun runsOf(words: List<Word>, window: Int, key: (Word) -> String?): List<Run> {
        val byKey = mutableMapOf<String, MutableList<Int>>()
        words.forEachIndexed { index, word ->
            if (word.text.lowercase().trimEnd('\'', '’') in FUNCTION_WORDS) return@forEachIndexed
            val k = key(word) ?: return@forEachIndexed
            byKey.getOrPut(k) { mutableListOf() } += index
        }
        val runs = mutableListOf<Run>()
        for ((k, indices) in byKey) {
            var group = mutableListOf(indices.first())
            for (index in indices.drop(1)) {
                if (index - group.last() <= window) {
                    group += index
                } else {
                    if (group.size >= 2) runs += Run(k, group.map { words[it] })
                    group = mutableListOf(index)
                }
            }
            if (group.size >= 2) runs += Run(k, group.map { words[it] })
        }
        return runs
    }

    // --- alliteration ----------------------------------------------------------------

    /** The opening consonant sound, or null for a vowel-initial word. */
    fun onsetOf(word: String): String? {
        val w = word.lowercase().trimStart('\'', '’')
        if (w.isEmpty()) return null
        val next = w.getOrNull(1) ?: ' '
        DIGRAPH_ONSETS[w.take(2)]?.let { return it }
        val first = w[0]
        return when {
            first in VOWELS -> null
            first == 'c' -> if (next in SOFTENERS) "S" else "K"
            first == 'g' -> if (next in SOFTENERS) "J" else "G"
            first == 'x' -> "Z"
            first == 'q' -> "KW"
            else -> first.uppercase()
        }
    }

    private val DIGRAPH_ONSETS = mapOf(
        "ch" to "CH", "sh" to "SH", "th" to "TH", "ph" to "F", "wh" to "W",
        "wr" to "R", "kn" to "N", "gn" to "N", "ps" to "S", "qu" to "KW", "rh" to "R",
    )

    // --- assonance -------------------------------------------------------------------

    /**
     * The first vowel nucleus, mapped to a rough sound class. Only the first is used:
     * assonance in practice is heard on the stressed syllable, and in short English words
     * that is usually the first one.
     */
    fun nucleusOf(word: String): String? {
        val w = word.lowercase().trim('\'', '’', '-')
        if (w.isEmpty()) return null
        if ("igh" in w) return "EYE"

        val first = w.indexOfFirst { it in VOWELS }
        if (first < 0) {
            // A word carried entirely by y: "rhythm", "sky", "myth".
            return if ('y' in w) "EYE" else null
        }
        var end = first + 1
        while (end < w.length && (w[end] in VOWELS || w[end] == 'w' || w[end] == 'y')) end++
        val cluster = w.substring(first, end)

        DIPHTHONGS[cluster]?.let { return it }
        if (cluster.length > 1) return DIPHTHONGS[cluster.take(2)] ?: longOf(cluster[0])

        val vowel = cluster[0]
        // The silent-e pattern: one consonant then a final e lengthens the vowel before it.
        val silentE = end + 1 < w.length && w.last() == 'e' && end == w.length - 2
        return if (silentE) longOf(vowel) else vowel.uppercase()
    }

    private fun longOf(vowel: Char): String = when (vowel) {
        'a' -> "AY"
        'e' -> "EE"
        'i' -> "EYE"
        'o' -> "OH"
        'u' -> "YOO"
        else -> vowel.uppercase()
    }

    private val DIPHTHONGS = mapOf(
        "ee" to "EE", "ea" to "EE", "ie" to "EE", "ei" to "EE",
        "oo" to "OO", "ou" to "OW", "ow" to "OW",
        "oi" to "OY", "oy" to "OY",
        "ai" to "AY", "ay" to "AY", "ey" to "AY",
        "au" to "AW", "aw" to "AW",
        "oa" to "OH", "oe" to "OH",
        "ue" to "OO", "ew" to "OO", "eu" to "OO",
    )

    // --- sibilance -------------------------------------------------------------------

    private val SIBILANT = Regex("sh|ss|zz|tion|s|z|x|c(?=[eiy])")

    /**
     * Sibilants are everywhere in English, so marking each one would just be noise.
     * Only lines thick with them are surfaced. That's the texture worth seeing.
     */
    private fun sibilance(text: String): Pair<List<Mark>, Int> {
        val marks = mutableListOf<Mark>()
        var thickLines = 0
        var offset = 0
        for (line in text.lines()) {
            val hits = SIBILANT.findAll(line.lowercase()).toList()
            if (hits.size >= SIBILANCE_THRESHOLD) {
                thickLines++
                hits.forEach {
                    marks += Mark(
                        start = offset + it.range.first,
                        end = offset + it.range.last + 1,
                        texture = Texture.SIBILANCE,
                        key = it.value,
                    )
                }
            }
            offset += line.length + 1
        }
        return marks to thickLines
    }

    // --- shared ----------------------------------------------------------------------

    private const val ALLITERATION_WINDOW = 8
    private const val ASSONANCE_WINDOW = 6
    private const val SIBILANCE_THRESHOLD = 4

    private val VOWELS = setOf('a', 'e', 'i', 'o', 'u')
    private val SOFTENERS = setOf('e', 'i', 'y')

    /**
     * Grammar rarely carries sound deliberately, and leaving these in buries the real
     * patterns under "the / that / this".
     */
    private val FUNCTION_WORDS = setOf(
        "a", "an", "the", "and", "or", "but", "of", "to", "in", "on", "at", "by", "for",
        "with", "as", "is", "it", "its", "was", "were", "are", "be", "been", "am",
        "this", "that", "these", "those", "there", "then", "than", "so", "if",
        "i", "you", "he", "she", "we", "they", "me", "him", "her", "us", "them",
        "my", "your", "his", "our", "their", "from", "into", "up", "out", "not", "no",
    )
}
