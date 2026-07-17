package com.example

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.api.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class AppState {
    IDLE, LISTENING, THINKING, SPEAKING, ERROR
}

class VoiceAssistantViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(AppState.IDLE)
    val uiState = _uiState.asStateFlow()

    private val _message = MutableStateFlow("")
    val message = _message.asStateFlow()
    
    private val _responseToSpeak = MutableStateFlow<String?>(null)
    val responseToSpeak = _responseToSpeak.asStateFlow()

    fun startListening() {
        _uiState.value = AppState.LISTENING
        _message.value = "در حال گوش دادن..."
    }
    
    fun onSpeechResult(text: String) {
        if (text.isBlank()) {
            _uiState.value = AppState.IDLE
            _message.value = "چیزی نشنیدم. دوباره امتحان کنید."
            return
        }
        
        _uiState.value = AppState.THINKING
        _message.value = "در حال فکر کردن..."
        
        viewModelScope.launch {
            try {
                val apiKey = BuildConfig.GEMINI_API_KEY
                val request = GenerateContentRequest(
                    contents = listOf(Content(parts = listOf(Part(text = text)))),
                    systemInstruction = Content(parts = listOf(Part(text = "شما یک دستیار صوتی هوشمند به زبان فارسی هستید. به کاربر پاسخ‌های کوتاه، مفید و صمیمی به زبان فارسی بدهید تا با صدای ماشینی خوانده شوند.")))
                )
                val response = RetrofitClient.service.generateContent(apiKey, request)
                val responseText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text ?: "پاسخی دریافت نشد."
                
                _uiState.value = AppState.SPEAKING
                _message.value = responseText
                _responseToSpeak.value = responseText
            } catch (e: Exception) {
                _uiState.value = AppState.ERROR
                _message.value = "خطا رخ داد: ${e.message}"
            }
        }
    }
    
    fun onSpeechError(error: String) {
        _uiState.value = AppState.ERROR
        _message.value = error
    }
    
    fun onSpeakingFinished() {
        _uiState.value = AppState.IDLE
        _responseToSpeak.value = null
    }
}
