package com.woofspeak.app

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

sealed interface Phase {
    data object Idle : Phase
    data object Listening : Phase
    data class Translating(val message: String) : Phase
    data class Result(val result: TranslationResult) : Phase
    data class Error(val message: String) : Phase
}

data class HistoryItem(val time: Long, val dog: String, val emoji: String, val title: String, val phrase: String)

data class UiState(
    val phase: Phase = Phase.Idle,
    val level: Float = 0f,
    val dogName: String = "Buddy",
    val history: List<HistoryItem> = emptyList(),
    val showIntro: Boolean = false
)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("woof", Context.MODE_PRIVATE)
    private val _ui = MutableStateFlow(
        UiState(
            dogName = prefs.getString("dog", "Buddy") ?: "Buddy",
            history = loadHistory(),
            showIntro = !prefs.getBoolean("intro_seen", false)
        )
    )
    val ui: StateFlow<UiState> = _ui.asStateFlow()
    private var job: Job? = null
    private var lastPhrase: String? = null

    fun start() {
        if (job?.isActive == true) return
        job = viewModelScope.launch {
            try {
                _ui.update { it.copy(phase = Phase.Listening, level = 0f) }
                val pcm = Listener.record(5) { lv -> _ui.update { s -> s.copy(level = lv) } }
                _ui.update { it.copy(level = 0f) }
                val features = BarkAnalyzer.analyze(pcm)
                for (m in Translator.thinking) {
                    _ui.update { it.copy(phase = Phase.Translating(m)) }
                    delay(450)
                }
                val res = Translator.translate(features, lastPhrase)
                lastPhrase = res.phrase
                _ui.update { s ->
                    val hist = if (res.mood == Mood.SILENCE) s.history else
                        (listOf(HistoryItem(System.currentTimeMillis(), s.dogName, res.mood.emoji, res.mood.title, res.phrase)) + s.history).take(30)
                    if (hist !== s.history) saveHistory(hist)
                    s.copy(phase = Phase.Result(res), history = hist)
                }
            } catch (e: CancellationException) {
                _ui.update { it.copy(phase = Phase.Idle, level = 0f) }
                throw e
            } catch (e: Exception) {
                _ui.update { it.copy(phase = Phase.Error("Couldn't use the microphone. Is another app using it?"), level = 0f) }
            }
        }
    }

    fun cancel() { job?.cancel() }
    fun reset() { _ui.update { it.copy(phase = Phase.Idle) } }

    fun setName(name: String) {
        prefs.edit().putString("dog", name).apply()
        _ui.update { it.copy(dogName = name) }
    }

    fun introSeen() {
        prefs.edit().putBoolean("intro_seen", true).apply()
        _ui.update { it.copy(showIntro = false) }
    }

    fun clearHistory() { saveHistory(emptyList()); _ui.update { it.copy(history = emptyList()) } }

    private fun saveHistory(list: List<HistoryItem>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("t", it.time).put("d", it.dog).put("e", it.emoji).put("m", it.title).put("p", it.phrase))
        }
        prefs.edit().putString("history", arr.toString()).apply()
    }

    private fun loadHistory(): List<HistoryItem> = runCatching {
        val arr = JSONArray(prefs.getString("history", "[]"))
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            HistoryItem(o.getLong("t"), o.getString("d"), o.getString("e"), o.getString("m"), o.getString("p"))
        }
    }.getOrDefault(emptyList())
}
