package io.github.aedev.flow.data.customfeatures

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.aedev.flow.R
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Drives the AI dictionary popup. Tapping a word in the captions or the transcript drawer calls
 * [onWordTapped]; the lookup runs against the user's BYOK NVIDIA key and the selected model.
 *
 * A small history of resolved words lets the reader chain from a word into the sentence and back:
 * [goBack] pops to the previous word (the popup's back icon), [dismiss] clears everything.
 */
@HiltViewModel
class DictionaryViewModel
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val api: NvidiaApi,
        private val store: CustomFeaturesStore,
    ) : ViewModel() {
        private data class Entry(
            val tap: WordTap,
            val definition: WordDefinition,
        )

        private val history = mutableListOf<Entry>()

        private var lookupJob: Job? = null

        private val _state = MutableStateFlow(DictionaryUiState())

        /** What the popup renders right now. */
        val state: StateFlow<DictionaryUiState> = _state.asStateFlow()

        fun onWordTapped(tap: WordTap) {
            // Any word the reader taps can arrive wrapped in sentence punctuation ("running.",
            // "(hello)"); look the bare word up, but keep the full sentence as the context.
            val word = tap.word.normalizedWord()
            if (word.isBlank()) return
            lookupJob?.cancel()
            _state.update { it.copy(visible = true, isLoading = true, error = null) }
            lookupJob =
                viewModelScope.launch {
                    val apiKey = store.apiKey.first()
                    if (apiKey.isBlank()) {
                        _state.update {
                            it.copy(isLoading = false, error = context.getString(R.string.dictionary_no_key))
                        }
                        return@launch
                    }
                    val model = store.selectedModel.first()
                    val result = api.defineWord(word, tap.sentence, model, apiKey)
                    if (result is DefinitionResult.Success) {
                        history += Entry(tap.copy(word = word), result.definition)
                        val entry = history.last()
                        _state.update {
                            it.copy(
                                visible = true,
                                isLoading = false,
                                error = null,
                                current = entry.definition,
                                currentSentence = entry.tap.sentence,
                                canGoBack = history.size > 1,
                            )
                        }
                    } else {
                        _state.update {
                            it.copy(isLoading = false, error = context.getString(R.string.dictionary_error))
                        }
                    }
                }
        }

        fun goBack() {
            if (history.size <= 1) return
            history.removeAt(history.lastIndex)
            val entry = history.last()
            _state.update {
                it.copy(
                    current = entry.definition,
                    currentSentence = entry.tap.sentence,
                    canGoBack = history.size > 1,
                    error = null,
                )
            }
        }

        fun dismiss() {
            lookupJob?.cancel()
            history.clear()
            _state.value = DictionaryUiState()
        }
    }

private val SURROUNDING_PUNCTUATION = Regex("^[\\p{P}]+|[\\p{P}]+$")

/** Strips whitespace and any sentence punctuation wrapped around a tapped word. */
private fun String.normalizedWord(): String = trim().replace(SURROUNDING_PUNCTUATION, "")
