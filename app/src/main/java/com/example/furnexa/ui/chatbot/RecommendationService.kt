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

        val scoredItems = catalog.map { item ->
            var score = 0
            val reasons = mutableListOf<String>()

            if (matchingRoomType != null && (item.roomType.lowercase().contains(matchingRoomType) || item.category.lowercase().contains(matchingRoomType))) {
                score += 3
                reasons.add("matches room type ($matchingRoomType)")
            }
            if (matchingStyle != null && item.style.lowercase().contains(matchingStyle)) {
                score += 2
                reasons.add("style is $matchingStyle")
            }
            if (matchingColor != null && item.colour.lowercase().contains(matchingColor)) {
                score += 2
                reasons.add("colour is $matchingColor")
            }
            if (budgetLimit != null) {
                if (item.pricePkr <= budgetLimit) {
                    score += 3
                    reasons.add("within budget (PKR ${item.pricePkr})")
                } else {
                    score -= 2
                }
            } else {
                score += 1
            }

            Pair(item, Pair(score, reasons))
        }.sortedByDescending { it.second.first }

        val matched =
            scoredItems.filter { it.second.first > 0 }.map { it.first }.distinctBy { it.id }

        val currencyFormatter = java.text.NumberFormat.getNumberInstance(java.util.Locale.US)
        val textBuilder = StringBuilder()

        val recommendedList: List<Furniture>
        if (matched.isNotEmpty()) {
            textBuilder.append("Based on your requirements, I found these matching furniture items in our catalogue:")
            recommendedList = matched.take(5).distinctBy { it.id }
            for (item in recommendedList) {
                val itemReasons =
                    scoredItems.find { it.first.id == item.id }?.second?.second?.joinToString(", ")
                        ?: "matches your preferences"
                textBuilder.append(
                    "\n\n• **${item.name}** (${item.category}) - PKR ${
                        currencyFormatter.format(
                            item.pricePkr
                        )
                    }\n"
                )
                textBuilder.append("  *Why recommended:* $itemReasons. Style: ${item.style.ifBlank { "Standard" }}, Colour: ${item.colour.ifBlank { "Neutral" }}.")
            }
        } else {
            val closest =
                catalog.sortedBy { kotlin.math.abs(it.pricePkr - (budgetLimit ?: 100000)) }.take(3)
                    .distinctBy { it.id }
            recommendedList = closest
            if (closest.isNotEmpty()) {
                textBuilder.append("I couldn't find an exact match for your specific criteria, but here are the closest available alternatives from our catalogue:")
                for (item in closest) {
                    textBuilder.append(
                        "\n\n• **${item.name}** (${item.category}) - PKR ${
                            currencyFormatter.format(
                                item.pricePkr
                            )
                        }\n"
                    )
                    textBuilder.append("  *Alternative details:* Category: ${item.category}, Style: ${item.style.ifBlank { "Standard" }}, Colour: ${item.colour.ifBlank { "Neutral" }}.")
                }
            } else {
                textBuilder.append("I couldn't find any furniture items matching your request. Please try adjusting your budget or room preferences.")
            }
        }

        return RecommendationResult(
            responseText = textBuilder.toString(),
            recommendedItems = recommendedList
        )
    }
}
