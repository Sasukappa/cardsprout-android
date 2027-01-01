package com.cardsprout.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

private const val SLIDE_MILLIS = 280

@Composable
fun SessionScreen(viewModel: AppViewModel, data: AppData, session: LearningSession) {
    val step = session.step
    val speaker = rememberSpeaker(session.deck.language)
    val scrollState = rememberScrollState()
    val focusManager = LocalFocusManager.current

    LaunchedEffect(step, speaker.voiceState, data.isSoundOn) {
        val text = textToSpeak(step, session.kind)
        if (!data.isSoundOn) {
            speaker.stop()
        } else if (text != null) {
            speaker.speak(text)
        }
    }

    ScrollingPage(
        title = session.deck.name,
        onBack = { viewModel.goBack() },
        actions = { SoundButton(data.isSoundOn, onClick = { viewModel.switchSound() }) },
        scrollState = scrollState
    ) {
        SessionGoal(data.dailyGoal)
        AnimatedContent(
            targetState = step,
            transitionSpec = { slideToNextCard() },
            label = "card",
            contentKey = { shownStep -> cardKey(shownStep) }
        ) { shownStep ->
            LaunchedEffect(Unit) {
                if (shownStep !is LearningStep.Typing) {
                    focusManager.clearFocus()
                }
                scrollState.scrollTo(0)
            }
            when (shownStep) {
                is LearningStep.Teaching -> TeachingContent(
                    word = shownStep.word,
                    speaker = speaker,
                    isSoundOn = data.isSoundOn,
                    onContinue = { session.continueFrom(shownStep) }
                )
                is LearningStep.Question -> QuestionContent(session, shownStep)
                is LearningStep.Finished -> FinishedContent(
                    result = shownStep,
                    ranOutOfLives = session.livesLeft == 0,
                    onContinue = { viewModel.goBack() }
                )
            }
        }
    }
}

private fun textToSpeak(step: LearningStep, kind: SessionKind): String? {
    if (step is LearningStep.Teaching) {
        return step.word.text
    }
    if (step is LearningStep.Question && step.score == RIGHT_SCORE && kind != SessionKind.SPEED_REVIEW) {
        return step.word.text
    }
    return null
}

private fun cardKey(step: LearningStep): Any {
    return when (step) {
        is LearningStep.Teaching -> step.word.text
        is LearningStep.Question -> step.number
        is LearningStep.Finished -> step
    }
}

private fun slideToNextCard(): ContentTransform {
    val enter = slideInHorizontally(tween(SLIDE_MILLIS)) { width -> width / 3 } + fadeIn(tween(SLIDE_MILLIS))
    val exit = slideOutHorizontally(tween(SLIDE_MILLIS)) { width -> -width / 3 } + fadeOut(tween(SLIDE_MILLIS / 2))
    return ContentTransform(enter, exit, sizeTransform = SizeTransform(clip = false))
}

@Composable
private fun SoundButton(isSoundOn: Boolean, onClick: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    var icon = R.drawable.sound_off
    var description = stringResource(R.string.turn_sound_on)
    if (isSoundOn) {
        icon = R.drawable.sound_on
        description = stringResource(R.string.turn_sound_off)
    }

    BarButton(
        icon = icon,
        description = description,
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
            onClick()
        }
    )
}

@Composable
private fun TeachingContent(word: Word, speaker: Speaker, isSoundOn: Boolean, onContinue: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        AppCard(Modifier.animateContentSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 36.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                WordHeading(word.text, MaterialTheme.typography.displaySmall)
                Text(
                    text = word.translation,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleMedium
                )
                if (isSoundOn) {
                    PlayButton(speaker, onClick = { speaker.speak(word.text) })
                }
            }
        }
        PrimaryButton(stringResource(R.string.continue_button), onContinue)
    }
}

@Composable
private fun PlayButton(speaker: Speaker, onClick: () -> Unit) {
    if (speaker.voiceState == VoiceState.MISSING) {
        MutedText(
            text = stringResource(R.string.no_voice, languageName(speaker.language)),
            modifier = Modifier.padding(top = 12.dp),
            textAlign = TextAlign.Center
        )
        return
    }

    FilledTonalIconButton(
        onClick = onClick,
        modifier = Modifier
            .padding(top = 12.dp)
            .size(56.dp),
        enabled = speaker.voiceState == VoiceState.READY
    ) {
        Icon(painterResource(R.drawable.sound_on), stringResource(R.string.play_word))
    }
}

@Composable
private fun FinishedContent(result: LearningStep.Finished, ranOutOfLives: Boolean, onContinue: () -> Unit) {
    var title = stringResource(R.string.session_finished)
    var icon = R.drawable.check
    var iconColors = LocalAppColors.current.right
    if (ranOutOfLives) {
        title = stringResource(R.string.no_lives_left)
        icon = R.drawable.heart
        iconColors = LocalAppColors.current.wrong
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        AppCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 36.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = null,
                    modifier = Modifier
                        .size(64.dp)
                        .background(iconColors.container, CircleShape)
                        .padding(16.dp),
                    tint = iconColors.border
                )
                Text(title, textAlign = TextAlign.Center, style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = pluralStringResource(
                        R.plurals.right_answers,
                        result.answers,
                        result.rightAnswers,
                        result.answers
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge
                )
                Pill(
                    text = stringResource(R.string.points_earned, result.points),
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
        }
        PrimaryButton(stringResource(R.string.continue_button), onContinue)
    }
}
