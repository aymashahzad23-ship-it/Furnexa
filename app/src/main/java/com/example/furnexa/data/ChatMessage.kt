package com.example.furnexa.data

enum class MessageSender {
    USER, ASSISTANT
}

data class ChatMessage(
    val id: String = java.util.UUID.randomUUID().toString(),
    val sender: MessageSender,
    val text: String,
    val recommendedItems: List<Furniture> = emptyList(),
    val timestamp: Long = System.currentTimeMillis()
)
