package com.cardsprout.app

import java.time.Duration
import java.time.ZonedDateTime
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LearningSessionTest {

    private var now = ZonedDateTime.parse("2026-01-01T08:00:00Z")
    private var deck = newDeck(wordCount = 7)
    private var earnedPoints = mutableListOf<Int>()
    private var session = startSession(SessionKind.LEARN)

    @Test
    fun `learning teaches the first five new words before the first question`() {
        val taughtWords = teachAllWords()

        assertEquals(deck.words.take(5), taughtWords)
        assertTrue(session.step is LearningStep.Question)
    }

    @Test
    fun `learning goes on with the next words that are not fully grown`() {
        deck = deck.copy(
            words = deck.words.mapIndexed { index, word ->
                val growthLevels = listOf(6, 3, 0, 9, 5, 0, 1)
                word.copy(progress = WordProgress(growthLevels[index]))
            }
        )

        session = startSession(SessionKind.LEARN)

        assertEquals(listOf("word3", "word6"), teachAllWords().map { word -> word.text })
        assertEquals(setOf("word2", "word3", "word5", "word6", "word7"), answerEverythingRight().toSet())
    }

    @Test
    fun `multiple choice offers the answer and three other words of the deck`() {
        teachAllWords()

        repeat(30) {
            val question = currentQuestion()
            if (question is LearningStep.MultipleChoice) {
                assertEquals(4, question.options.toSet().size)
                assertTrue(question.word.text in question.options)
                assertTrue(deck.words.map { word -> word.text }.containsAll(question.options))
            }
            answerRight()
        }
    }

    @Test
    fun `a word that would also be right is never offered as a wrong option`() {
        val words = listOf(
            Word("ciao", "hello"),
            Word("salve", "hello"),
            Word("addio", "goodbye"),
            Word("prego", "please")
        )
        deck = Deck("Greetings", "it", words)
        session = startSession(SessionKind.LEARN)
        teachAllWords()

        while (session.step is LearningStep.Question) {
            val question = currentQuestion()
            if (question is LearningStep.MultipleChoice && question.word.translation == "hello") {
                assertEquals(setOf(question.word.text, "addio", "prego"), question.options.toSet())
            }
            answerRight()
        }
    }

    @Test
    fun `a word without any wrong options is always typed`() {
        deck = newDeck(wordCount = 1)
        session = startSession(SessionKind.LEARN)
        teachAllWords()

        assertTrue(currentQuestion() is LearningStep.Typing)
        answerWrong()
        teachAllWords()
        assertTrue(currentQuestion() is LearningStep.Typing)
        assertEquals(6, answerEverythingRight().size)
    }

    @Test
    fun `two questions in a row about one word have different numbers`() {
        deck = newDeck(wordCount = 1)
        session = startSession(SessionKind.LEARN)
        teachAllWords()
        val firstQuestion = currentQuestion()

        submitRightAnswer()
        assertEquals(firstQuestion.number, currentQuestion().number)

        session.continueFrom(session.step)
        assertEquals(firstQuestion.word.text, currentQuestion().word.text)
        assertNotEquals(firstQuestion.number, currentQuestion().number)
    }

    @Test
    fun `the third and the sixth right answer of a word are typed`() {
        teachAllWords()

        repeat(30) {
            val question = currentQuestion()
            val growthLevel = question.word.progress.growthLevel
            val shouldBeTyped = growthLevel == 2 || growthLevel == 5
            assertEquals(shouldBeTyped, question is LearningStep.Typing)
            answerRight()
        }
    }

    @Test
    fun `a right answer grows the word and moves on to another one`() {
        teachAllWords()
        val word = currentQuestion().word

        submitRightAnswer()
        assertEquals(1, currentQuestion().word.progress.growthLevel)
        assertEquals(1, savedProgress(word).growthLevel)

        session.continueFrom(session.step)
        assertNotEquals(word.text, currentQuestion().word.text)
    }

    @Test
    fun `a wrong answer shows the teaching card and asks the word again later in the round`() {
        teachAllWords()
        val missedWord = currentQuestion().word

        answerWrong()
        assertEquals(missedWord.text, (session.step as LearningStep.Teaching).word.text)

        session.continueFrom(session.step)
        assertNotEquals(missedWord.text, currentQuestion().word.text)

        val askedWords = mutableSetOf<String>()
        repeat(5) {
            assertEquals(0, currentQuestion().word.progress.growthLevel)
            askedWords.add(currentQuestion().word.text)
            answerRight()
        }
        assertEquals(deck.words.take(5).map { word -> word.text }.toSet(), askedWords)
    }

    @Test
    fun `a nearly right typed answer earns some points but does not grow the word`() {
        val question = goToFirstTypingQuestion()

        session.submitTypedAnswer(question.word.text.dropLast(1))

        val answered = currentQuestion()
        val score = checkNotNull(answered.score)
        assertTrue(score > WRONG_SCORE && score < RIGHT_SCORE)
        assertEquals(2, answered.word.progress.growthLevel)
        assertEquals(pointsFor(score), earnedPoints.last())

        session.continueFrom(session.step)
        assertTrue(session.step is LearningStep.Teaching)
    }

    @Test
    fun `a missed typing question comes back as multiple choice`() {
        val missedWord = goToFirstTypingQuestion().word
        answerWrong()
        session.continueFrom(session.step)

        while (currentQuestion().word.text != missedWord.text) {
            answerRight()
        }

        assertTrue(currentQuestion() is LearningStep.MultipleChoice)
        assertEquals(2, currentQuestion().word.progress.growthLevel)
    }

    @Test
    fun `an empty typed answer counts as wrong`() {
        goToFirstTypingQuestion()

        session.submitTypedAnswer("")

        assertEquals(WRONG_SCORE, currentQuestion().score)
    }

    @Test
    fun `only the first answer to a question counts`() {
        teachAllWords()
        val question = currentQuestion() as LearningStep.MultipleChoice
        val wrongOption = question.options.first { option -> option != question.word.text }

        session.chooseOption(wrongOption)
        session.chooseOption(question.word.text)

        assertEquals(WRONG_SCORE, currentQuestion().score)
        assertEquals(0, currentQuestion().word.progress.growthLevel)

        val typingQuestion = goToFirstTypingQuestion()
        session.submitTypedAnswer(typingQuestion.word.text)
        session.submitTypedAnswer(typingQuestion.word.text)

        assertEquals(3, currentQuestion().word.progress.growthLevel)
    }

    @Test
    fun `continuing twice from the same card does not skip the next one`() {
        val firstStep = session.step

        session.continueFrom(firstStep)
        val secondStep = session.step
        session.continueFrom(firstStep)

        assertEquals(secondStep, session.step)
    }

    @Test
    fun `every round asks each word once and never the same word twice in a row`() {
        repeat(50) { seed ->
            deck = newDeck(wordCount = 5)
            session = startSession(SessionKind.LEARN, seed)
            teachAllWords()
            var previousWord = deck.words.last().text

            repeat(FULLY_GROWN_LEVEL) {
                val askedWords = mutableSetOf<String>()
                repeat(5) {
                    val word = currentQuestion().word.text
                    assertNotEquals(previousWord, word)
                    previousWord = word
                    askedWords.add(word)
                    answerRight()
                }
                assertEquals(deck.words.map { word -> word.text }.toSet(), askedWords)
            }
        }
    }

    @Test
    fun `thirty right answers finish the session and leave the five words waiting four hours`() {
        teachAllWords()
        answerEverythingRight()

        assertEquals(LearningStep.Finished(rightAnswers = 30, answers = 30, points = 1350), session.step)
        for (word in deck.words.take(5)) {
            assertEquals(now.plusHours(4).toInstant(), savedProgress(word).nextReviewAt)
        }
        for (word in deck.words.drop(5)) {
            assertEquals(WordProgress(), savedProgress(word))
        }
    }

    @Test
    fun `a review asks each due word once and moves its review date`() {
        val missedWord = growFirstFiveWords()
        now = now.plusHours(4)
        session = startSession(SessionKind.REVIEW)

        val askedWords = answerEverythingRight()

        assertEquals(deck.words.take(5).map { word -> word.text }.toSet(), askedWords.toSet())
        assertEquals(5, askedWords.size)
        for (word in deck.words.take(5)) {
            if (word.text == missedWord.text) {
                assertEquals(now.plusHours(12).toInstant(), savedProgress(word).nextReviewAt)
            } else {
                assertEquals(now.plusDays(1).toInstant(), savedProgress(word).nextReviewAt)
            }
        }
    }

    @Test
    fun `a missed review shows the teaching card and waits for its next date`() {
        growFirstFiveWords()
        now = now.plusHours(4)
        session = startSession(SessionKind.REVIEW)
        val missedWord = currentQuestion().word

        answerWrong()
        assertEquals(missedWord.text, (session.step as LearningStep.Teaching).word.text)
        session.continueFrom(session.step)
        val laterWords = answerEverythingRight()

        assertFalse(missedWord.text in laterWords)
        assertEquals(now.plusHours(4).toInstant(), savedProgress(missedWord).nextReviewAt)
        assertEquals(LearningStep.Finished(rightAnswers = 4, answers = 5, points = 180), session.step)
    }

    @Test
    fun `about half of the reviews are typed`() {
        deck = grownDeck(wordCount = 200)
        session = startSession(SessionKind.REVIEW)

        var typedReviews = 0
        while (session.step is LearningStep.Question) {
            if (currentQuestion() is LearningStep.Typing) {
                typedReviews += 1
            }
            answerRight()
        }

        assertTrue("$typedReviews of 200 reviews were typed", typedReviews in 70..130)
    }

    @Test
    fun `practice asks ten started words once and leaves their progress alone`() {
        val startedWords = grownDeck(wordCount = 12).words + Word("growing", "growing", WordProgress(3))
        deck = Deck("Quiet day", "it", listOf(Word("new", "new")) + startedWords)
        val deckBefore = deck
        val askedWords = mutableSetOf<String>()

        repeat(20) { seed ->
            session = startSession(SessionKind.PRACTICE, seed)
            askedWords.add(currentQuestion().word.text)
            answerWrong()
            assertTrue(session.step is LearningStep.Teaching)
            session.continueFrom(session.step)
            val laterWords = answerEverythingRight()

            assertEquals(9, laterWords.toSet().size)
            assertEquals(LearningStep.Finished(rightAnswers = 9, answers = 10, points = 45), session.step)
            askedWords.addAll(laterWords)
        }

        assertEquals(deckBefore, deck)
        assertEquals(startedWords.map { word -> word.text }.toSet(), askedWords)
    }

    @Test
    fun `speed review uses multiple choice only and rewards fast answers`() {
        deck = grownDeck(wordCount = 12)
        val deckBefore = deck
        session = startSession(SessionKind.SPEED_REVIEW)

        repeat(10) {
            assertTrue(currentQuestion() is LearningStep.MultipleChoice)
            now = now.plus(Duration.ofMillis(1200))
            answerRight()
        }

        assertEquals(LearningStep.Finished(rightAnswers = 10, answers = 10, points = 430), session.step)
        assertEquals(deckBefore, deck)
    }

    @Test
    fun `speed review ends after three misses and shows no teaching cards`() {
        deck = grownDeck(wordCount = 12)
        session = startSession(SessionKind.SPEED_REVIEW)
        assertEquals(3, session.livesLeft)

        answerWrong()
        assertEquals(2, session.livesLeft)
        answerRight()
        assertEquals(2, session.livesLeft)

        val lateQuestion = currentQuestion() as LearningStep.MultipleChoice
        session.runOutOfTime(lateQuestion)
        assertEquals(lateQuestion.copy(score = WRONG_SCORE), session.step)
        assertEquals(1, session.livesLeft)
        session.continueFrom(session.step)

        answerWrong()
        assertEquals(0, session.livesLeft)
        assertEquals(LearningStep.Finished(rightAnswers = 1, answers = 4, points = 50), session.step)
    }

    @Test
    fun `running out of time after the answer changes nothing`() {
        deck = grownDeck(wordCount = 12)
        session = startSession(SessionKind.SPEED_REVIEW)
        val question = currentQuestion()

        submitRightAnswer()
        val answeredQuestion = currentQuestion()
        session.runOutOfTime(question)
        session.runOutOfTime(answeredQuestion)

        assertEquals(answeredQuestion, session.step)
        assertEquals(3, session.livesLeft)
    }

    private fun newDeck(wordCount: Int): Deck {
        return Deck("Numbers", "it", (1..wordCount).map { number -> Word("word$number", "meaning$number") })
    }

    private fun grownDeck(wordCount: Int): Deck {
        val progress = WordProgress(FULLY_GROWN_LEVEL, interval = Duration.ofHours(4), nextReviewAt = now.toInstant())
        val deck = newDeck(wordCount)
        return deck.copy(words = deck.words.map { word -> word.copy(progress = progress) })
    }

    private fun startSession(kind: SessionKind, seed: Int = 0): LearningSession {
        return LearningSession(
            deck = deck,
            kind = kind,
            currentTime = { now },
            random = Random(seed),
            onAnswer = { word, points ->
                deck = deck.replaceWord(word.text, word)
                earnedPoints.add(points)
            }
        )
    }

    private fun savedProgress(word: Word): WordProgress {
        return deck.words.single { savedWord -> savedWord.text == word.text }.progress
    }

    private fun currentQuestion(): LearningStep.Question {
        return session.step as LearningStep.Question
    }

    private fun teachAllWords(): List<Word> {
        val taughtWords = mutableListOf<Word>()
        var step = session.step
        while (step is LearningStep.Teaching) {
            taughtWords.add(step.word)
            session.continueFrom(step)
            step = session.step
        }
        return taughtWords
    }

    private fun growFirstFiveWords(): Word {
        teachAllWords()
        val missedWord = currentQuestion().word
        answerWrong()
        session.continueFrom(session.step)
        answerEverythingRight()
        return missedWord
    }

    private fun answerEverythingRight(): List<String> {
        val askedWords = mutableListOf<String>()
        while (session.step is LearningStep.Question) {
            askedWords.add(currentQuestion().word.text)
            answerRight()
        }
        return askedWords
    }

    private fun goToFirstTypingQuestion(): LearningStep.Typing {
        var step = session.step
        while (step !is LearningStep.Typing) {
            if (step is LearningStep.MultipleChoice && step.score == null) {
                session.chooseOption(step.word.text)
            }
            session.continueFrom(session.step)
            step = session.step
        }
        return step
    }

    private fun submitRightAnswer() {
        val question = currentQuestion()
        when (question) {
            is LearningStep.MultipleChoice -> session.chooseOption(question.word.text)
            is LearningStep.Typing -> session.submitTypedAnswer(question.word.text)
        }
    }

    private fun answerRight() {
        submitRightAnswer()
        session.continueFrom(session.step)
    }

    private fun answerWrong() {
        val question = currentQuestion()
        when (question) {
            is LearningStep.MultipleChoice -> {
                session.chooseOption(question.options.first { option -> option != question.word.text })
            }
            is LearningStep.Typing -> session.submitTypedAnswer("x")
        }
        session.continueFrom(session.step)
    }
}
