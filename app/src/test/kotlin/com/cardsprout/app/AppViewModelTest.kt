package com.cardsprout.app

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import kotlin.random.Random
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModelTest {

    private var now = ZonedDateTime.parse("2026-01-01T08:00:00Z")
    private var preferences = InMemoryPreferences()
    private lateinit var viewModel: AppViewModel

    private val italian = starterDecks.first().name

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = newViewModel()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `the app starts with the starter decks on the home screen`() {
        assertEquals(starterDecks, data().decks)
        assertEquals(Screen.Home, viewModel.screen)
    }

    @Test
    fun `answers change the deck, the points and the streak, also after reopening the app`() {
        startSession(SessionKind.LEARN)
        answerRight(times = 4)

        val growthLevels = deck(italian).words.map { word -> word.progress.growthLevel }
        assertEquals(4, growthLevels.sum())
        assertEquals(DailyGoal(now.toLocalDate(), points = 180, streakDays = 1), data().dailyGoal)

        val dataBefore = data()
        reopenApp()
        assertEquals(dataBefore, data())
    }

    @Test
    fun `practice on a quiet day gives points without changing any review`() {
        learnFiveWords()
        now = now.plusDays(1).withHour(9)
        viewModel.refresh()
        startSession(SessionKind.REVIEW)
        answerRight(times = 5)
        assertEquals(emptyList<Word>(), deck(italian).dueWords(viewModel.now))
        val deckBefore = deck(italian)
        val pointsBefore = data().dailyGoal.points

        startSession(SessionKind.PRACTICE)
        answerRight(times = 5)

        assertEquals(deckBefore, deck(italian))
        assertEquals(pointsBefore + 25, data().dailyGoal.points)
    }

    @Test
    fun `words become due while the app is in the background`() {
        learnFiveWords()
        viewModel.goBack()
        assertEquals(0, deck(italian).dueWords(viewModel.now).size)

        now = now.plusHours(4)
        assertEquals(0, deck(italian).dueWords(viewModel.now).size)
        viewModel.refresh()

        assertEquals(5, deck(italian).dueWords(viewModel.now).size)
    }

    @Test
    fun `leaving a session shows the current time to the next review`() {
        learnFiveWords(minutesPerAnswer = 1)

        viewModel.goBack()

        assertEquals(now.toInstant(), viewModel.now)
    }

    @Test
    fun `a new day starts at zero points and keeps the streak`() {
        learnFiveWords()
        val nextDay = DailyGoal(now.toLocalDate().plusDays(1), points = 0, streakDays = 1)

        now = now.plusDays(1)
        viewModel.refresh()
        assertEquals(nextDay, data().dailyGoal)

        now = now.minusDays(1)
        reopenApp()
        now = now.plusDays(1)
        reopenApp()
        assertEquals(nextDay, data().dailyGoal)
    }

    @Test
    fun `a new deck opens so that words can be added`() {
        viewModel.open(Screen.DeckForm(null))

        viewModel.saveDeck(oldName = null, name = " Kitchen ", language = "fr")
        viewModel.saveWord("Kitchen", oldText = null, text = " four ", translation = " oven ")
        viewModel.saveWord("Kitchen", oldText = null, text = "table", translation = "table")

        assertEquals(Screen.DeckPage("Kitchen"), viewModel.screen)
        assertEquals(Deck("Kitchen", "fr", listOf(Word("four", "oven"), Word("table", "table"))), data().decks.last())
        reopenApp()
        assertEquals(3, data().decks.size)
    }

    @Test
    fun `a renamed deck keeps its words, its progress and its place`() {
        learnFiveWords()
        val wordsBefore = deck(italian).words

        viewModel.saveDeck(oldName = italian, name = "Italiano", language = "it")

        assertEquals(Deck("Italiano", "it", wordsBefore), data().decks.first())
        assertEquals(2, data().decks.size)
        assertEquals(Screen.DeckPage("Italiano"), viewModel.screen)
    }

    @Test
    fun `an edited word keeps its progress and its place`() {
        learnFiveWords()
        val oldWord = deck(italian).words[1]

        viewModel.saveWord(italian, oldText = oldWord.text, text = "la finestra", translation = "the window")

        assertEquals(Word("la finestra", "the window", oldWord.progress), deck(italian).words[1])
        assertEquals(starterDecks.first().words.size, deck(italian).words.size)
    }

    @Test
    fun `deleted words and decks are gone after reopening the app`() {
        val spanish = starterDecks.last().name
        val deletedWord = deck(italian).words.first()

        viewModel.open(Screen.WordForm(italian, deletedWord.text))
        viewModel.deleteWord(italian, deletedWord.text)
        assertEquals(Screen.DeckPage(italian), viewModel.screen)
        viewModel.deleteDeck(spanish)
        assertEquals(Screen.Home, viewModel.screen)

        reopenApp()
        assertEquals(listOf(italian), data().decks.map { deck -> deck.name })
        assertEquals(starterDecks.first().words.drop(1), deck(italian).words)
    }

    @Test
    fun `names and words that are already used are found`() {
        assertTrue(viewModel.isDeckNameUsed(" $italian ", exceptDeck = null))
        assertFalse(viewModel.isDeckNameUsed(italian, exceptDeck = italian))
        assertFalse(viewModel.isDeckNameUsed("Italian", exceptDeck = null))

        assertTrue(viewModel.isWordUsed(italian, " pane ", exceptWord = null))
        assertTrue(viewModel.isWordUsed(italian, "pane", exceptWord = "ponte"))
        assertFalse(viewModel.isWordUsed(italian, "pane", exceptWord = "pane"))
        assertFalse(viewModel.isWordUsed(italian, "pan", exceptWord = null))
    }

    @Test
    fun `going back leads to the deck and then home`() {
        val session = startSession(SessionKind.LEARN)
        assertEquals(Screen.Session(session), viewModel.screen)

        viewModel.goBack()
        assertEquals(Screen.DeckPage(italian), viewModel.screen)

        val formsOfTheDeck = listOf(
            Screen.DeckForm(italian),
            Screen.WordForm(italian, "pane"),
            Screen.WordForm(italian, null)
        )
        for (screen in formsOfTheDeck) {
            viewModel.open(screen)
            viewModel.goBack()
            assertEquals(Screen.DeckPage(italian), viewModel.screen)
        }

        for (screen in listOf(Screen.DeckPage(italian), Screen.DeckForm(null), Screen.Settings)) {
            viewModel.open(screen)
            viewModel.goBack()
            assertEquals(Screen.Home, viewModel.screen)
        }
    }

    @Test
    fun `the chosen daily goal is remembered and decides when the streak grows`() {
        viewModel.chooseDailyGoal(500)
        startSession(SessionKind.LEARN)

        answerRight(times = 11)
        assertEquals(DailyGoal(now.toLocalDate(), points = 495, targetPoints = 500), data().dailyGoal)

        answerRight(times = 1)
        reopenApp()
        val reachedGoal = DailyGoal(now.toLocalDate(), points = 540, streakDays = 1, targetPoints = 500)
        assertEquals(reachedGoal, data().dailyGoal)
    }

    @Test
    fun `theme and sound are remembered`() {
        viewModel.chooseTheme(ThemeChoice.DARK)
        viewModel.switchSound()
        reopenApp()

        assertEquals(ThemeChoice.DARK, data().theme)
        assertFalse(data().isSoundOn)

        viewModel.switchSound()
        assertTrue(data().isSoundOn)
    }

    @Test
    fun `a backup restores decks, progress and streak in a fresh app`() {
        learnFiveWords()
        viewModel.saveDeck(oldName = null, name = "Mine", language = "de")
        viewModel.saveWord("Mine", oldText = null, text = "Haus", translation = "house")
        val dataBefore = data()
        var file = ""
        viewModel.exportBackup { text ->
            file = text
            true
        }
        assertEquals(BackupResult.Exported, viewModel.backupResult)

        preferences = InMemoryPreferences()
        reopenApp()
        assertEquals(starterDecks, data().decks)
        viewModel.importBackup { file }

        assertEquals(dataBefore, data())
        val wordCount = dataBefore.decks.sumOf { deck -> deck.words.size }
        assertEquals(BackupResult.Imported(decks = 3, words = wordCount), viewModel.backupResult)
        reopenApp()
        assertEquals(dataBefore, data())
    }

    @Test
    fun `the result of a backup is shown even if Android closed the app during the file choice`() {
        viewModel.importBackup { "not a backup" }
        assertEquals(Screen.Settings, viewModel.screen)
        assertEquals(BackupResult.ImportFailed, viewModel.backupResult)

        reopenApp()
        viewModel.exportBackup { true }
        assertEquals(Screen.Settings, viewModel.screen)
        assertEquals(BackupResult.Exported, viewModel.backupResult)
    }

    @Test
    fun `a file that cannot be read or saved changes nothing`() {
        val dataBefore = data()

        viewModel.exportBackup { false }
        assertEquals(BackupResult.ExportFailed, viewModel.backupResult)

        viewModel.importBackup { null }
        assertEquals(BackupResult.ImportFailed, viewModel.backupResult)

        viewModel.open(Screen.Settings)
        assertNull(viewModel.backupResult)

        viewModel.importBackup { "not a backup" }
        assertEquals(BackupResult.ImportFailed, viewModel.backupResult)
        assertEquals(dataBefore, data())
    }

    @Test
    fun `a file picked while the app is still loading does not replace saved progress`() {
        learnFiveWords()
        val dataBefore = data()
        val file = writeBackup(listOf(Deck("Mine", "de")), DailyGoal(LocalDate.EPOCH))

        val loadingMayFinish = CompletableDeferred<Unit>()
        viewModel = newViewModel(SlowPreferences(preferences, loadingMayFinish))
        viewModel.importBackup { file }
        assertNull(viewModel.data)
        loadingMayFinish.complete(Unit)

        assertEquals(dataBefore.decks + Deck("Mine", "de"), data().decks)
        assertEquals(dataBefore.dailyGoal, data().dailyGoal)
    }

    private fun newViewModel(dataStore: DataStore<Preferences> = preferences): AppViewModel {
        return AppViewModel(AppStore(dataStore), currentTime = { now }, random = Random(0))
    }

    private fun reopenApp() {
        viewModel = newViewModel()
    }

    private fun data(): AppData {
        return checkNotNull(viewModel.data)
    }

    private fun deck(name: String): Deck {
        return data().deck(name)
    }

    private fun startSession(kind: SessionKind): LearningSession {
        viewModel.startSession(italian, kind)
        val session = (viewModel.screen as Screen.Session).session
        while (session.step is LearningStep.Teaching) {
            session.continueFrom(session.step)
        }
        return session
    }

    private fun learnFiveWords(minutesPerAnswer: Long = 0) {
        startSession(SessionKind.LEARN)
        repeat(5 * FULLY_GROWN_LEVEL) {
            now = now.plus(Duration.ofMinutes(minutesPerAnswer))
            answerRight(times = 1)
        }
    }

    private fun answerRight(times: Int) {
        val session = (viewModel.screen as Screen.Session).session
        repeat(times) {
            val question = session.step as LearningStep.Question
            when (question) {
                is LearningStep.MultipleChoice -> session.chooseOption(question.word.text)
                is LearningStep.Typing -> session.submitTypedAnswer(question.word.text)
            }
            session.continueFrom(session.step)
        }
    }

    private class InMemoryPreferences : DataStore<Preferences> {

        override val data = MutableStateFlow(emptyPreferences())

        override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences {
            data.value = transform(data.value)
            return data.value
        }
    }

    private class SlowPreferences(
        private val preferences: DataStore<Preferences>,
        loadingMayFinish: CompletableDeferred<Unit>
    ) : DataStore<Preferences> by preferences {

        override val data = flow {
            loadingMayFinish.await()
            emit(preferences.data.first())
        }
    }
}
