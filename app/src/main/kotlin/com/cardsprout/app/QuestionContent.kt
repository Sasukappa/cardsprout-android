package com.cardsprout.app

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private const val RIGHT_ANSWER_PAUSE_MILLIS = 500L
private const val WRONG_ANSWER_PAUSE_MILLIS = 800L
private const val COUNTDOWN_STEP_MILLIS = 100
private const val PULSE_MILLIS = 450
private const val SHAKE_MILLIS = 320
private const val POP_MILLIS = 260
private const val FADED_OPTION_ALPHA = 0.45f

@Composable
fun QuestionContent(session: LearningSession, question: LearningStep.Question) {
    val language = languageName(session.deck.language)
    val haptics = LocalHapticFeedback.current
    val score = question.score

    if (score != null) {
        LaunchedEffect(question) {
            haptics.performHapticFeedback(hapticFor(score))
            if (score == RIGHT_SCORE) {
                delay(RIGHT_ANSWER_PAUSE_MILLIS)
            } else {
                delay(WRONG_ANSWER_PAUSE_MILLIS)
            }
            session.continueFrom(question)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        AppCard(containerColor = pulsingCardColor(score)) {
            Column(Modifier.padding(20.dp)) {
                if (session.kind == SessionKind.SPEED_REVIEW) {
                    SpeedStatus(session.livesLeft, question, onTimeUp = { session.runOutOfTime(question) })
                } else {
                    GrowthStatus(question.word.progress.growthLevel)
                }
                WordHeading(
                    text = question.word.translation,
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.padding(vertical = 28.dp)
                )
            }
            InstructionStrip(question, language)
        }
        when (question) {
            is LearningStep.MultipleChoice -> {
                OptionGrid(question, onChoose = { option -> session.chooseOption(option) })
            }
            is LearningStep.Typing -> {
                TypingInput(question, language, onSubmit = { typedText -> session.submitTypedAnswer(typedText) })
            }
        }
    }
}

private fun hapticFor(score: Double): HapticFeedbackType {
    return when (score) {
        RIGHT_SCORE -> HapticFeedbackType.Confirm
        WRONG_SCORE -> HapticFeedbackType.Reject
        else -> HapticFeedbackType.ContextClick
    }
}

@Composable
private fun answerColors(score: Double): AnswerColors {
    return when (score) {
        RIGHT_SCORE -> LocalAppColors.current.right
        WRONG_SCORE -> LocalAppColors.current.wrong
        else -> LocalAppColors.current.almost
    }
}

@Composable
private fun pulsingCardColor(score: Double?): Color {
    val restingColor = MaterialTheme.colorScheme.surface
    if (score == null) {
        return restingColor
    }

    val pulse = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        pulse.animateTo(
            targetValue = 0f,
            animationSpec = keyframes {
                durationMillis = PULSE_MILLIS
                1f at 90
            }
        )
    }
    return lerp(restingColor, answerColors(score).container, pulse.value)
}

@Composable
private fun GrowthStatus(growthLevel: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GrowthBar(growthLevel)
        Text(
            text = growthText(growthLevel),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium
        )
    }
}

@Composable
private fun SpeedStatus(livesLeft: Int, question: LearningStep.Question, onTimeUp: () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Countdown(question, onTimeUp, Modifier.weight(1f))
        Lives(livesLeft)
    }
}

@Composable
private fun Countdown(question: LearningStep.Question, onTimeUp: () -> Unit, modifier: Modifier) {
    var timeLeft by remember { mutableFloatStateOf(1f) }

    LaunchedEffect(question) {
        while (question.score == null && timeLeft > 0) {
            delay(COUNTDOWN_STEP_MILLIS.toLong())
            timeLeft -= COUNTDOWN_STEP_MILLIS / (SPEED_REVIEW_SECONDS * 1000f)
        }
        onTimeUp()
    }
    ProgressBar(
        progress = timeLeft,
        color = MaterialTheme.colorScheme.secondary,
        modifier = modifier,
        animationSpec = tween(COUNTDOWN_STEP_MILLIS, easing = LinearEasing)
    )
}

@Composable
private fun Lives(livesLeft: Int) {
    val description = pluralStringResource(R.plurals.lives_left, livesLeft, livesLeft)
    Row(Modifier.clearAndSetSemantics { contentDescription = description }) {
        repeat(SPEED_REVIEW_LIVES) { index ->
            var targetColor = MaterialTheme.colorScheme.surfaceContainerHighest
            if (index < livesLeft) {
                targetColor = LocalAppColors.current.wrong.border
            }
            val color by animateColorAsState(targetColor, label = "life")
            Icon(
                painter = painterResource(R.drawable.heart),
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = color
            )
        }
    }
}

