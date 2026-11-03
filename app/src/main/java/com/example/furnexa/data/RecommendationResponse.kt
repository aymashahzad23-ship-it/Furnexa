package com.example.furnexa.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class RecommendationApiResponse(
    @SerialName("recommendations") val recommendations: List<Furniture>,
    @SerialName("message") val message: String,
    @SerialName("mpi_processes_used") val mpiProcessesUsed: Int
)
