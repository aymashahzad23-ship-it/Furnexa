package com.example.furnexa.ui.chatbot

import com.example.furnexa.data.Furniture

data class RecommendationResult(
    val responseText: String,
    val recommendedItems: List<Furniture>
)

interface RecommendationService {
    fun recommend(query: String, catalog: List<Furniture>): RecommendationResult
    suspend fun recommendAsync(query: String, catalog: List<Furniture>, roomType: String, style: String, budget: Int): RecommendationResult {
        return recommend(query, catalog)
    }
}

class CatalogueRecommendationService : RecommendationService {
    override fun recommend(query: String, catalog: List<Furniture>): RecommendationResult {
        val lowerQuery = query.lowercase()

        val matchingRoomType = listOf("living room", "bedroom", "dining room", "office", "study").find { lowerQuery.contains(it) }
        val matchingStyle = listOf("modern", "scandinavian", "contemporary", "traditional", "minimalist").find { lowerQuery.contains(it) }
        val matchingColor = listOf("green", "oak", "black", "walnut", "white", "grey", "brown", "blue").find { lowerQuery.contains(it) }

        val budgetRegex = Regex("\\b(\\d{4,7})\b")
        val budgetMatch = budgetRegex.find(lowerQuery)
        val budgetLimit = budgetMatch?.value?.toIntOrNull()

        var matched = catalog.filter { item ->
            var score = 0
            if (matchingRoomType != null && (item.roomType.lowercase().contains(matchingRoomType) || item.category.lowercase().contains(matchingRoomType))) {
                score += 3
            }
            if (matchingStyle != null && item.style.lowercase().contains(matchingStyle)) {
                score += 2
            }
            if (matchingColor != null && item.colour.lowercase().contains(matchingColor)) {
                score += 2
            }
            if (budgetLimit != null && item.pricePkr <= budgetLimit) {
                score += 2
            }
            if (lowerQuery.split(" ").any { word -> word.length > 3 && (item.name.lowercase().contains(word) || item.description.lowercase().contains(word)) }) {
                score += 1
            }
            score > 0
        }

        if (matched.isEmpty() && (matchingRoomType != null || matchingStyle != null || budgetLimit != null)) {
            matched = catalog.filter { item ->
                (matchingRoomType != null && item.roomType.lowercase().contains(matchingRoomType)) ||
                (budgetLimit != null && item.pricePkr <= budgetLimit)
            }
        }

        if (matched.isEmpty()) {
            matched = catalog.take(3)
        }

        val currencyFormatter = java.text.NumberFormat.getNumberInstance(java.util.Locale.US)
        val textBuilder = StringBuilder()

        if (matched.isNotEmpty()) {
            textBuilder.append("Based on your request, I found ${matched.size} matching item(s) in our live catalogue:\n")
            for (item in matched) {
                textBuilder.append("\n• **${item.name}** (${item.category}) - PKR ${currencyFormatter.format(item.pricePkr)}\n")
                textBuilder.append("  *Why it matches:* Fits your preferences (${item.style.ifBlank { "Standard" }} style, ${item.colour.ifBlank { "Neutral" }} colour).\n")
            }
        } else {
            textBuilder.append("I couldn't find any exact matches for your query in our current catalogue. Try browsing our full catalogue or adjusting your budget or room type!")
        }

        return RecommendationResult(
            responseText = textBuilder.toString(),
            recommendedItems = matched
        )
    }
}
