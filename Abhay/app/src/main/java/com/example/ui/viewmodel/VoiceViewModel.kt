package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AgroAiRepository
import com.example.data.local.LocalAgroRepository
import com.example.data.model.AppLanguage
import com.example.data.model.ChatMessage
import com.example.data.model.ChatTopic
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "VoiceViewModel"

class VoiceViewModel(
    private val aiRepository: AgroAiRepository,
    private val localRepository: LocalAgroRepository
) : ViewModel() {

    val messages: StateFlow<List<ChatMessage>> = localRepository.allMessages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedTopic = MutableStateFlow(ChatTopic.GENERAL)
    val selectedTopic: StateFlow<ChatTopic> = _selectedTopic.asStateFlow()

    private val _streamingReply = MutableStateFlow<String?>(null)
    val streamingReply: StateFlow<String?> = _streamingReply.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    fun selectTopic(topic: ChatTopic) {
        _selectedTopic.value = topic
    }

    fun sendQuestion(
        question: String,
        language: AppLanguage,
        onReplyComplete: (String) -> Unit = {}
    ) {
        val trimmed = question.trim()
        if (trimmed.isEmpty() || _isLoading.value) return

        viewModelScope.launch {
            _error.value = null
            _isLoading.value = true
            _streamingReply.value = ""

            val priorHistory = messages.value
            val topic = _selectedTopic.value
            localRepository.saveMessage(
                ChatMessage(
                    isUser = true,
                    languageCode = language.code,
                    topic = topic.name,
                    text = trimmed
                )
            )

            try {
                var finalReply = ""
                aiRepository.streamVoiceAnswer(
                    userMessage = trimmed,
                    history = priorHistory,
                    language = language,
                    topic = topic
                ).collect { accumulated ->
                    finalReply = accumulated
                    _streamingReply.value = accumulated
                }

                if (finalReply.isNotBlank()) {
                    localRepository.saveMessage(
                        ChatMessage(
                            isUser = false,
                            languageCode = language.code,
                            topic = topic.name,
                            text = finalReply
                        )
                    )
                    onReplyComplete(finalReply)
                } else {
                    _error.value = "No response received. Please try again."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Voice companion timed out", e)
                _error.value = "Request timed out. Please check your connection and try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Voice companion error", e)
                _error.value = e.localizedMessage ?: "Could not reach Agro Vision AI."
            } finally {
                _streamingReply.value = null
                _isLoading.value = false
            }
        }
    }

    fun clearError() {
        _error.value = null
    }

    fun clearChat() {
        viewModelScope.launch {
            localRepository.clearChat()
            _error.value = null
        }
    }
}
