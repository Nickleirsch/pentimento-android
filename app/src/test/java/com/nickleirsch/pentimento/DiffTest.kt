package com.nickleirsch.pentimento

import com.nickleirsch.pentimento.text.Diff
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiffTest {

    @Test
    fun `identical drafts are all kept`() {
        val poem = "the husk of me\nsplit on the tide"
        val changes = Diff.lines(poem, poem)
        assertTrue(changes.all { it is Diff.LineChange.Kept })
    }

    @Test
    fun `a reworded line reads as one revision, not a cut and an arrival`() {
        val before = "the hollow shell of me"
        val after = "the husk of me"
        val changes = Diff.lines(before, after)
        assertEquals(1, changes.size)
        val revision = changes.single() as Diff.LineChange.Revised
        assertEquals(before, revision.oldText)
        assertEquals(after, revision.newText)
    }

    @Test
    fun `an unrelated replacement stays a cut and an arrival`() {
        val changes = Diff.lines("the hollow shell of me", "salt wind off the pier")
        assertTrue(changes.any { it is Diff.LineChange.Removed })
        assertTrue(changes.any { it is Diff.LineChange.Added })
        assertTrue(changes.none { it is Diff.LineChange.Revised })
    }

    @Test
    fun `word diff picks out only what moved`() {
        val words = Diff.words("the hollow shell of me", "the husk of me")
        val added = words.filter { it.kind == Diff.WordChange.Kind.ADDED }.map { it.text.trim() }
        val removed = words.filter { it.kind == Diff.WordChange.Kind.REMOVED }.map { it.text.trim() }
        assertEquals(listOf("husk"), added)
        assertEquals(listOf("hollow", "shell"), removed)
    }

    @Test
    fun `word diff reassembles into the new line exactly`() {
        val old = "and the storm  came   early"
        val new = "and the storm came late"
        val rebuilt = Diff.words(old, new)
            .filter { it.kind != Diff.WordChange.Kind.REMOVED }
            .joinToString("") { it.text }
        assertEquals(new, rebuilt)
    }

    @Test
    fun `inserting a stanza keeps the surrounding lines intact`() {
        val before = "first line\nlast line"
        val after = "first line\n\nnew middle line\n\nlast line"
        val changes = Diff.lines(before, after)
        val kept = changes.filterIsInstance<Diff.LineChange.Kept>().map { it.text }
        assertTrue("first line" in kept)
        assertTrue("last line" in kept)
        assertTrue(changes.any { it is Diff.LineChange.Added && it.text == "new middle line" })
    }

    @Test
    fun `dropped lines are the ones that survive nowhere`() {
        val before = "keep me\ncut me\nmove me"
        val after = "move me\nkeep me"
        assertEquals(listOf("cut me"), Diff.droppedLines(before, after))
    }

    @Test
    fun `a reordered line is not treated as dropped`() {
        val before = "alpha\nbeta"
        val after = "beta\nalpha"
        assertTrue(Diff.droppedLines(before, after).isEmpty())
    }

    @Test
    fun `similarity separates a rewrite from a replacement`() {
        val rewrite = Diff.similarity("the hollow shell of me", "the husk of me")
        val replacement = Diff.similarity("the hollow shell of me", "salt wind off the pier")
        assertTrue("a rewrite should read as related", rewrite > 0.5)
        assertTrue("a replacement should not", replacement < 0.34)
    }

    @Test
    fun `punctuation and case alone do not read as a new word`() {
        val words = Diff.words("the tide,", "The tide")
        assertTrue(words.none { it.kind != Diff.WordChange.Kind.KEPT })
    }
}
