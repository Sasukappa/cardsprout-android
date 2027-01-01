package com.cardsprout.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.time.Instant

@Composable
fun HomeScreen(viewModel: AppViewModel, data: AppData) {
    AppPage(
        title = stringResource(R.string.app_name),
        actions = {
            BarButton(
                icon = R.drawable.settings,
                description = stringResource(R.string.settings),
                onClick = { viewModel.open(Screen.Settings) }
            )
        }
    ) { contentPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                TodayCard(data.dailyGoal)
            }
            item {
                SectionHeader(
                    title = stringResource(R.string.decks),
                    actionText = stringResource(R.string.new_deck),
                    onAction = { viewModel.open(Screen.DeckForm(null)) }
                )
            }
            items(data.decks, key = { deck -> deck.name }) { deck ->
                DeckCard(
                    deck = deck,
                    now = viewModel.now,
                    onOpen = { viewModel.open(Screen.DeckPage(deck.name)) },
                    modifier = Modifier.animateItem()
                )
            }
        }
    }
}

@Composable
private fun TodayCard(dailyGoal: DailyGoal) {
    AppCard {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            GoalHeader(dailyGoal) {
                Column {
                    MutedText(stringResource(R.string.today))
                    Text(pointsText(dailyGoal), style = MaterialTheme.typography.titleLarge)
                }
            }
            GoalBar(dailyGoal)
            MutedText(goalText(dailyGoal))
        }
    }
}

@Composable
fun SessionGoal(dailyGoal: DailyGoal) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GoalHeader(dailyGoal) {
            Text(
                text = pointsText(dailyGoal),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium
            )
        }
        GoalBar(dailyGoal)
    }
}

@Composable
private fun GoalHeader(dailyGoal: DailyGoal, points: @Composable () -> Unit) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 30.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        points()
        StreakPill(dailyGoal)
    }
}

@Composable
private fun GoalBar(dailyGoal: DailyGoal) {
    ProgressBar(
        progress = dailyGoal.points / dailyGoal.targetPoints.toFloat(),
        color = MaterialTheme.colorScheme.tertiary
    )
}

@Composable
private fun StreakPill(dailyGoal: DailyGoal) {
    if (dailyGoal.streakDays > 0) {
        Pill(
            text = stringResource(R.string.day_streak, dailyGoal.streakDays),
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            icon = R.drawable.flame
        )
    }
}

@Composable
private fun pointsText(dailyGoal: DailyGoal): String {
    return stringResource(R.string.points_of_goal, dailyGoal.points, dailyGoal.targetPoints)
}

@Composable
private fun goalText(dailyGoal: DailyGoal): String {
    if (dailyGoal.pointsLeft == 0) {
        return stringResource(R.string.goal_reached)
    }
    return pluralStringResource(R.plurals.points_left, dailyGoal.pointsLeft, dailyGoal.pointsLeft)
}

@Composable
private fun DeckCard(deck: Deck, now: Instant, onOpen: () -> Unit, modifier: Modifier) {
    val dueCount = deck.dueWords(now).size

    ClickableCard(onOpen, modifier) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(deck.name, style = MaterialTheme.typography.titleLarge)
                    MutedText(languageName(deck.language))
                }
                if (dueCount > 0) {
                    Pill(
                        text = stringResource(R.string.due_count, dueCount),
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            LearnedProgress(deck)
        }
    }
}

@Composable
fun LearnedProgress(deck: Deck) {
    if (deck.words.isEmpty()) {
        MutedText(stringResource(R.string.no_words))
        return
    }

    val learnedShare = deck.learnedWords.size / deck.words.size.toFloat()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ProgressBar(learnedShare, MaterialTheme.colorScheme.primary)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MutedText(
                text = pluralStringResource(
                    R.plurals.words_learned,
                    deck.words.size,
                    deck.learnedWords.size,
                    deck.words.size
                ),
                modifier = Modifier.weight(1f)
            )
            Text(
                text = stringResource(R.string.percent, (learnedShare * 100).toInt()),
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}
