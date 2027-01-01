package com.cardsprout.app

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AppStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val today = LocalDate.of(2026, 1, 1)
    private val reviewDate = Instant.parse("2026-01-13T08:00:00Z")

    @Test
    fun `a new store has the starter decks, the phone's theme and sound`() = runTest {
        useDataStore { dataStore ->
            val expected = AppData(starterDecks, DailyGoal(today), ThemeChoice.SYSTEM, isSoundOn = true)
            assertEquals(expected, AppStore(dataStore).load(today))
        }
    }

    @Test
    fun `everything is still there after the store is closed and opened again`() = runTest {
        val waiting = WordProgress(9, wasMissed = true, interval = Duration.ofDays(12), nextReviewAt = reviewDate)
        val data = AppData(
            decks = listOf(
                Deck("Mine", "ro", listOf(Word("pâine", "bread", waiting), Word("apă", "water"))),
                Deck("Empty", "de")
            ),
            dailyGoal = DailyGoal(today, points = 600, streakDays = 4, targetPoints = 1000, isReached = true),
            theme = ThemeChoice.DARK,
            isSoundOn = false
        )

        useDataStore { dataStore -> AppStore(dataStore).save(data) }

        useDataStore { dataStore -> assertEquals(data, AppStore(dataStore).load(today)) }
    }

    @Test
    fun `a goal that is not reached yet stays open after the store is opened again`() = runTest {
        val data = AppData(starterDecks, DailyGoal(today, points = 200, targetPoints = 500))

        useDataStore { dataStore -> AppStore(dataStore).save(data) }

        useDataStore { dataStore -> assertEquals(data, AppStore(dataStore).load(today)) }
    }

    @Test
    fun `starter decks do not come back after they were deleted`() = runTest {
        val data = AppData(emptyList(), DailyGoal(today))

        useDataStore { dataStore -> AppStore(dataStore).save(data) }

        useDataStore { dataStore -> assertEquals(data, AppStore(dataStore).load(today)) }
    }

    @Test
    fun `a new day starts without points and keeps the streak`() = runTest {
        val yesterday = DailyGoal(today.minusDays(1), points = 600, streakDays = 4, targetPoints = 500)

        useDataStore { dataStore ->
            val store = AppStore(dataStore)
            store.save(AppData(starterDecks, yesterday))
            assertEquals(DailyGoal(today, streakDays = 4, targetPoints = 500), store.load(today).dailyGoal)
        }
    }

    private suspend fun useDataStore(block: suspend (DataStore<Preferences>) -> Unit) {
        val job = Job()
        val dataStore = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) {
            folder.root.resolve("progress.preferences_pb")
        }
        block(dataStore)
        job.cancelAndJoin()
    }
}
