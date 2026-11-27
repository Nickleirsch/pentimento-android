package com.nickleirsch.pentimento.speech

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Reads the poem aloud a line at a time, reporting which line is currently in the air so
 * the page can follow along. Line breaks are read as breaks. A stanza gap gets a longer
 * pause than a line ending, which is most of what makes a poem sound like a poem.
 */
class Reader(context: Context) {

    private val appContext = context.applicationContext

    private val _currentLine = MutableStateFlow(-1)
    val currentLine: StateFlow<Int> = _currentLine.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private var engine: TextToSpeech? = null
    private var lastLines: List<String> = emptyList()

    init {
        engine = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale.getDefault()
                engine?.setOnUtteranceProgressListener(listener)
                _isReady.value = true
            }
        }
    }

    private val listener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {
            utteranceId?.toIntOrNull()?.let { _currentLine.value = it }
            _isSpeaking.value = true
        }

        override fun onDone(utteranceId: String?) {
            val index = utteranceId?.toIntOrNull() ?: return
            if (index >= lastLines.lastIndex) {
                _isSpeaking.value = false
                _currentLine.value = -1
            }
        }

        @Deprecated("Required by the base class", ReplaceWith(""))
        override fun onError(utteranceId: String?) {
            _isSpeaking.value = false
        }
    }

    fun speak(lines: List<String>, startAt: Int = 0, rate: Float = 1f) {
        val tts = engine ?: return
        lastLines = lines
        tts.stop()
        tts.setSpeechRate(rate)
        var queueMode = TextToSpeech.QUEUE_FLUSH
        for (index in startAt..lines.lastIndex) {
            val line = lines[index]
            if (line.isBlank()) {
                // A stanza break is a beat of silence, and it still counts as a line.
                tts.playSilentUtterance(STANZA_PAUSE_MS, queueMode, index.toString())
            } else {
                tts.speak(line, queueMode, null, index.toString())
                tts.playSilentUtterance(LINE_PAUSE_MS, TextToSpeech.QUEUE_ADD, "pause-$index")
            }
            queueMode = TextToSpeech.QUEUE_ADD
        }
        _isSpeaking.value = true
    }

    fun stop() {
        engine?.stop()
        _isSpeaking.value = false
        _currentLine.value = -1
    }

    fun shutdown() {
        engine?.stop()
        engine?.shutdown()
        engine = null
        _isReady.value = false
    }

    private companion object {
        const val LINE_PAUSE_MS = 280L
        const val STANZA_PAUSE_MS = 650L
    }
}
