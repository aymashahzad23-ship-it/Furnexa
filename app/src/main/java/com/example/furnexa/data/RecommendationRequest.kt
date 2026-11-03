package com.example.furnexa.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class RecommendationApiRequest(
    @SerialName("room_type") val roomType: String,
    @SerialName("style") val style: String,
    @SerialName("budget") val budget: Int,
    @SerialName("colour") val colour: String? = null,
    @SerialName("mpi_processes") val mpiProcesses: Int = 2,
    @SerialName("query") val query: String = "Recommend furniture for room"
)