@Composable
private fun InstructionStrip(question: LearningStep.Question, language: String) {
    var targetBackground = MaterialTheme.colorScheme.secondaryContainer
    var targetText = MaterialTheme.colorScheme.onSecondaryContainer
    val score = question.score
    if (score != null) {
        targetBackground = answerColors(score).container
        targetText = answerColors(score).content
    }
    val backgroundColor by animateColorAsState(targetBackground, label = "strip")
    val textColor by animateColorAsState(targetText, label = "strip text")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(backgroundColor)
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (score != null) {
            Icon(
                painter = painterResource(iconFor(score)),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = textColor
            )
        }
        Text(
            text = instructionText(question, language),
            color = textColor,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

private fun iconFor(score: Double): Int {
    return when (score) {
        RIGHT_SCORE -> R.drawable.check
        WRONG_SCORE -> R.drawable.close
        else -> R.drawable.almost
    }
}

@Composable
private fun instructionText(question: LearningStep.Question, language: String): String {
    val score = question.score
    if (score == RIGHT_SCORE) {
        return stringResource(R.string.right_answer)
    }
    if (score == WRONG_SCORE) {
        if (question is LearningStep.MultipleChoice && question.chosenOption == null) {
            return stringResource(R.string.time_is_up)
        }
        return stringResource(R.string.wrong_answer)
    }
    if (score != null) {
        return stringResource(R.string.almost_right_answer)
    }
    if (question is LearningStep.Typing) {
        return stringResource(R.string.type_the_word, language)
    }
    return stringResource(R.string.pick_the_word, language)
}

@Composable
private fun OptionGrid(question: LearningStep.MultipleChoice, onChoose: (String) -> Unit) {
    Layout(
        content = {
            question.options.forEach { option ->
                OptionButton(option, question, onClick = { onChoose(option) })
            }
        }
    ) { options, constraints ->
        val spacing = 12.dp.roundToPx()
        var optionsPerRow = 2
        var optionWidth = (constraints.maxWidth - spacing) / 2
        if (options.any { option -> option.minIntrinsicWidth(constraints.maxHeight) > optionWidth }) {
            optionsPerRow = 1
            optionWidth = constraints.maxWidth
        }

        val rows = options.chunked(optionsPerRow).map { rowOptions ->
            val rowHeight = rowOptions.maxOf { option -> option.maxIntrinsicHeight(optionWidth) }
            rowOptions.map { option -> option.measure(Constraints.fixed(optionWidth, rowHeight)) }
        }
        val height = rows.sumOf { row -> row.first().height } + spacing * (rows.size - 1)
        layout(constraints.maxWidth, height) {
            var top = 0
            rows.forEach { row ->
                row.forEachIndexed { column, option -> option.placeRelative(column * (optionWidth + spacing), top) }
                top += row.first().height + spacing
            }
        }
    }
}

@Composable
private fun OptionButton(option: String, question: LearningStep.MultipleChoice, onClick: () -> Unit) {
    val isAnswered = question.score != null
    val isRightOption = isAnswered && option == question.word.text
    val isWrongChoice = option == question.chosenOption && !isRightOption
    var colors = AnswerColors(
        container = MaterialTheme.colorScheme.surface,
        border = MaterialTheme.colorScheme.outline,
        content = MaterialTheme.colorScheme.onSurface
    )
    var icon: Int? = null
    var targetAlpha = 1f
    if (isRightOption) {
        colors = LocalAppColors.current.right
        icon = R.drawable.check
    } else if (isWrongChoice) {
        colors = LocalAppColors.current.wrong
        icon = R.drawable.close
    } else if (isAnswered) {
        targetAlpha = FADED_OPTION_ALPHA
    }
    val containerColor by animateColorAsState(colors.container, label = "option")
    val borderColor by animateColorAsState(colors.border, label = "option border")
    val alpha by animateFloatAsState(targetAlpha, label = "option alpha")
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        onClick = onClick,
        modifier = Modifier
            .offset(x = shakeOffset(isWrongChoice))
            .scale(popScale(isRightOption) * pressScale(interactionSource))
            .alpha(alpha)
            .semantics { role = Role.Button },
        enabled = !isAnswered,
        shape = ControlShape,
        color = containerColor,
        contentColor = colors.content,
        border = BorderStroke(1.dp, borderColor),
        interactionSource = interactionSource
    ) {
        Box {
            Text(
                text = option,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 12.dp, vertical = 28.dp),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium
            )
            if (icon != null) {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = null,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun shakeOffset(isWrong: Boolean): Dp {
    val offset = remember { Animatable(0f) }
    LaunchedEffect(isWrong) {
        if (isWrong) {
            offset.animateTo(
                targetValue = 0f,
                animationSpec = keyframes {
                    durationMillis = SHAKE_MILLIS
                    8f at 50
                    -8f at 120
                    5f at 190
                    -3f at 260
                }
            )
        }
    }
    return offset.value.dp
}

@Composable
private fun popScale(isRight: Boolean): Float {
    val scale = remember { Animatable(1f) }
    LaunchedEffect(isRight) {
        if (isRight) {
            scale.animateTo(
                targetValue = 1f,
                animationSpec = keyframes {
                    durationMillis = POP_MILLIS
                    1.04f at 100
                }
            )
        }
    }
    return scale.value
}

@Composable
private fun TypingInput(question: LearningStep.Typing, language: String, onSubmit: (String) -> Unit) {
    var typedText by rememberSaveable { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    var borderColor = MaterialTheme.colorScheme.outline
    if (question.score != null) {
        borderColor = answerColors(question.score).border
    }

    LaunchedEffect(Unit) {
        waitForLayout()
        focusRequester.requestFocus()
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        OutlinedTextField(
            value = typedText,
            onValueChange = { newText ->
                if (question.score == null) {
                    typedText = newText
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .offset(x = shakeOffset(question.score == WRONG_SCORE))
                .focusRequester(focusRequester),
            textStyle = MaterialTheme.typography.titleMedium,
            label = { Text(stringResource(R.string.typed_answer_label, question.word.translation, language)) },
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(
                onDone = {
                    if (typedText.isNotBlank()) {
                        onSubmit(typedText)
                    }
                }
            ),
            singleLine = true,
            shape = ControlShape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = borderColor,
                unfocusedBorderColor = borderColor
            )
        )

        var buttonText = stringResource(R.string.check_button)
        if (typedText.isBlank()) {
            buttonText = stringResource(R.string.do_not_know_button)
        }
        PrimaryButton(buttonText, onClick = { onSubmit(typedText) })
    }
}

private suspend fun waitForLayout() {
    withFrameNanos {}
}
