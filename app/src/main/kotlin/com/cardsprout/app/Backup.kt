package com.cardsprout.app

import java.time.DateTimeException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class Backup(val decks: List<Deck>, val dailyGoal: DailyGoal?)

fun writeBackup(decks: List<Deck>, dailyGoal: DailyGoal): String {
    val goalJson = JSONObject()
        .put("date", dailyGoal.date.toString())
        .put("points", dailyGoal.points)
        .put("streakDays", dailyGoal.streakDays)
        .put("goalReached", dailyGoal.isReached)
    return JSONObject()
        .put("dailyGoal", goalJson)
        .put("decks", decksToJson(decks))
        .toString(2)
}

fun readBackup(text: String): Backup? {
    try {
        val json = JSONObject(text)
        return Backup(
            decks = decksFromJson(json.getJSONArray("decks")),
            dailyGoal = dailyGoalFromJson(json.optJSONObject("dailyGoal"))
        )
    } catch (error: JSONException) {
        return null
    } catch (error: DateTimeException) {
        return null
    }
}

fun AppData.merge(backup: Backup, today: LocalDate): AppData {
    val mergedDecks = decks.toMutableList()
    for (backupDeck in backup.decks) {
        val position = mergedDecks.indexOfFirst { deck -> deck.name == backupDeck.name }
        if (position == -1) {
            val newDeck = Deck(backupDeck.name, backupDeck.language)
            mergedDecks.add(mergeWords(newDeck, backupDeck.words))
        } else {
            mergedDecks[position] = mergeWords(mergedDecks[position], backupDeck.words)
        }
    }

    var mergedGoal = dailyGoal
    if (backup.dailyGoal != null) {
        val backupGoal = backup.dailyGoal.changeTarget(dailyGoal.targetPoints, today)
        mergedGoal = maxOf(dailyGoal, backupGoal, compareBy({ goal -> goal.streakDays }, { goal -> goal.points }))
    }
    return copy(decks = mergedDecks, dailyGoal = mergedGoal)
}

private fun mergeWords(deck: Deck, backupWords: List<Word>): Deck {
    val wordsByText = deck.words.associateBy { word -> word.text }.toMutableMap()
    for (backupWord in backupWords) {
        val ownWord = wordsByText[backupWord.text]
        if (ownWord == null) {
            wordsByText[backupWord.text] = backupWord
        } else if (ownWord.progress.isBehind(backupWord.progress)) {
            wordsByText[backupWord.text] = ownWord.copy(progress = backupWord.progress)
        }
    }
    return deck.copy(words = wordsByText.values.toList())
}

fun decksToJson(decks: List<Deck>): JSONArray {
    val decksJson = JSONArray()
    for (deck in decks) {
        val wordsJson = JSONArray()
        for (word in deck.words) {
            wordsJson.put(wordToJson(word))
        }
        val deckJson = JSONObject()
            .put("name", deck.name)
            .put("language", deck.language)
            .put("words", wordsJson)
        decksJson.put(deckJson)
    }
    return decksJson
}

fun decksFromJson(decksJson: JSONArray): List<Deck> {
    return List(decksJson.length()) { index -> deckFromJson(decksJson.getJSONObject(index)) }
}

private fun wordToJson(word: Word): JSONObject {
    val progress = word.progress
    val json = JSONObject()
        .put("word", word.text)
        .put("translation", word.translation)
        .put("growth", progress.growthLevel)
        .put("missed", progress.wasMissed)
        .put("intervalHours", progress.interval.toHours())
    if (progress.nextReviewAt != null) {
        json.put("nextReview", progress.nextReviewAt.toString())
    }
    return json
}

private fun deckFromJson(json: JSONObject): Deck {
    val name = json.getString("name").trim()
    val language = json.getString("language").trim()
    if (name.isEmpty() || languageName(language).isEmpty()) {
        throw JSONException("A deck needs a name and a known language")
    }

    val wordsJson = json.getJSONArray("words")
    val words = List(wordsJson.length()) { index -> wordFromJson(wordsJson.getJSONObject(index)) }
    return Deck(name, language, words.filter { word -> word.text.isNotEmpty() && word.translation.isNotEmpty() })
}

private fun wordFromJson(json: JSONObject): Word {
    var nextReviewAt: Instant? = null
    if (json.has("nextReview")) {
        nextReviewAt = Instant.parse(json.getString("nextReview"))
    }
    val intervalHours = json.optLong("intervalHours").coerceIn(0, reviewIntervals.last().toHours())
    val progress = WordProgress(
        growthLevel = json.optInt("growth").coerceAtLeast(0),
        wasMissed = json.optBoolean("missed"),
        interval = Duration.ofHours(intervalHours),
        nextReviewAt = nextReviewAt
    )
    return Word(json.getString("word").trim(), json.getString("translation").trim(), progress)
}

private fun dailyGoalFromJson(json: JSONObject?): DailyGoal? {
    if (json == null) {
        return null
    }
    val dailyGoal = DailyGoal(
        date = LocalDate.parse(json.getString("date")),
        points = json.getInt("points"),
        streakDays = json.getInt("streakDays")
    )
    return dailyGoal.copy(isReached = json.optBoolean("goalReached", dailyGoal.isReached))
}
