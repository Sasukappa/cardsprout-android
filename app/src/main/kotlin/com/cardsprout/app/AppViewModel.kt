package com.cardsprout.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.time.ZonedDateTime
import kotlin.random.Random
import kotlinx.coroutines.launch

sealed interface Screen {
    data object Home : Screen
    data object Settings : Screen
    data class DeckPage(val deckName: String) : Screen
    data class DeckForm(val deckName: String?) : Screen
    data class WordForm(val deckName: String, val wordText: String?) : Screen
    data class Session(val session: LearningSession) : Screen
}

sealed interface BackupResult {
    data object Exported : BackupResult
    data object ExportFailed : BackupResult
    data class Imported(val decks: Int, val words: Int) : BackupResult
    data object ImportFailed : BackupResult
}

class AppViewModel(
    private val store: AppStore,
    private val currentTime: () -> ZonedDateTime = ZonedDateTime::now,
    private val random: Random = Random.Default
) : ViewModel() {

    var data by mutableStateOf<AppData?>(null)
        private set

    var screen by mutableStateOf<Screen>(Screen.Home)
        private set

    var now by mutableStateOf(currentTime().toInstant())
        private set

    var backupResult by mutableStateOf<BackupResult?>(null)
        private set

    private val loading = viewModelScope.launch {
        data = store.load(currentTime().toLocalDate())
    }

    fun refresh() {
        now = currentTime().toInstant()
        val current = data
        if (current != null) {
            data = current.copy(dailyGoal = current.dailyGoal.startDay(currentTime().toLocalDate()))
        }
    }

    fun open(newScreen: Screen) {
        refresh()
        backupResult = null
        screen = newScreen
    }

    fun goBack() {
        when (val current = screen) {
            is Screen.Session -> open(Screen.DeckPage(current.session.deck.name))
            is Screen.WordForm -> open(Screen.DeckPage(current.deckName))
            is Screen.DeckForm -> {
                if (current.deckName == null) {
                    open(Screen.Home)
                } else {
                    open(Screen.DeckPage(current.deckName))
                }
            }
            is Screen.DeckPage, Screen.Settings, Screen.Home -> open(Screen.Home)
        }
    }

    fun startSession(deckName: String, kind: SessionKind) {
        val current = data
        if (current == null) {
            return
        }
        val session = LearningSession(
            deck = current.deck(deckName),
            kind = kind,
            currentTime = currentTime,
            random = random,
            onAnswer = { word, points -> recordAnswer(deckName, word, points) }
        )
        open(Screen.Session(session))
    }

    fun isDeckNameUsed(name: String, exceptDeck: String?): Boolean {
        val decks = data?.decks.orEmpty()
        return name.trim() != exceptDeck && decks.any { deck -> deck.name == name.trim() }
    }

    fun saveDeck(oldName: String?, name: String, language: String) {
        val newName = name.trim()
        change { current ->
            if (oldName == null) {
                current.copy(decks = current.decks + Deck(newName, language))
            } else {
                current.replaceDeck(oldName, current.deck(oldName).copy(name = newName, language = language))
            }
        }
        open(Screen.DeckPage(newName))
    }

    fun deleteDeck(name: String) {
        open(Screen.Home)
        change { current -> current.copy(decks = current.decks.filter { deck -> deck.name != name }) }
    }

    fun isWordUsed(deckName: String, text: String, exceptWord: String?): Boolean {
        val words = data?.deck(deckName)?.words.orEmpty()
        return text.trim() != exceptWord && words.any { word -> word.text == text.trim() }
    }

    fun saveWord(deckName: String, oldText: String?, text: String, translation: String) {
        changeDeck(deckName) { deck ->
            if (oldText == null) {
                deck.copy(words = deck.words + Word(text.trim(), translation.trim()))
            } else {
                val oldWord = deck.words.first { word -> word.text == oldText }
                deck.replaceWord(oldText, oldWord.copy(text = text.trim(), translation = translation.trim()))
            }
        }
    }

    fun deleteWord(deckName: String, text: String) {
        changeDeck(deckName) { deck -> deck.copy(words = deck.words.filter { word -> word.text != text }) }
        open(Screen.DeckPage(deckName))
    }

    fun chooseDailyGoal(points: Int) {
        change { current ->
            current.copy(dailyGoal = current.dailyGoal.changeTarget(points, currentTime().toLocalDate()))
        }
    }

    fun chooseTheme(theme: ThemeChoice) {
        change { current -> current.copy(theme = theme) }
    }

    fun switchSound() {
        change { current -> current.copy(isSoundOn = !current.isSoundOn) }
    }

    fun exportBackup(writeText: suspend (String) -> Boolean) {
        open(Screen.Settings)
        viewModelScope.launch {
            loading.join()
            val current = data
            if (current != null && writeText(writeBackup(current.decks, current.dailyGoal))) {
                backupResult = BackupResult.Exported
            } else {
                backupResult = BackupResult.ExportFailed
            }
        }
    }

    fun importBackup(readText: suspend () -> String?) {
        open(Screen.Settings)
        viewModelScope.launch {
            loading.join()
            val backup = readBackup(readText().orEmpty())
            if (backup == null) {
                backupResult = BackupResult.ImportFailed
            } else {
                change { current -> current.merge(backup, currentTime().toLocalDate()) }
                backupResult = BackupResult.Imported(backup.decks.size, backup.decks.sumOf { deck -> deck.words.size })
            }
        }
    }

    private fun recordAnswer(deckName: String, word: Word, points: Int) {
        change { current ->
            current
                .replaceDeck(deckName, current.deck(deckName).replaceWord(word.text, word))
                .copy(dailyGoal = current.dailyGoal.addPoints(points, currentTime().toLocalDate()))
        }
    }

    private fun changeDeck(name: String, update: (Deck) -> Deck) {
        change { current -> current.replaceDeck(name, update(current.deck(name))) }
    }

    private fun change(update: (AppData) -> AppData) {
        val current = data
        if (current == null) {
            return
        }
        val changed = update(current)
        data = changed
        viewModelScope.launch {
            store.save(changed)
        }
    }
}
