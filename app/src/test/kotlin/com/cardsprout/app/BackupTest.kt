package com.cardsprout.app

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackupTest {

    private val today = LocalDate.parse("2026-01-10")
    private val dueDate = Instant.parse("2026-01-12T20:15:30.123Z")
    private val grownProgress = WordProgress(8, wasMissed = true, interval = Duration.ofDays(6), nextReviewAt = dueDate)

    @Test
    fun `a backup file contains every deck, all progress and the streak`() {
        val decks = listOf(
            Deck("Viaggio", "it", listOf(Word("perché", "why, \"because\"", grownProgress), Word("treno", "train"))),
            Deck("Empty", "es")
        )
        val dailyGoal = DailyGoal(today, points = 400, streakDays = 4, isReached = false)

        val backup = readBackup(writeBackup(decks, dailyGoal))

        assertEquals(Backup(decks, dailyGoal), backup)
    }

    @Test
    fun `a short list written by hand can be imported`() {
        val text = """
            {"decks": [{"name": " Food ", "language": "fr", "words": [
                {"word": " pain ", "translation": " bread "},
                {"word": "", "translation": "nothing"},
                {"word": "eau", "translation": " "}
            ]}]}
        """

        val backup = readBackup(text)

        assertEquals(Backup(listOf(Deck("Food", "fr", listOf(Word("pain", "bread")))), dailyGoal = null), backup)
    }

    @Test
    fun `other files are refused`() {
        assertNull(readBackup(""))
        assertNull(readBackup("word;translation"))
        assertNull(readBackup("[1, 2]"))
        assertNull(readBackup("{}"))
        assertNull(readBackup("""{"decks": [{"language": "it", "words": []}]}"""))
        assertNull(readBackup("""{"decks": [{"name": " ", "language": "it", "words": []}]}"""))
        assertNull(readBackup("""{"decks": [{"name": "A", "words": []}]}"""))
        assertNull(readBackup("""{"decks": [{"name": "A", "language": "?", "words": []}]}"""))
        assertNull(readBackup("""{"decks": [{"name": "A", "language": "it", "words": [{"word": "pane"}]}]}"""))
        assertNull(readBackup(oneWordFile(""""growth": 7, "nextReview": "tomorrow"""")))
    }

    @Test
    fun `a learned word without a review date can be reviewed at once`() {
        val word = wordFromFile(""""growth": 7""")

        assertEquals(listOf(word), Deck("A", "it", listOf(word)).dueWords(Instant.EPOCH))
    }

    @Test
    fun `impossible numbers in a file are corrected`() {
        val tooSmall = wordFromFile(""""growth": -1, "intervalHours": -4""")
        val tooLarge = wordFromFile(""""growth": 9, "intervalHours": 9000000000000000""")

        assertEquals(WordProgress(), tooSmall.progress)
        assertEquals(Duration.ofDays(180), tooLarge.progress.interval)
    }

    @Test
    fun `importing adds missing decks and words and keeps everything else`() {
        val current = appData(Deck("Italian", "it", listOf(Word("pane", "bread"), Word("mio", "mine"))))
        val travel = Deck("Travel", "es", listOf(Word("tren", "train")))
        val italian = Deck("Italian", "it", listOf(Word("pane", "loaf", WordProgress(3)), Word("acqua", "water")))

        val merged = current.merge(Backup(listOf(italian, travel), dailyGoal = null), today)

        val expectedWords = listOf(Word("pane", "bread", WordProgress(3)), Word("mio", "mine"), Word("acqua", "water"))
        assertEquals(listOf(Deck("Italian", "it", expectedWords), travel), merged.decks)
        assertEquals(current.dailyGoal, merged.dailyGoal)
    }

    @Test
    fun `a word that is twice in the file is added once`() {
        val deck = Deck("Travel", "es", listOf(Word("tren", "train"), Word("tren", "train", WordProgress(3))))

        val merged = appData().merge(Backup(listOf(deck, deck), dailyGoal = null), today)

        assertEquals(listOf(Deck("Travel", "es", listOf(Word("tren", "train", WordProgress(3))))), merged.decks)
    }

    @Test
    fun `importing keeps the progress that is further along`() {
        val laterReview = grownProgress.copy(nextReviewAt = dueDate.plusSeconds(60))

        assertEquals(grownProgress, progressAfterImport(phone = WordProgress(3), file = grownProgress))
        assertEquals(grownProgress, progressAfterImport(phone = grownProgress, file = WordProgress(3)))
        assertEquals(laterReview, progressAfterImport(phone = grownProgress, file = laterReview))
        assertEquals(laterReview, progressAfterImport(phone = laterReview, file = grownProgress))
        assertEquals(grownProgress, progressAfterImport(phone = WordProgress(8), file = grownProgress))
        assertEquals(
            WordProgress(3),
            progressAfterImport(phone = WordProgress(3), file = WordProgress(3, wasMissed = true))
        )
    }

    @Test
    fun `importing brings back a longer streak`() {
        val yesterday = DailyGoal(today.minusDays(1), points = 200, streakDays = 5)
        val lastWeek = DailyGoal(today.minusDays(7), points = 200, streakDays = 9)
        val morePoints = DailyGoal(today, points = 90)
        val fewerPoints = DailyGoal(today, points = 10)

        assertEquals(DailyGoal(today, points = 0, streakDays = 5), goalAfterImport(phonePoints = 0, file = yesterday))
        assertEquals(DailyGoal(today, points = 45), goalAfterImport(phonePoints = 45, file = lastWeek))
        assertEquals(DailyGoal(today, points = 90), goalAfterImport(phonePoints = 45, file = morePoints))
        assertEquals(DailyGoal(today, points = 45), goalAfterImport(phonePoints = 45, file = fewerPoints))
    }

    @Test
    fun `a file from an older version counts 150 points as a reached goal`() {
        val text = """{"decks": [], "dailyGoal": {"date": "2026-01-09", "points": 200, "streakDays": 5}}"""

        val dailyGoal = checkNotNull(readBackup(text)).dailyGoal

        assertEquals(DailyGoal(today.minusDays(1), points = 200, streakDays = 5, isReached = true), dailyGoal)
    }

    @Test
    fun `importing keeps the daily goal that was chosen on the phone`() {
        val current = AppData(emptyList(), DailyGoal(today, targetPoints = 500))
        val file = DailyGoal(today, points = 600, streakDays = 4, isReached = false)

        val merged = current.merge(Backup(emptyList(), file), today)

        assertEquals(DailyGoal(today, points = 600, streakDays = 5, targetPoints = 500), merged.dailyGoal)
    }

    private fun appData(vararg decks: Deck): AppData {
        return AppData(decks.toList(), DailyGoal(today))
    }

    private fun oneWordFile(progress: String): String {
        val word = """{"word": "a", "translation": "b", $progress}"""
        return """{"decks": [{"name": "A", "language": "it", "words": [$word]}]}"""
    }

    private fun wordFromFile(progress: String): Word {
        return checkNotNull(readBackup(oneWordFile(progress))).decks.single().words.single()
    }

    private fun progressAfterImport(phone: WordProgress, file: WordProgress): WordProgress {
        val current = appData(Deck("A", "it", listOf(Word("a", "b", phone))))
        val backup = Backup(listOf(Deck("A", "it", listOf(Word("a", "b", file)))), dailyGoal = null)
        return current.merge(backup, today).decks.single().words.single().progress
    }

    private fun goalAfterImport(phonePoints: Int, file: DailyGoal): DailyGoal {
        val current = AppData(emptyList(), DailyGoal(today, phonePoints))
        return current.merge(Backup(emptyList(), file), today).dailyGoal
    }
}
