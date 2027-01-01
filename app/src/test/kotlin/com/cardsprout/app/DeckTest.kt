package com.cardsprout.app

import java.time.Duration
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeckTest {

    private val now = Instant.parse("2026-01-01T08:00:00Z")

    private val newWord = Word("nuovo", "new")
    private val startedWord = Word("inizio", "start", WordProgress(growthLevel = 2))
    private val waitingWord = Word("attesa", "wait", grownProgress(nextReviewAt = now.plusSeconds(1)))
    private val dueWord = Word("oggi", "today", grownProgress(nextReviewAt = now))
    private val deck = Deck("Mixed", "it", listOf(newWord, startedWord, waitingWord, dueWord))

    @Test
    fun `a deck knows which words to learn, to review and to practice`() {
        assertEquals(listOf(newWord, startedWord), deck.wordsToLearn)
        assertEquals(listOf(waitingWord, dueWord), deck.learnedWords)
        assertEquals(listOf(startedWord, waitingWord, dueWord), deck.startedWords)
        assertEquals(listOf(dueWord), deck.dueWords(now))
    }

    @Test
    fun `replacing a word keeps its place in the deck`() {
        val changedWord = Word("avvio", "start", startedWord.progress)

        val changedDeck = deck.replaceWord(startedWord.text, changedWord)

        assertEquals(listOf(newWord, changedWord, waitingWord, dueWord), changedDeck.words)
    }

    @Test
    fun `starter decks have 20 to 30 different words that were never answered`() {
        for (starterDeck in starterDecks) {
            assertTrue(starterDeck.name, starterDeck.words.size in 20..30)
            assertEquals(starterDeck.words.size, starterDeck.words.map { word -> word.text }.toSet().size)
            assertEquals(starterDeck.words.size, starterDeck.words.map { word -> word.translation }.toSet().size)
            assertTrue(starterDeck.words.all { word -> word.progress == WordProgress() })
            assertTrue(starterDeck.language in deckLanguages)
        }
    }

    @Test
    fun `languages are shown by their English names in alphabetical order`() {
        val names = deckLanguages.map { language -> languageName(language) }

        assertTrue("Italian" in names)
        assertEquals(names.sorted(), names)
        assertEquals(names.size, names.toSet().size)
    }

    private fun grownProgress(nextReviewAt: Instant): WordProgress {
        return WordProgress(FULLY_GROWN_LEVEL, interval = Duration.ofHours(4), nextReviewAt = nextReviewAt)
    }
}
