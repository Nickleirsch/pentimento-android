package com.nickleirsch.pentimento

import com.nickleirsch.pentimento.text.Sound
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundTest {

    private fun marked(text: String, texture: Sound.Texture): List<String> =
        Sound.analyze(text, setOf(texture))
            .marks
            .filter { it.texture == texture }
            .map { text.substring(it.start, it.end) }

    // --- onsets ----------------------------------------------------------------------

    @Test
    fun `digraphs are one sound, not two letters`() {
        assertEquals("SH", Sound.onsetOf("shipworm"))
        assertEquals("TH", Sound.onsetOf("thistle"))
        assertEquals("F", Sound.onsetOf("phosphor"))
        assertEquals("N", Sound.onsetOf("knot"))
        assertEquals("R", Sound.onsetOf("wrack"))
    }

    @Test
    fun `soft and hard c are different sounds`() {
        assertEquals("S", Sound.onsetOf("cinder"))
        assertEquals("K", Sound.onsetOf("cold"))
    }

    @Test
    fun `vowel-initial words have no onset to alliterate on`() {
        assertNull(Sound.onsetOf("open"))
        assertNull(Sound.onsetOf("under"))
    }

    // --- alliteration ----------------------------------------------------------------

    @Test
    fun `alliteration finds the run and leaves the rest alone`() {
        val marks = marked("the salt and the sullen sea broke", Sound.Texture.ALLITERATION)
        assertEquals(listOf("salt", "sullen", "sea"), marks)
    }

    @Test
    fun `a single instance is not a pattern`() {
        assertTrue(marked("the salt water rose", Sound.Texture.ALLITERATION).isEmpty())
    }

    @Test
    fun `function words do not count as alliteration`() {
        // "the / that / this / those" would otherwise bury every real TH pattern.
        assertTrue(marked("the that this those", Sound.Texture.ALLITERATION).isEmpty())
        // The content words around them still pattern normally.
        assertEquals(
            listOf("tide", "took"),
            marked("the tide that took them", Sound.Texture.ALLITERATION),
        )
    }

    @Test
    fun `repetition too far apart is coincidence, not texture`() {
        // Vowel-initial filler, so the gap is the only thing under test.
        val filler = "open under item every ocean under item every apple under"
        assertTrue(marked("salt $filler sullen", Sound.Texture.ALLITERATION).isEmpty())
    }

    @Test
    fun `alliteration carries across a line break`() {
        val poem = "the husk of me\nsplit on the sand"
        val analysis = Sound.analyze(poem, setOf(Sound.Texture.ALLITERATION))
        val marks = analysis.marks.map { poem.substring(it.start, it.end) }
        assertEquals(listOf("split", "sand"), marks)
        // Proven cross-line by the second mark sitting past the newline.
        assertTrue(analysis.marks.last().start > poem.indexOf('\n'))
    }

    // --- assonance -------------------------------------------------------------------

    @Test
    fun `long vowels are heard through different spellings`() {
        assertEquals("EE", Sound.nucleusOf("sea"))
        assertEquals("EE", Sound.nucleusOf("keep"))
        assertEquals("EYE", Sound.nucleusOf("night"))
        assertEquals("OH", Sound.nucleusOf("boat"))
    }

    @Test
    fun `silent e lengthens the vowel before it`() {
        assertEquals("OH", Sound.nucleusOf("hope"))
        assertEquals("O", Sound.nucleusOf("hop"))
    }

    @Test
    fun `assonance groups words sharing a vowel sound`() {
        val marks = marked("the deep green sea", Sound.Texture.ASSONANCE)
        assertEquals(listOf("deep", "green", "sea"), marks)
    }

    // --- sibilance -------------------------------------------------------------------

    @Test
    fun `sibilance surfaces only where it is thick`() {
        val thin = "the boat rocked"
        assertTrue(marked(thin, Sound.Texture.SIBILANCE).isEmpty())

        val thick = "so the salt seas hiss across the stones"
        assertTrue(marked(thick, Sound.Texture.SIBILANCE).size >= 4)
    }

    @Test
    fun `sibilance offsets land on the right line of a multi-line poem`() {
        val poem = "a quiet opening line\nso the salt seas hiss across the stones"
        val analysis = Sound.analyze(poem, setOf(Sound.Texture.SIBILANCE))
        val secondLineStart = poem.indexOf('\n') + 1
        assertTrue(analysis.marks.isNotEmpty())
        assertTrue(analysis.marks.all { it.start >= secondLineStart })
        assertEquals(1, analysis.sibilantLines)
    }

    // --- general ---------------------------------------------------------------------

    @Test
    fun `marks never fall outside the text`() {
        val poem = "so the salt seas hiss across the sullen stones\nand the deep green sea keeps"
        val all = Sound.analyze(poem, Sound.Texture.entries.toSet())
        assertTrue(all.marks.isNotEmpty())
        assertTrue(all.marks.all { it.start in 0..poem.length && it.end in it.start..poem.length })
    }

    @Test
    fun `asking for nothing analyses nothing`() {
        assertTrue(Sound.analyze("so the salt seas hiss", emptySet()).isEmpty)
    }
}
