package com.example.furnexa.data

class RecommendationRepository(
    private val apiService: RecommendationApiService = RecommendationApiService(),
    private val furnitureRepository: FurnitureRepository = FurnitureRepository()
) {
    suspend fun fetchRecommendations(
        roomType: String,
        style: String,
        budget: Int,
        colour: String? = null,
        mpiProcesses: Int = 2
    ): Result<RecommendationApiResponse> {
        val request = RecommendationApiRequest(
            roomType = roomType,
            style = style,
            budget = budget,
            colour = colour,
            mpiProcesses = mpiProcesses,
            query = "Recommend $style furniture for $roomType within budget $budget PKR"
        )

        val apiResult = apiService.getRecommendations(request)
        if (apiResult.isSuccess) {
            val response = apiResult.getOrNull()
            if (response != null) {
                val deduped = response.recommendations.distinctBy { it.id }
                return Result.success(response.copy(recommendations = deduped))
            }
            return apiResult
        } else {
            val localCatalog = furnitureRepository.getFurnitureList().getOrDefault(emptyList())
                .distinctBy { it.id }
            val filtered = localCatalog.filter { it.pricePkr <= budget }.distinctBy { it.id }
            return Result.success(
                RecommendationApiResponse(
                    recommendations = filtered,
                    message = "Backend offline. Loaded ${filtered.size} items from local Supabase fallback.",
                    mpiProcessesUsed = 0
                )
            )
        }
    }
}
