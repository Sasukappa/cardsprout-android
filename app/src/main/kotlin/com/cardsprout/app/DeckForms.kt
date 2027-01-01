package com.cardsprout.app

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction

@Composable
fun DeckFormScreen(viewModel: AppViewModel, deck: Deck?) {
    var name by rememberSaveable { mutableStateOf(deck?.name.orEmpty()) }
    var language by rememberSaveable { mutableStateOf(deck?.language.orEmpty()) }
    var isAskingToDelete by rememberSaveable { mutableStateOf(false) }
    val isNameUsed = viewModel.isDeckNameUsed(name, exceptDeck = deck?.name)

    var title = stringResource(R.string.edit_deck)
    if (deck == null) {
        title = stringResource(R.string.new_deck)
    }
    var nameError: String? = null
    if (isNameUsed) {
        nameError = stringResource(R.string.deck_name_used)
    }

    ScrollingPage(title, onBack = { viewModel.goBack() }) {
        FormField(
            label = stringResource(R.string.deck_name),
            value = name,
            onValueChange = { newName -> name = newName },
            errorText = nameError
        )
        LanguageField(language, onChoose = { chosenLanguage -> language = chosenLanguage })
        PrimaryButton(
            text = stringResource(R.string.save),
            onClick = { viewModel.saveDeck(deck?.name, name, language) },
            enabled = name.isNotBlank() && language.isNotEmpty() && !isNameUsed
        )
        if (deck != null) {
            SecondaryButton(
                text = stringResource(R.string.delete_deck),
                onClick = { isAskingToDelete = true },
                color = MaterialTheme.colorScheme.error
            )
        }
    }

    if (deck != null && isAskingToDelete) {
        DeleteDeckDialog(
            deckName = deck.name,
            onDelete = { viewModel.deleteDeck(deck.name) },
            onCancel = { isAskingToDelete = false }
        )
    }
}

@Composable
fun WordFormScreen(viewModel: AppViewModel, deck: Deck, word: Word?) {
    var text by rememberSaveable { mutableStateOf(word?.text.orEmpty()) }
    var translation by rememberSaveable { mutableStateOf(word?.translation.orEmpty()) }
    val textFocus = remember { FocusRequester() }
    val translationFocus = remember { FocusRequester() }
    val isWordUsed = viewModel.isWordUsed(deck.name, text, exceptWord = word?.text)
    val canSave = text.isNotBlank() && translation.isNotBlank() && !isWordUsed

    var title = stringResource(R.string.edit_word)
    var saveText = stringResource(R.string.save)
    if (word == null) {
        title = stringResource(R.string.add_word)
        saveText = stringResource(R.string.add_word)
    }
    var wordError: String? = null
    if (isWordUsed) {
        wordError = stringResource(R.string.word_used)
    }

    fun save() {
        if (!canSave) {
            return
        }
        viewModel.saveWord(deck.name, word?.text, text, translation)
        if (word == null) {
            text = ""
            translation = ""
            textFocus.requestFocus()
        } else {
            viewModel.goBack()
        }
    }

    if (word == null) {
        LaunchedEffect(Unit) {
            textFocus.requestFocus()
        }
    }

    ScrollingPage(title, onBack = { viewModel.goBack() }) {
        FormField(
            label = stringResource(R.string.word_in_language, languageName(deck.language)),
            value = text,
            onValueChange = { newText -> text = newText },
            modifier = Modifier.focusRequester(textFocus),
            errorText = wordError,
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { translationFocus.requestFocus() })
        )
        FormField(
            label = stringResource(R.string.meaning),
            value = translation,
            onValueChange = { newTranslation -> translation = newTranslation },
            modifier = Modifier.focusRequester(translationFocus),
            keyboardActions = KeyboardActions(onDone = { save() })
        )
        PrimaryButton(saveText, onClick = { save() }, enabled = canSave)
        if (word == null) {
            MutedText(stringResource(R.string.words_in_deck, deck.words.size))
        } else {
            SecondaryButton(
                text = stringResource(R.string.delete_word),
                onClick = { viewModel.deleteWord(deck.name, word.text) },
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun FormField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    errorText: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        textStyle = MaterialTheme.typography.titleMedium,
        label = { Text(label) },
        supportingText = {
            if (errorText != null) {
                Text(errorText)
            }
        },
        isError = errorText != null,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = true,
        shape = ControlShape
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LanguageField(language: String, onChoose: (String) -> Unit) {
    var isOpen by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(expanded = isOpen, onExpandedChange = { shouldOpen -> isOpen = shouldOpen }) {
        OutlinedTextField(
            value = languageName(language),
            onValueChange = {},
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            readOnly = true,
            textStyle = MaterialTheme.typography.titleMedium,
            label = { Text(stringResource(R.string.deck_language)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(isOpen) },
            singleLine = true,
            shape = ControlShape
        )
        ExposedDropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            deckLanguages.forEach { choice ->
                DropdownMenuItem(
                    text = { Text(languageName(choice), style = MaterialTheme.typography.bodyLarge) },
                    onClick = {
                        onChoose(choice)
                        isOpen = false
                    }
                )
            }
        }
    }
}

@Composable
private fun DeleteDeckDialog(deckName: String, onDelete: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.delete_deck_question, deckName)) },
        text = { Text(stringResource(R.string.delete_deck_warning), style = MaterialTheme.typography.bodyLarge) },
        confirmButton = {
            TextButton(onClick = onDelete) {
                Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
