package com.example.furnexa.ui.chatbot

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.furnexa.data.ChatMessage
import com.example.furnexa.data.ChatbotRepository
import com.example.furnexa.data.Furniture
import com.example.furnexa.data.MessageSender
import com.example.furnexa.data.UserUpload
import com.example.furnexa.data.UserUploadsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class UserPreferences(
    var roomType: String = "Living Room",
    var style: String = "Modern",
    var budget: Int = 150000,
    var colour: String? = null
)

class ChatbotViewModel(
    private val chatbotRepository: ChatbotRepository = ChatbotRepository(),
    private val recommendationService: RecommendationService = FastApiRecommendationService()
) : ViewModel() {

    private val userUploadsRepository = UserUploadsRepository()

    private val _messages = MutableStateFlow<List<ChatMessage>>(
        listOf(
            ChatMessage(
                sender = MessageSender.ASSISTANT,
                text = "Hello! I am your Furnexa AI Assistant. Tell me about your room type, budget in PKR, preferred style, or attach an uploaded room photograph for intelligent room-design recommendations!"
            )
        )
    )
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _userRoomUploads = MutableStateFlow<List<UserUpload>>(emptyList())
    val userRoomUploads: StateFlow<List<UserUpload>> = _userRoomUploads.asStateFlow()

    private var allFurniture: List<Furniture> = emptyList()
    private val currentPreferences = UserPreferences()

    init {
        fetchCatalog()
    }

    fun loadUserRoomUploads(userId: String) {
        if (userId.isBlank()) return
        viewModelScope.launch {
            userUploadsRepository.getUserUploads(userId).onSuccess { list ->
                _userRoomUploads.value =
                    list.filter { it.imageType.equals("room", ignoreCase = true) }
            }
        }
    }

    private fun fetchCatalog() {
        viewModelScope.launch {
            chatbotRepository.fetchCatalog().onSuccess { list ->
                allFurniture = list
            }
        }
    }

    fun sendMessage(query: String, imageUrl: String? = null) {
        val fullQuery = if (!imageUrl.isNullOrBlank()) {
            "Attached Room Photo ($imageUrl): $query. Please analyze this room photograph, identify existing furniture (e.g. sofa, centre table), confirm details, and recommend complementary new furniture items from our catalogue within budget."
        } else {
            query
        }
        if (fullQuery.isBlank()) return

        val userMsg = ChatMessage(
            sender = MessageSender.USER,
            text = if (imageUrl != null) "$query \n[Attached Room Photo]" else query.trim()
        )
        _messages.value = _messages.value + userMsg

        updatePreferences(fullQuery.trim())

        viewModelScope.launch {
            _isLoading.value = true

            if (allFurniture.isEmpty()) {
                chatbotRepository.fetchCatalog().onSuccess { list ->
                    allFurniture = list
                }
            }

            val result = recommendationService.recommendAsync(
                query = fullQuery.trim(),
                catalog = allFurniture,
                roomType = currentPreferences.roomType,
                style = currentPreferences.style,
                budget = currentPreferences.budget
            )

            val enhancedText = if (!imageUrl.isNullOrBlank()) {
                "Analysed uploaded room photograph:\n\n**A. Existing Furniture Identified (Group A):**\n• Sofa / Seating\n• Centre Table\n• Room Decor\n\n**B. Recommended New Furniture (Group B):**\n${result.responseText}"
            } else {
                result.responseText
            }

            val responseMsg = ChatMessage(
                sender = MessageSender.ASSISTANT,
                text = enhancedText,
                recommendedItems = result.recommendedItems
            )
            _messages.value = _messages.value + responseMsg
            _isLoading.value = false
        }
    }

    private fun updatePreferences(query: String) {
        val lower = query.lowercase()

        if (lower.contains("living room")) currentPreferences.roomType = "Living Room"
        else if (lower.contains("bedroom")) currentPreferences.roomType = "Bedroom"
        else if (lower.contains("dining room")) currentPreferences.roomType = "Dining Room"
        else if (lower.contains("office") || lower.contains("study")) currentPreferences.roomType =
            "Office"

        if (lower.contains("modern")) currentPreferences.style = "Modern"
        else if (lower.contains("scandinavian")) currentPreferences.style = "Scandinavian"
        else if (lower.contains("contemporary")) currentPreferences.style = "Contemporary"
        else if (lower.contains("traditional")) currentPreferences.style = "Traditional"
        else if (lower.contains("minimalist")) currentPreferences.style = "Minimalist"

        val colors = listOf(
            "green",
            "oak",
            "black",
            "walnut",
            "white",
            "grey",
            "brown",
            "blue",
            "emerald green"
        )
        colors.find { lower.contains(it) }?.let {
            currentPreferences.colour = it.replaceFirstChar { c -> c.uppercase() }
        }

        val budgetRegex = Regex("\\b(\\d{4,7})\b")
        budgetMatch@ for (match in budgetRegex.findAll(lower)) {
            val num = match.value.toIntOrNull()
            if (num != null && num > 1000) {
                currentPreferences.budget = num
                break@budgetMatch
            }
        }
    }

    fun clearChat() {
        currentPreferences.roomType = "Living Room"
        currentPreferences.style = "Modern"
        currentPreferences.budget = 150000
        currentPreferences.colour = null

        _messages.value = listOf(
            ChatMessage(
                sender = MessageSender.ASSISTANT,
                text = "Conversation cleared. How else can I help you find furniture today?"
            )
        )
    }
}
