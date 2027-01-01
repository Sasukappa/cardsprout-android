package com.cardsprout.app

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import java.util.Locale
import java.util.MissingResourceException

enum class VoiceState { STARTING, READY, MISSING }

class Speaker(context: Context, val language: String) {

    var voiceState by mutableStateOf(VoiceState.STARTING)
        private set

    private val textToSpeech = TextToSpeech(context) { status -> onEngineStarted(status) }

    fun speak(text: String) {
        if (voiceState == VoiceState.READY) {
            textToSpeech.speak(text, TextToSpeech.QUEUE_FLUSH, null, text)
        }
    }

    fun stop() {
        textToSpeech.stop()
    }

    fun shutdown() {
        textToSpeech.shutdown()
    }

    private fun onEngineStarted(status: Int) {
        if (status == TextToSpeech.SUCCESS && selectOfflineVoice()) {
            voiceState = VoiceState.READY
        } else {
            voiceState = VoiceState.MISSING
        }
    }

    private fun selectOfflineVoice(): Boolean {
        val locale = Locale.forLanguageTag(language)
        if (textToSpeech.setLanguage(locale) < TextToSpeech.LANG_AVAILABLE) {
            return false
        }
        val defaultVoice = textToSpeech.voice
        if (defaultVoice == null || worksOffline(defaultVoice)) {
            return true
        }

        val offlineVoice = textToSpeech.voices.orEmpty().find { voice ->
            isSameLanguage(voice.locale, locale) && worksOffline(voice)
        }
        return offlineVoice != null && textToSpeech.setVoice(offlineVoice) == TextToSpeech.SUCCESS
    }

    private fun isSameLanguage(first: Locale, second: Locale): Boolean {
        try {
            return first.isO3Language == second.isO3Language
        } catch (error: MissingResourceException) {
            return false
        }
    }

    private fun worksOffline(voice: Voice): Boolean {
        return !voice.isNetworkConnectionRequired && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in voice.features
    }
}

@Composable
fun rememberSpeaker(language: String): Speaker {
    val context = LocalContext.current.applicationContext
    val speaker = remember(language) { Speaker(context, language) }
    DisposableEffect(speaker) {
        onDispose {
            speaker.shutdown()
        }
    }
    return speaker
}
