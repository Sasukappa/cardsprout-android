package com.cardsprout.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.Duration
import java.time.ZonedDateTime
import kotlin.random.Random

const val WORDS_PER_LEARN_SESSION = 5
const val WRONG_OPTION_COUNT = 3
const val SPEED_REVIEW_LIVES = 3

private const val WORDS_PER_PRACTICE = 10

private val growthLevelsAskedByTyping = setOf(2, 5)

enum class SessionKind(val changesProgress: Boolean) {
    LEARN(changesProgress = true),
    REVIEW(changesProgress = true),
    PRACTICE(changesProgress = false),
    SPEED_REVIEW(changesProgress = false)
}

sealed interface LearningStep {

    data class Teaching(val word: Word) : LearningStep

    sealed interface Question : LearningStep {
        val number: Int
        val word: Word
        val score: Double?
    }

    data class MultipleChoice(
        override val number: Int,
        override val word: Word,
        override val score: Double? = null,
        val options: List<String>,
        val chosenOption: String? = null
    ) : Question

    data class Typing(
        override val number: Int,
        override val word: Word,
        override val score: Double? = null
    ) : Question

    data class Finished(val rightAnswers: Int, val answers: Int, val points: Int) : LearningStep
}

class LearningSession(
    val deck: Deck,
    val kind: SessionKind,
    private val currentTime: () -> ZonedDateTime,
    private val random: Random,
    private val onAnswer: (word: Word, points: Int) -> Unit
) {

    private val wordsToAsk = chooseWords().toMutableList()
    private val wordsToTeach = ArrayDeque(wordsToAsk.filter { word -> word.progress.growthLevel == 0 })
    private val wordsMissedByTyping = mutableSetOf<String>()
    private var lastShownWord: String? = null
    private var askedAt = currentTime()
    private var rightAnswers = 0
    private var answers = 0
    private var points = 0

    var livesLeft by mutableIntStateOf(SPEED_REVIEW_LIVES)
        private set

    var step by mutableStateOf(nextStep())
        private set

    fun chooseOption(option: String) {
        val question = step
        if (question !is LearningStep.MultipleChoice || question.score != null) {
            return
        }

        var score = WRONG_SCORE
        if (option == question.word.text) {
            score = RIGHT_SCORE
        }
        val answeredWord = recordAnswer(question.word, score)
        step = question.copy(word = answeredWord, score = score, chosenOption = option)
    }

    fun submitTypedAnswer(typedText: String) {
        val question = step
        if (question !is LearningStep.Typing || question.score != null) {
            return
        }

        val score = scoreTypedAnswer(typedText, question.word.text)
        if (score != RIGHT_SCORE) {
            wordsMissedByTyping.add(question.word.text)
        }
        val answeredWord = recordAnswer(question.word, score)
        step = question.copy(word = answeredWord, score = score)
    }

    fun runOutOfTime(question: LearningStep.Question) {
        if (question != step || question !is LearningStep.MultipleChoice || question.score != null) {
            return
        }
        recordAnswer(question.word, WRONG_SCORE)
        step = question.copy(score = WRONG_SCORE)
    }

    fun continueFrom(finishedStep: LearningStep) {
        if (finishedStep == step) {
            step = nextStep()
        }
    }

    private fun chooseWords(): List<Word> {
        return when (kind) {
            SessionKind.LEARN -> deck.wordsToLearn.take(WORDS_PER_LEARN_SESSION)
            SessionKind.REVIEW -> deck.dueWords(currentTime().toInstant())
            SessionKind.PRACTICE, SessionKind.SPEED_REVIEW -> {
                deck.startedWords.shuffled(random).take(WORDS_PER_PRACTICE)
            }
        }
    }

    private fun recordAnswer(word: Word, score: Double): Word {
        val now = currentTime()
        var answeredWord = word
        if (kind.changesProgress) {
            answeredWord = word.copy(progress = word.progress.afterAnswer(score, now.toInstant()))
        }

        wordsToAsk.remove(word)
        if (kind.changesProgress && answeredWord.progress.isReady(now.toInstant())) {
            wordsToAsk.add(answeredWord)
        }

        answers += 1
        if (score == RIGHT_SCORE) {
            rightAnswers += 1
        } else if (kind == SessionKind.SPEED_REVIEW) {
            livesLeft -= 1
        } else {
            wordsToTeach.addFirst(answeredWord)
        }

        val earnedPoints = when (kind) {
            SessionKind.LEARN, SessionKind.REVIEW -> pointsFor(score)
            SessionKind.PRACTICE -> pointsForPractice(score)
            SessionKind.SPEED_REVIEW -> pointsForSpeed(score, Duration.between(askedAt, now))
        }
        points += earnedPoints
        onAnswer(answeredWord, earnedPoints)
        return answeredWord
    }

    private fun nextStep(): LearningStep {
        if (wordsToTeach.isNotEmpty()) {
            val word = wordsToTeach.removeFirst()
            lastShownWord = word.text
            return LearningStep.Teaching(word)
        }
        if (wordsToAsk.isEmpty() || livesLeft == 0) {
            return LearningStep.Finished(rightAnswers, answers, points)
        }

        val word = pickWordToAsk()
        lastShownWord = word.text
        askedAt = currentTime()
        return questionFor(word)
    }

    private fun pickWordToAsk(): Word {
        var candidates: List<Word> = wordsToAsk
        if (wordsToAsk.size > 1) {
            candidates = wordsToAsk.filter { word -> word.text != lastShownWord }
        }

        val lowestLevel = candidates.minOf { word -> word.progress.growthLevel }
        return candidates.filter { word -> word.progress.growthLevel == lowestLevel }.random(random)
    }

    private fun questionFor(word: Word): LearningStep.Question {
        val number = answers + 1
        val wrongOptions = wrongOptionsFor(word)
        val wasMissedByTyping = wordsMissedByTyping.remove(word.text)
        if (wrongOptions.isEmpty() || (shouldBeTyped(word) && !wasMissedByTyping)) {
            return LearningStep.Typing(number, word)
        }
        return LearningStep.MultipleChoice(number, word, options = (wrongOptions + word.text).shuffled(random))
    }

    private fun shouldBeTyped(word: Word): Boolean {
        if (kind == SessionKind.SPEED_REVIEW) {
            return false
        }
        if (word.progress.isFullyGrown) {
            return random.nextBoolean()
        }
        return word.progress.growthLevel in growthLevelsAskedByTyping
    }

    private fun wrongOptionsFor(word: Word): List<String> {
        val otherMeanings = deck.words.filter { otherWord -> otherWord.translation != word.translation }
        return otherMeanings.shuffled(random).take(WRONG_OPTION_COUNT).map { otherWord -> otherWord.text }
    }
}
