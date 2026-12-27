package com.retrocam.app.search

import com.retrocam.app.assistant.Readings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchWordsTest {

    @Test
    fun wordsAreComparedWithoutCapitalsAccentsAndSigns() {
        assertEquals(listOf("kupu", "kupu"), wordsOf("Kupu-kupu"))
        assertEquals(listOf("cafe", "ole"), wordsOf("  Caf\u00E9, OL\u00C9! "))
        assertEquals("the sign belongs to the word", listOf("jumat"), wordsOf("Jum'at"))
        assertEquals(listOf("jumat"), wordsOf("jum\u2019at"))
        assertEquals(listOf("ae", "1"), wordsOf("AE-1"))
        assertTrue(wordsOf(" - ").isEmpty())
    }

    @Test
    fun aPhraseStandsSomewhereInOneOrder() {
        val name = wordsOf("Foto dari atas")
        assertTrue(name.holds(listOf("dari", "atas")) && name.holds(name))
        assertFalse(name.holds(listOf("foto", "atas")))
        assertFalse("longer than the name", name.holds(name + "gunung"))
    }

    @Test
    fun oneSlipOfTheFingerIsStillNearlyTheWord() {
        for (slip in listOf("kucimg", "kuccing", "kcing", "kuicng", "kucin", "kucingg", "kucing")) assertTrue(slip, nearlyThe(slip, "kucing"))
        for (other in listOf("kurang", "kacung", "kuning ", "ucingg", "kucng1a", "ku")) assertFalse(other, nearlyThe(other, "kucing"))
    }

    @Test
    fun everyWordPeopleUseLeadsToOneTheRecognitionKnows() {
        val known = Readings.vocabulary.things.map { it.word }.toSet()
        val wrong = SearchWords.same.flatMap { it.words }.filter { it !in known }.distinct()
        assertEquals(emptyList<String>(), wrong)
        val twice = SearchWords.same.flatMap { same -> same.words.map { same.phrase to it } }.groupingBy { it }.eachCount().filter { it.value > 1 }.keys
        assertTrue("$twice", twice.isEmpty())
        assertTrue(SearchWords.same.all { it.phrase.isNotEmpty() && it.words.isNotEmpty() })
    }

    @Test
    fun wordsWithoutAMeaningNeverStandForSomething() {
        val names = Readings.vocabulary.things.map { wordsOf(it.word) } + Readings.vocabulary.areas.map { wordsOf(it.word) } + SearchWords.same.map { it.phrase }
        // "yang" is left out of what somebody writes, so no name may need it.
        assertTrue(names.none { "yang" in it })
        val empty = SearchWords.FILLERS + SearchWords.OR + SearchWords.NOT
        assertEquals("alone they say nothing", emptyList<List<String>>(), names.filter { it.size == 1 && it[0] in empty })
        assertEquals("together only as one of our own phrases", listOf("dari atas", "dari belakang", "dari dekat"), names.filter { name -> name.all { it in empty } }.map { it.joinToString(" ") }.distinct().sorted())
        assertTrue(SearchWords.SPELLINGS.keys.none { listOf(it) in names })
    }
}
