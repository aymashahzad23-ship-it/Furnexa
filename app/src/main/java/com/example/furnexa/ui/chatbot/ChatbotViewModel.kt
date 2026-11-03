package com.example.furnexa.ui.chatbot

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.furnexa.data.ChatbotRepository
import com.example.furnexa.data.ChatMessage
import com.example.furnexa.data.Furniture
import com.example.furnexa.data.MessageSender
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ChatbotViewModel(
    private val chatbotRepository: ChatbotRepository = ChatbotRepository(),
    private val recommendationService: RecommendationService = FastApiRecommendationService()
) : ViewModel() {

    private val _messages = MutableStateFlow<List<ChatMessage>>(
        listOf(
            ChatMessage(
                sender = MessageSender.ASSISTANT,
                text = "Hello! I am your Furnexa AI Assistant. Tell me about your room type, budget in PKR, preferred style, or colour preferences, and I'll recommend matching furniture from our catalogue!"
            )
        )
    )
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private var allFurniture: List<Furniture> = emptyList()

    init {
        fetchCatalog()
    }

    private fun fetchCatalog() {
        viewModelScope.launch {
            chatbotRepository.fetchCatalog().onSuccess { list ->
                allFurniture = list
            }
        }
    }

    fun sendMessage(query: String) {
        if (query.isBlank()) return

        val userMsg = ChatMessage(sender = MessageSender.USER, text = query.trim())
        _messages.value = _messages.value + userMsg

        viewModelScope.launch {
            _isLoading.value = true

            if (allFurniture.isEmpty()) {
                chatbotRepository.fetchCatalog().onSuccess { list ->
                    allFurniture = list
                }
            }

            val result = recommendationService.recommendAsync(
                query = query.trim(),
                catalog = allFurniture,
                roomType = "Living Room",
                style = "Modern",
                budget = 150000
            )

            val responseMsg = ChatMessage(
                sender = MessageSender.ASSISTANT,
                text = result.responseText,
                recommendedItems = result.recommendedItems
            )
            _messages.value = _messages.value + responseNavMsg(responseMsg)
            _isLoading.value = false
        }
    }

    private fun responseNavMsg(msg: ChatMessage) = msg

    fun clearChat() {
        _messages.value = listOf(
            ChatMessage(
                sender = MessageSender.ASSISTANT,
                text = "Conversation cleared. How else can I help you find furniture today?"
            )
        )
    }
}
