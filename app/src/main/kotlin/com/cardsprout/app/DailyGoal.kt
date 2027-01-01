package com.cardsprout.app

import java.time.Duration
import java.time.LocalDate
import kotlin.math.roundToInt

const val DEFAULT_DAILY_GOAL = 150
const val SPEED_REVIEW_SECONDS = 6

val dailyGoalChoices = listOf(DEFAULT_DAILY_GOAL, 500, 1000, 1500)

private const val POINTS_FOR_RIGHT_ANSWER = 45
private const val POINTS_LOST_FOR_TYPOS = 20
private const val FEWEST_POINTS_WITH_TYPOS = 10
private const val POINTS_FOR_PRACTICE = 5
private const val POINTS_PER_SECOND_LEFT = 7
private val speedReviewPoints = 15..50

fun pointsFor(score: Double): Int {
    if (score == WRONG_SCORE) {
        return 0
    }
    if (score == RIGHT_SCORE) {
        return POINTS_FOR_RIGHT_ANSWER
    }
    val points = (POINTS_FOR_RIGHT_ANSWER * score).roundToInt() - POINTS_LOST_FOR_TYPOS
    return maxOf(points, FEWEST_POINTS_WITH_TYPOS)
}

fun pointsForPractice(score: Double): Int {
    if (score == RIGHT_SCORE) {
        return POINTS_FOR_PRACTICE
    }
    return 0
}

fun pointsForSpeed(score: Double, timeTaken: Duration): Int {
    if (score != RIGHT_SCORE) {
        return 0
    }
    val secondsLeft = Duration.ofSeconds(SPEED_REVIEW_SECONDS.toLong()).minus(timeTaken).seconds.toInt()
    val points = speedReviewPoints.first + secondsLeft * POINTS_PER_SECOND_LEFT
    return points.coerceIn(speedReviewPoints)
}

data class DailyGoal(
    val date: LocalDate,
    val points: Int = 0,
    val streakDays: Int = 0,
    val targetPoints: Int = DEFAULT_DAILY_GOAL,
    val isReached: Boolean = points >= targetPoints
) {

    val pointsLeft: Int
        get() = maxOf(targetPoints - points, 0)

    fun startDay(today: LocalDate): DailyGoal {
        if (!today.isAfter(date)) {
            return this
        }
        if (isReached && date == today.minusDays(1)) {
            return DailyGoal(today, streakDays = streakDays, targetPoints = targetPoints)
        }
        return DailyGoal(today, targetPoints = targetPoints)
    }

    fun addPoints(earnedPoints: Int, today: LocalDate): DailyGoal {
        val current = startDay(today)
        return current.copy(points = current.points + earnedPoints).growStreakOnceReached()
    }

    fun changeTarget(newTarget: Int, today: LocalDate): DailyGoal {
        return startDay(today).copy(targetPoints = newTarget).growStreakOnceReached()
    }

    private fun growStreakOnceReached(): DailyGoal {
        if (isReached || points < targetPoints) {
            return this
        }
        return copy(streakDays = streakDays + 1, isReached = true)
    }
}
