package com.cardsprout.app

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import org.json.JSONArray

val Context.appDataStore by preferencesDataStore(name = "progress")

private val decksKey = stringPreferencesKey("decks")
private val goalDateKey = longPreferencesKey("goal_date")
private val goalPointsKey = intPreferencesKey("goal_points")
private val goalStreakKey = intPreferencesKey("goal_streak")
private val goalTargetKey = intPreferencesKey("goal_target")
private val goalReachedKey = booleanPreferencesKey("goal_reached")
private val themeKey = stringPreferencesKey("theme")
private val soundKey = booleanPreferencesKey("sound_on")

enum class ThemeChoice { SYSTEM, LIGHT, DARK }

data class AppData(
    val decks: List<Deck>,
    val dailyGoal: DailyGoal,
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
    val isSoundOn: Boolean = true
) {

    fun deck(name: String): Deck {
        return decks.first { deck -> deck.name == name }
    }

    fun replaceDeck(name: String, newDeck: Deck): AppData {
        val newDecks = decks.map { deck ->
            if (deck.name == name) {
                newDeck
            } else {
                deck
            }
        }
        return copy(decks = newDecks)
    }
}

class AppStore(private val dataStore: DataStore<Preferences>) {

    suspend fun load(today: LocalDate): AppData {
        val preferences = dataStore.data.first()
        return AppData(
            decks = readDecks(preferences),
            dailyGoal = readDailyGoal(preferences, today),
            theme = readTheme(preferences),
            isSoundOn = preferences[soundKey] != false
        )
    }

    suspend fun save(data: AppData) {
        dataStore.edit { preferences ->
            preferences.clear()
            preferences[decksKey] = decksToJson(data.decks).toString()
            preferences[goalDateKey] = data.dailyGoal.date.toEpochDay()
            preferences[goalPointsKey] = data.dailyGoal.points
            preferences[goalStreakKey] = data.dailyGoal.streakDays
            preferences[goalTargetKey] = data.dailyGoal.targetPoints
            preferences[goalReachedKey] = data.dailyGoal.isReached
            preferences[themeKey] = data.theme.name
            preferences[soundKey] = data.isSoundOn
        }
    }

    private fun readDecks(preferences: Preferences): List<Deck> {
        val savedDecks = preferences[decksKey]
        if (savedDecks == null) {
            return starterDecks
        }
        return decksFromJson(JSONArray(savedDecks))
    }

    private fun readDailyGoal(preferences: Preferences, today: LocalDate): DailyGoal {
        val date = preferences[goalDateKey]
        val points = preferences[goalPointsKey]
        val streakDays = preferences[goalStreakKey]
        val targetPoints = preferences[goalTargetKey]
        val isReached = preferences[goalReachedKey]
        if (date == null || points == null || streakDays == null || targetPoints == null || isReached == null) {
            return DailyGoal(today)
        }
        return DailyGoal(LocalDate.ofEpochDay(date), points, streakDays, targetPoints, isReached).startDay(today)
    }

    private fun readTheme(preferences: Preferences): ThemeChoice {
        for (theme in ThemeChoice.entries) {
            if (theme.name == preferences[themeKey]) {
                return theme
            }
        }
        return ThemeChoice.SYSTEM
    }
}
