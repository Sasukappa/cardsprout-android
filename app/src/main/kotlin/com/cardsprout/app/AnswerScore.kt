package com.cardsprout.app

import java.text.Normalizer

const val RIGHT_SCORE = 1.0
const val WRONG_SCORE = 0.0

private const val LOWEST_SCORE_WITH_TYPOS = 0.5

private val textInBrackets = Regex("""\([^)]*\)""")
private val punctuationExceptApostrophe = Regex("""(?!')[\p{P}\p{S}]""")
private val whitespace = Regex("""\s+""")

fun scoreTypedAnswer(typedText: String, rightAnswer: String): Double {
    val typed = simplify(typedText)
    if (typed.isEmpty()) {
        return WRONG_SCORE
    }

    val acceptedAnswers = rightAnswer
        .replace(textInBrackets, "")
        .split(',', ';', '/')
        .plus(rightAnswer)
        .map { answer -> simplify(answer) }
    return acceptedAnswers.maxOf { answer -> scoreAgainst(answer, typed) }
}

private fun simplify(text: String): String {
    return Normalizer.normalize(text, Normalizer.Form.NFKC)
        .replace('\u2019', '\'')
        .replace(punctuationExceptApostrophe, "")
        .replace(whitespace, " ")
        .trim()
        .lowercase()
}

private fun scoreAgainst(answer: String, typed: String): Double {
    if (typed == answer) {
        return RIGHT_SCORE
    }

    val allowedMistakes = typed.length * toleranceFor(typed.length)
    val mistakes = levenshteinDistance(typed, answer)
    if (mistakes > allowedMistakes) {
        return WRONG_SCORE
    }

    var score = 0.9 * (allowedMistakes - mistakes) / allowedMistakes
    if (answer.startsWith(typed.first())) {
        score += 0.1
    }
    if (score < LOWEST_SCORE_WITH_TYPOS) {
        return WRONG_SCORE
    }
    return score
}

private fun toleranceFor(typedLength: Int): Double {
    if (typedLength < 3) {
        return 1.0
    }
    if (typedLength > 18) {
        return 0.5
    }
    return 1.1 - typedLength / 33.0
}

private fun levenshteinDistance(first: String, second: String): Int {
    var previousRow = IntArray(second.length + 1) { column -> column }
    for (row in 1..first.length) {
        val currentRow = IntArray(second.length + 1)
        currentRow[0] = row
        for (column in 1..second.length) {
            var replaceCost = previousRow[column - 1]
            if (first[row - 1] != second[column - 1]) {
                replaceCost += 1
            }
            val removeCost = previousRow[column] + 1
            val insertCost = currentRow[column - 1] + 1
            currentRow[column] = minOf(replaceCost, removeCost, insertCost)
        }
        previousRow = currentRow
    }
    return previousRow[second.length]
}
