package com.cardsprout.app

import org.junit.Assert.assertEquals
import org.junit.Test

class AnswerScoreTest {

    @Test
    fun `capitals, punctuation and extra spaces do not matter`() {
        assertScore(1.0, "Bonjour!", "bonjour")
        assertScore(1.0, "  BUON   giorno. ", "buon giorno")
        assertScore(1.0, "ponte", "ponte (m)")
    }

    @Test
    fun `an apostrophe counts as a letter`() {
        assertScore(1.0, "l'acqua", "L'acqua")
        assertScore(0.84, "lacqua", "l'acqua")
    }

    @Test
    fun `any of several right answers is accepted`() {
        assertScore(1.0, "hi", "hello, hi")
        assertScore(1.0, "hello", "hi; hello")
        assertScore(1.0, "hi", "hello/hi")
    }

    @Test
    fun `typing everything the card shows is right`() {
        assertScore(1.0, "hello, hi", "hello, hi")
        assertScore(1.0, "ciao come stai", "Ciao, come stai?")
        assertScore(1.0, "sich", "(sich)")
    }

    @Test
    fun `characters that only look different are the same`() {
        assertScore(1.0, "l'acqua", "l\u2019acqua")
        assertScore(1.0, "l\u2019acqua", "l'acqua")
        assertScore(1.0, "\u00E9cole", "e\u0301cole")
        assertScore(1.0, "buon giorno", "buon\u00A0giorno")
    }

    @Test
    fun `small typos give part of the score`() {
        assertScore(0.84, "bonjur", "bonjour")
        assertScore(0.62, "bnjur", "bonjour")
        assertScore(0.86, "finesta", "finestra")
    }

    @Test
    fun `a missing accent is a typo`() {
        assertScore(0.71, "ecole", "école")
    }

    @Test
    fun `too many mistakes give nothing`() {
        assertScore(0.0, "cat", "the cat")
        assertScore(0.0, "chien", "chat")
        assertScore(0.0, "x", "finestra")
    }

    @Test
    fun `an answer without letters gives nothing`() {
        assertScore(0.0, "", "ponte")
        assertScore(0.0, "   ", "ponte")
        assertScore(0.0, "?!", "ponte")
    }

    @Test
    fun `very short and very long answers have their own tolerance`() {
        assertScore(0.55, "he", "hi")
        assertScore(0.64, "abcdefghijklmnxxxx", "abcdefghijklmnopqr")
        assertScore(0.62, "abcdefghijklmnoxxxx", "abcdefghijklmnopqrs")
    }

    private fun assertScore(expected: Double, typedText: String, rightAnswer: String) {
        val score = scoreTypedAnswer(typedText, rightAnswer)
        assertEquals("$typedText for $rightAnswer", expected, score, 0.005)
    }
}
