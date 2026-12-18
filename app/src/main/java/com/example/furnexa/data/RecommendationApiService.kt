package com.example.furnexa.data

import android.util.Log
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.android.Android
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class AnalyzeRoomRequest(
    @SerialName("image_url") val imageUrl: String
)

@Serializable
data class DetectedFurnitureItemDto(
    @SerialName("furniture_name") val furnitureName: String,
    @SerialName("category") val category: String,
    @SerialName("confidence") val confidence: Double
)

@Serializable
data class AnalyzeRoomResponse(
    @SerialName("room_type") val roomType: String,
    @SerialName("detected_furniture") val detectedFurniture: List<DetectedFurnitureItemDto>,
    @SerialName("dominant_colours") val dominantColours: List<String>,
    @SerialName("estimated_style") val estimatedStyle: String,
    @SerialName("visible_room_features") val visibleRoomFeatures: List<String>,
    @SerialName("analysis_confidence") val analysisConfidence: Double,
    @SerialName("additional_observations") val additionalObservations: String
)

class RecommendationApiService {
    private val client = HttpClient(Android) {
        install(ContentNegotiation) {
            json(Json {
                ignoreUnknownKeys = true
                isLenient = true
            })
        }
    }

    private val baseUrl = "http://10.0.2.2:8000"

    suspend fun checkHealth(): Boolean {
        return try {
            val res = client.get("$baseUrl/health")
            res.status.value == 200
        } catch (e: Exception) {
            Log.w("FURNEXA_API", "Health check failed: ${e.localizedMessage}")
            false
        }
    }

    suspend fun getRecommendations(request: RecommendationApiRequest): Result<RecommendationApiResponse> {
        return runCatching {
            client.post("$baseUrl/recommendations") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }.body<RecommendationApiResponse>()
        }
    }

    suspend fun analyzeRoom(imageUrl: String): Result<AnalyzeRoomResponse> {
        return runCatching {
            client.post("$baseUrl/analyze-room") {
                contentType(ContentType.Application.Json)
                setBody(AnalyzeRoomRequest(imageUrl))
            }.body<AnalyzeRoomResponse>()
        }
    }
}
