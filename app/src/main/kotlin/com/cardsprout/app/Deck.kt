package com.cardsprout.app

import java.time.Instant
import java.util.Locale

val deckLanguages = listOf(
    "ar", "zh", "hr", "cs", "da", "nl", "en", "fi", "fr", "de", "el", "hi", "hu", "id",
    "it", "ja", "ko", "nb", "pl", "pt", "ro", "ru", "es", "sv", "tr", "uk", "vi"
)

fun languageName(language: String): String {
    return Locale.forLanguageTag(language).getDisplayLanguage(Locale.ENGLISH)
}

data class Word(
    val text: String,
    val translation: String,
    val progress: WordProgress = WordProgress()
)

data class Deck(
    val name: String,
    val language: String,
    val words: List<Word> = emptyList()
) {

    val wordsToLearn: List<Word>
        get() = words.filter { word -> !word.progress.isFullyGrown }

    val learnedWords: List<Word>
        get() = words.filter { word -> word.progress.isFullyGrown }

    val startedWords: List<Word>
        get() = words.filter { word -> word.progress.growthLevel > 0 }

    fun dueWords(now: Instant): List<Word> {
        return learnedWords.filter { word -> word.progress.isReady(now) }
    }

    fun replaceWord(text: String, newWord: Word): Deck {
        val newWords = words.map { word ->
            if (word.text == text) {
                newWord
            } else {
                word
            }
        }
        return copy(words = newWords)
    }
}
