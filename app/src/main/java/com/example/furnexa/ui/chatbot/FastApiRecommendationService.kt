package com.example.furnexa.ui.chatbot

import android.util.Log
import com.example.furnexa.data.Furniture
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.text.NumberFormat
import java.util.Locale

@Serializable
data class RecommendationRequest(
    @SerialName("query") val query: String,
    @SerialName("room_type") val roomType: String,
    @SerialName("style") val style: String,
    @SerialName("budget") val budget: Int,
    @SerialName("catalogue") val catalogue: List<Furniture>
)

@Serializable
data class RecommendationResponse(
    @SerialName("recommendations") val recommendations: List<Furniture>,
    @SerialName("message") val message: String
)

class FastApiRecommendationService(
    private val fallbackService: RecommendationService = CatalogueRecommendationService()
) : RecommendationService {

    private val client = HttpClient(Android) {
        install(ContentNegotiation) {
            json(Json {
                ignoreUnknownKeys = true
                isLenient = true
            })
        }
    }

    override suspend fun recommendAsync(
        query: String,
        catalog: List<Furniture>,
        roomType: String,
        style: String,
        budget: Int
    ): RecommendationResult {
        return try {
            val response = client.post("http://10.0.2.2:8000/recommend") {
                contentType(ContentType.Application.Json)
                setBody(
                    RecommendationRequest(
                        query = query,
                        roomType = roomType,
                        style = style,
                        budget = budget,
                        catalogue = catalog
                    )
                )
            }.body<RecommendationResponse>()

            val currencyFormatter = NumberFormat.getNumberInstance(Locale.US)
            val textBuilder = StringBuilder()
            textBuilder.append("${response.message}\n")
            for (item in response.recommendations) {
                textBuilder.append("\n• **${item.name}** (${item.category}) - PKR ${currencyFormatter.format(item.pricePkr)}\n")
                textBuilder.append("  *Why it matches:* ${item.style.ifBlank { "Standard" }} style, ${item.colour.ifBlank { "Neutral" }} colour.\n")
            }

            RecommendationResult(
                responseText = textBuilder.toString(),
                recommendedItems = response.recommendations
            )
        } catch (e: Exception) {
            Log.w("FURNEXA_AI", "FastAPI backend unreachable, falling back to catalogue recommendation engine: ${e.localizedMessage}")
            fallbackService.recommend(query, catalog)
        }
    }

    override fun recommend(query: String, catalog: List<Furniture>): RecommendationResult {
        return fallbackService.recommend(query, catalog)
    }
}
