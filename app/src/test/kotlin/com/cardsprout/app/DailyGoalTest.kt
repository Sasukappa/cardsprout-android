package com.cardsprout.app

import java.time.Duration
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyGoalTest {

    private val monday = LocalDate.of(2026, 1, 5)
    private val tuesday = monday.plusDays(1)
    private val wednesday = monday.plusDays(2)

    @Test
    fun `a right answer gives 45 points and a wrong one gives none`() {
        assertEquals(45, pointsFor(RIGHT_SCORE))
        assertEquals(0, pointsFor(WRONG_SCORE))
    }

    @Test
    fun `a nearly right answer gives fewer points, but at least ten`() {
        assertEquals(18, pointsFor(scoreTypedAnswer("bonjur", "bonjour")))
        assertEquals(12, pointsFor(scoreTypedAnswer("ecole", "école")))
        assertEquals(10, pointsFor(scoreTypedAnswer("bnjur", "bonjour")))
    }

    @Test
    fun `practice gives five points for a right answer only`() {
        assertEquals(5, pointsForPractice(RIGHT_SCORE))
        assertEquals(0, pointsForPractice(0.9))
        assertEquals(0, pointsForPractice(WRONG_SCORE))
    }

    @Test
    fun `speed review gives more points for a faster answer`() {
        assertEquals(50, pointsForSpeed(RIGHT_SCORE, Duration.ofMillis(900)))
        assertEquals(43, pointsForSpeed(RIGHT_SCORE, Duration.ofMillis(1200)))
        assertEquals(15, pointsForSpeed(RIGHT_SCORE, Duration.ofMillis(5500)))
        assertEquals(15, pointsForSpeed(RIGHT_SCORE, Duration.ofMillis(6500)))
        assertEquals(0, pointsForSpeed(WRONG_SCORE, Duration.ofMillis(900)))
    }

    @Test
    fun `reaching the goal raises the streak once a day`() {
        val almostThere = DailyGoal(monday).addPoints(DEFAULT_DAILY_GOAL - 1, monday)
        assertFalse(almostThere.isReached)
        assertEquals(0, almostThere.streakDays)

        val reached = almostThere.addPoints(1, monday)
        assertTrue(reached.isReached)
        assertEquals(1, reached.streakDays)

        val beyond = reached.addPoints(45, monday)
        assertEquals(DEFAULT_DAILY_GOAL + 45, beyond.points)
        assertEquals(1, beyond.streakDays)
    }

    @Test
    fun `a new day starts at zero points and keeps the streak`() {
        val reachedOnMonday = DailyGoal(monday).addPoints(DEFAULT_DAILY_GOAL, monday)

        assertEquals(DailyGoal(tuesday, points = 0, streakDays = 1), reachedOnMonday.startDay(tuesday))

        val reachedOnTuesday = reachedOnMonday.addPoints(DEFAULT_DAILY_GOAL, tuesday)
        assertEquals(DailyGoal(tuesday, DEFAULT_DAILY_GOAL, streakDays = 2), reachedOnTuesday)
    }

    @Test
    fun `a missed day ends the streak`() {
        val reachedOnMonday = DailyGoal(monday).addPoints(DEFAULT_DAILY_GOAL, monday)
        assertEquals(0, reachedOnMonday.startDay(wednesday).streakDays)

        val tooFewOnTuesday = reachedOnMonday.addPoints(DEFAULT_DAILY_GOAL - 1, tuesday)
        assertEquals(1, tooFewOnTuesday.streakDays)
        assertEquals(0, tooFewOnTuesday.startDay(wednesday).streakDays)
    }

    @Test
    fun `the streak grows when the chosen goal is reached`() {
        val almostThere = DailyGoal(monday).changeTarget(500, monday).addPoints(499, monday)
        assertFalse(almostThere.isReached)
        assertEquals(1, almostThere.pointsLeft)

        val reached = almostThere.addPoints(45, monday)
        assertTrue(reached.isReached)
        assertEquals(0, reached.pointsLeft)
        assertEquals(DailyGoal(tuesday, streakDays = 1, targetPoints = 500), reached.startDay(tuesday))
        assertEquals(DailyGoal(wednesday, targetPoints = 500), reached.startDay(wednesday))
    }

    @Test
    fun `raising the goal keeps the streak that was earned today`() {
        val raised = DailyGoal(monday).addPoints(200, monday).changeTarget(1000, monday)

        assertEquals(800, raised.pointsLeft)
        assertEquals(1, raised.streakDays)
        assertEquals(1, raised.addPoints(900, monday).streakDays)
        assertEquals(1, raised.startDay(tuesday).streakDays)
    }

    @Test
    fun `lowering the goal can reach it at once`() {
        val almostThere = DailyGoal(monday).changeTarget(1000, monday).addPoints(600, monday)

        val lowered = almostThere.changeTarget(500, monday)

        assertTrue(lowered.isReached)
        assertEquals(1, lowered.streakDays)
    }

    @Test
    fun `a goal that is changed on a new day starts that day first`() {
        val reachedOnMonday = DailyGoal(monday).addPoints(600, monday)

        val changedOnTuesday = reachedOnMonday.changeTarget(500, tuesday)

        assertEquals(DailyGoal(tuesday, streakDays = 1, targetPoints = 500), changedOnTuesday)
    }

    @Test
    fun `travelling to an earlier date keeps the points and the streak`() {
        val reachedOnTuesday = DailyGoal(tuesday).addPoints(DEFAULT_DAILY_GOAL, tuesday)

        assertEquals(reachedOnTuesday, reachedOnTuesday.startDay(monday))
    }
}
