package com.cardsprout.app

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import java.time.LocalDate

private const val JSON_TYPE = "application/json"

private val importTypes = arrayOf(JSON_TYPE, "text/plain", "application/octet-stream")

@Composable
fun AppScreen(viewModel: AppViewModel) {
    val contentResolver = LocalContext.current.applicationContext.contentResolver
    val exportLauncher = rememberLauncherForActivityResult(CreateDocument(JSON_TYPE)) { uri ->
        if (uri != null) {
            viewModel.exportBackup { text -> writeDocument(contentResolver, uri, text) }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) {
            viewModel.importBackup { readDocument(contentResolver, uri) }
        }
    }

    val wordListState = rememberLazyListState()
    val data = viewModel.data
    if (data == null) {
        return
    }

    BackHandler(enabled = viewModel.screen != Screen.Home) {
        viewModel.goBack()
    }
    when (val screen = viewModel.screen) {
        Screen.Home -> {
            LaunchedEffect(Unit) {
                wordListState.requestScrollToItem(0)
            }
            HomeScreen(viewModel, data)
        }
        Screen.Settings -> SettingsScreen(
            viewModel = viewModel,
            data = data,
            onExport = { exportLauncher.launch("cardsprout-${LocalDate.now()}.json") },
            onImport = { importLauncher.launch(importTypes) }
        )
        is Screen.DeckPage -> DeckScreen(viewModel, data.deck(screen.deckName), wordListState)
        is Screen.DeckForm -> {
            DeckFormScreen(viewModel, data.decks.find { deck -> deck.name == screen.deckName })
        }
        is Screen.WordForm -> {
            val deck = data.deck(screen.deckName)
            WordFormScreen(viewModel, deck, deck.words.find { word -> word.text == screen.wordText })
        }
        is Screen.Session -> SessionScreen(viewModel, data, screen.session)
    }
}
