package com.example.furnexa.data

class ChatbotRepository(
    private val furnitureRepository: FurnitureRepository = FurnitureRepository()
) {
    suspend fun fetchCatalog(): Result<List<Furniture>> {
        return furnitureRepository.getFurnitureList()
    }
}
