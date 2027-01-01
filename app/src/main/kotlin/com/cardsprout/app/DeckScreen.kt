package com.cardsprout.app

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.Instant
import kotlin.math.roundToInt

private const val HOURS_PER_DAY = 24

@Composable
fun DeckScreen(viewModel: AppViewModel, deck: Deck, wordListState: LazyListState) {
    AppPage(
        title = deck.name,
        onBack = { viewModel.goBack() },
        actions = {
            BarButton(
                icon = R.drawable.edit,
                description = stringResource(R.string.edit_deck),
                onClick = { viewModel.open(Screen.DeckForm(deck.name)) }
            )
        }
    ) { contentPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = wordListState,
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                DeckSummary(deck, viewModel.now, onStart = { kind -> viewModel.startSession(deck.name, kind) })
            }
            item {
                SectionHeader(
                    title = stringResource(R.string.words),
                    actionText = stringResource(R.string.add_word),
                    onAction = { viewModel.open(Screen.WordForm(deck.name, null)) }
                )
            }
            items(deck.words, key = { word -> word.text }) { word ->
                WordCard(
                    word = word,
                    now = viewModel.now,
                    onEdit = { viewModel.open(Screen.WordForm(deck.name, word.text)) },
                    modifier = Modifier.animateItem()
                )
            }
        }
    }
}

@Composable
private fun DeckSummary(deck: Deck, now: Instant, onStart: (SessionKind) -> Unit) {
    val dueCount = deck.dueWords(now).size
    val learnCount = minOf(deck.wordsToLearn.size, WORDS_PER_LEARN_SESSION)

    AppCard {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            LearnedProgress(deck)
            if (dueCount > 0) {
                PrimaryButton(
                    text = pluralStringResource(R.plurals.review_words, dueCount, dueCount),
                    onClick = { onStart(SessionKind.REVIEW) }
                )
            } else if (deck.learnedWords.isNotEmpty()) {
                NextReview(hoursLeft = deck.learnedWords.minOf { word -> word.progress.hoursUntilReview(now) })
            }
            if (learnCount > 0) {
                LearnButton(learnCount, isMainAction = dueCount == 0, onClick = { onStart(SessionKind.LEARN) })
            }
            if (deck.startedWords.isNotEmpty()) {
                PracticeOptions(
                    isReviewDue = dueCount > 0,
                    hasEnoughOptions = deck.words.size > WRONG_OPTION_COUNT,
                    onStart = onStart
                )
            }
        }
    }
}

@Composable
private fun NextReview(hoursLeft: Int) {
    Column {
        Text(stringResource(R.string.nothing_to_review), style = MaterialTheme.typography.titleMedium)
        MutedText(nextReviewText(hoursLeft))
    }
}

@Composable
private fun LearnButton(wordCount: Int, isMainAction: Boolean, onClick: () -> Unit) {
    val text = pluralStringResource(R.plurals.learn_words, wordCount, wordCount)
    if (isMainAction) {
        PrimaryButton(text, onClick)
    } else {
        SecondaryButton(text, onClick)
    }
}

@Composable
private fun PracticeOptions(isReviewDue: Boolean, hasEnoughOptions: Boolean, onStart: (SessionKind) -> Unit) {
    var isOpen by rememberSaveable { mutableStateOf(!isReviewDue) }
    var practiceText = stringResource(R.string.practice_anyway)
    if (isReviewDue) {
        practiceText = stringResource(R.string.practice)
    }

    Column {
        PracticeHeader(isOpen, onClick = { isOpen = !isOpen })
        AnimatedVisibility(isOpen) {
            Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ModeCard(practiceText, R.drawable.repeat, { onStart(SessionKind.PRACTICE) }, Modifier.weight(1f))
                    if (hasEnoughOptions) {
                        ModeCard(
                            text = stringResource(R.string.speed_review),
                            icon = R.drawable.bolt,
                            onClick = { onStart(SessionKind.SPEED_REVIEW) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                MutedText(stringResource(R.string.practice_explanation))
            }
        }
    }
}

@Composable
private fun PracticeHeader(isOpen: Boolean, onClick: () -> Unit) {
    var targetRotation = 0f
    var stateText = stringResource(R.string.collapsed)
    if (isOpen) {
        targetRotation = 180f
        stateText = stringResource(R.string.expanded)
    }
    val rotation by animateFloatAsState(targetRotation, label = "chevron")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(ControlShape)
            .clickable(onClick = onClick)
            .semantics { stateDescription = stateText },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.practice_options),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium
        )
        Icon(
            painter = painterResource(R.drawable.chevron),
            contentDescription = null,
            modifier = Modifier.rotate(rotation),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ModeCard(text: String, @DrawableRes icon: Int, onClick: () -> Unit, modifier: Modifier) {
    ClickableCard(
        onClick = onClick,
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        borderColor = Color.Transparent
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Text(
                text = text,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun WordCard(word: Word, now: Instant, onEdit: () -> Unit, modifier: Modifier) {
    ClickableCard(onEdit, modifier) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(word.text, style = MaterialTheme.typography.titleMedium)
                MutedText(word.translation)
            }
            WordStatus(word.progress, now)
        }
    }
}

@Composable
private fun WordStatus(progress: WordProgress, now: Instant) {
    val description = wordStatusText(progress, now)
    Column(
        modifier = Modifier.clearAndSetSemantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.End
    ) {
        GrowthBar(
            growthLevel = progress.growthLevel,
            modifier = Modifier
                .width(72.dp)
                .height(5.dp)
        )
        Text(
            text = shortStatusText(progress, now),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium
        )
    }
}

@Composable
private fun wordStatusText(progress: WordProgress, now: Instant): String {
    if (progress.growthLevel == 0) {
        return stringResource(R.string.new_word_status)
    }
    if (!progress.isFullyGrown) {
        return growthText(progress.growthLevel)
    }
    if (progress.isReady(now)) {
        return stringResource(R.string.ready_to_review)
    }
    return nextReviewText(progress.hoursUntilReview(now))
}

@Composable
private fun shortStatusText(progress: WordProgress, now: Instant): String {
    if (progress.growthLevel == 0) {
        return stringResource(R.string.new_word_status)
    }
    if (!progress.isFullyGrown) {
        return stringResource(R.string.short_growth, progress.growthLevel, FULLY_GROWN_LEVEL)
    }
    if (progress.isReady(now)) {
        return stringResource(R.string.ready)
    }
    val hoursLeft = progress.hoursUntilReview(now)
    if (hoursLeft < HOURS_PER_DAY) {
        return pluralStringResource(R.plurals.in_hours, hoursLeft, hoursLeft)
    }
    return pluralStringResource(R.plurals.in_days, fullDays(hoursLeft), fullDays(hoursLeft))
}

@Composable
fun growthText(growthLevel: Int): String {
    if (growthLevel < FULLY_GROWN_LEVEL) {
        return stringResource(R.string.growth, growthLevel, FULLY_GROWN_LEVEL)
    }
    return stringResource(R.string.fully_grown)
}

@Composable
private fun nextReviewText(hoursLeft: Int): String {
    if (hoursLeft < HOURS_PER_DAY) {
        return pluralStringResource(R.plurals.next_review_in_hours, hoursLeft, hoursLeft)
    }
    return pluralStringResource(R.plurals.next_review_in_days, fullDays(hoursLeft), fullDays(hoursLeft))
}

private fun fullDays(hours: Int): Int {
    return (hours / HOURS_PER_DAY.toFloat()).roundToInt()
}
