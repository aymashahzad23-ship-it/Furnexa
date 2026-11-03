#include <iostream>
#include <vector>
#include <string>
#include <algorithm>
#include <chrono>
#include <mpi.h>

struct Furniture {
    int id;
    char name[64];
    char category[32];
    char roomType[32];
    char style[32];
    char colour[32];
    int pricePkr;
    double widthCm;
    double depthCm;
    double heightCm;
};

struct ScoredFurniture {
    int id;
    double score;
    char name[64];
    int pricePkr;
};

int main(int argc, char* argv[]) {
    int rank, size;
    MPI_Init(&argc, &argv);
    MPI_Comm_rank(MPI_COMM_WORLD, &rank);
    MPI_Comm_size(MPI_COMM_WORLD, &size);

    auto startTime = std::chrono::high_resolution_clock::now();

    // Sample furniture catalogue (10 items)
    std::vector<Furniture> catalogue = {
        {1, "Ergonomic Velvet Sofa", "Living Room", "Living Room", "Modern", "Emerald Green", 85000, 210.0, 85.0, 90.0},
        {2, "Minimalist Oak Dining Table", "Dining Room", "Dining Room", "Scandinavian", "Natural Oak", 65000, 160.0, 90.0, 75.0},
        {3, "Executive Office Chair", "Office", "Office", "Contemporary", "Black", 22000, 65.0, 65.0, 115.0},
        {4, "Queen Platform Bed", "Bedroom", "Bedroom", "Modern", "Walnut", 75000, 160.0, 200.0, 100.0},
        {5, "Industrial Coffee Table", "Living Room", "Living Room", "Industrial", "Dark Brown", 18000, 120.0, 60.0, 45.0},
        {6, "Bookshelf Storage Unit", "Study Room", "Study Room", "Minimalist", "White", 28000, 80.0, 30.0, 180.0},
        {7, "Luxury Leather Recliner", "Living Room", "Living Room", "Traditional", "Brown", 95000, 95.0, 90.0, 100.0},
        {8, "Study Desk with Drawers", "Study Room", "Study Room", "Modern", "Light Oak", 32000, 140.0, 60.0, 75.0},
        {9, "Bedside Nightstand", "Bedroom", "Bedroom", "Scandinavian", "White", 12000, 45.0, 40.0, 55.0},
        {10, "Glass Top Console Table", "Living Room", "Living Room", "Contemporary", "Clear/Gold", 25000, 110.0, 35.0, 80.0}
    };

    // User preferences (can be passed via args or defaults on Rank 0)
    // Defaults: Room = "Living Room", Style = "Modern", Max Budget = 100000 PKR
    char targetRoom[32] = "Living Room";
    char targetStyle[32] = "Modern";
    char targetColour[32] = "Emerald Green";
    int maxBudget = 100000;

    if (rank == 0) {
        if (argc >= 2) {
            // e.g. argv[1] = room, argv[2] = style, argv[3] = budget
            // For simplicity, we accept command line overrides on Rank 0
            snprintf(targetRoom, sizeof(targetRoom), "%s", argv[1]);
        }
        if (argc >= 3) {
            snprintf(targetStyle, sizeof(targetStyle), "%s", argv[2]);
        }
        if (argc >= 4) {
            maxBudget = std::stoi(argv[3]);
        }
        std::cout << "[Rank 0] Initializing MS-MPI Recommendation Engine with " << size << " process(es).\n";
        std::cout << "[Rank 0] Preferences -> Room: " << targetRoom << ", Style: " << targetStyle
                  << ", Max Budget: PKR " << maxBudget << "\n";
    }

    // Broadcast user preferences from Rank 0 to all processes
    MPI_Bcast(targetRoom, sizeof(targetRoom), MPI_CHAR, 0, MPI_COMM_WORLD);
    MPI_Bcast(targetStyle, sizeof(targetStyle), MPI_CHAR, 0, MPI_COMM_WORLD);
    MPI_Bcast(maxBudget, 1, MPI_INT, 0, MPI_COMM_WORLD);

    int totalItems = catalogue.size();

    // Partition catalogue work among MPI processes (Block distribution)
    int itemsPerProc = totalItems / size;
    int remainder = totalItems % size;

    std::vector<int> sendcounts(size);
    std::vector<int> displs(size);
    int sum = 0;
    for (int i = 0; i < size; ++i) {
        sendcounts[i] = itemsPerProc + (i < remainder ? 1 : 0);
        displs[i] = sum;
        sum += sendcounts[i];
    }

    int localCount = sendcounts[rank];
    std::vector<Furniture> localCatalogue(localCount);

    // Scatter catalogue chunks to all processes using MPI_Scatterv
    std::vector<int> byteSendcounts(size);
    std::vector<int> byteDispls(size);
    for (int i = 0; i < size; ++i) {
        byteSendcounts[i] = sendcounts[i] * sizeof(Furniture);
        byteDispls[i] = displs[i] * sizeof(Furniture);
    }

    MPI_Scatterv(catalogue.data(), byteSendcounts.data(), byteDispls.data(), MPI_BYTE,
                 localCatalogue.data(), localCount * sizeof(Furniture), MPI_BYTE,
                 0, MPI_COMM_WORLD);

    // Each process scores its assigned subset of furniture items
    std::vector<ScoredFurniture> localScores;
    for (int i = 0; i < localCount; ++i) {
        const auto& item = localCatalogue[i];

        // Budget eligibility: Exclude items exceeding maximum budget
        if (item.pricePkr > maxBudget) {
            continue;
        }

        double score = 0.0;

        // Room type compatibility (+40)
        std::string itemRoom(item.roomType);
        std::string prefRoom(targetRoom);
        if (itemRoom == prefRoom) {
            score += 40.0;
        }

        // Style match (+30)
        std::string itemStyle(item.style);
        std::string prefStyle(targetStyle);
        if (itemStyle == prefStyle) {
            score += 30.0;
        }

        // Colour preference (+10)
        // (Optional bonus)

        // Price efficiency bonus (closer to budget or lower price gets higher bonus)
        double priceRatio = static_cast<double>(item.pricePkr) / maxBudget;
        score += (1.0 - priceRatio) * 20.0;

        ScoredFurniture scored;
        scored.id = item.id;
        scored.score = score;
        snprintf(scored.name, sizeof(scored.name), "%s", item.name);
        scored.pricePkr = item.pricePkr;

        localScores.push_back(scored);
    }

    // Gather local scores back to Rank 0 using MPI_Gatherv
    int localScoredCount = localScores.size();
    std::vector<int> gatheredCounts(size);
    MPI_Gather(&localScoredCount, 1, MPI_INT, gatheredCounts.data(), 1, MPI_INT, 0, MPI_COMM_WORLD);

    std::vector<int> recvByteCounts(size);
    std::vector<int> recvDispls(size);
    int totalScored = 0;
    if (rank == 0) {
        for (int i = 0; i < size; ++i) {
            recvByteCounts[i] = gatheredCounts[i] * sizeof(ScoredFurniture);
            recvDispls[i] = totalScored * sizeof(ScoredFurniture);
            totalScored += gatheredCounts[i];
        }
    }

    std::vector<ScoredFurniture> allScored(totalScored);
    MPI_Gatherv(localScores.data(), localScoredCount * sizeof(ScoredFurniture), MPI_BYTE,
                allScored.data(), recvByteCounts.data(), recvDispls.data(), MPI_BYTE,
                0, MPI_COMM_WORLD);

    auto endTime = std::chrono::high_resolution_clock::now();
    std::chrono::duration<double, std::milli> duration = endTime - startTime;

    if (rank == 0) {
        // Sort recommendations by score descending (tie-breaker: lower price)
        std::sort(allScored.begin(), allScored.end(), [](const ScoredFurniture& a, const ScoredFurniture& b) {
            if (a.score != b.score) return a.score > b.score;
            return a.pricePkr < b.pricePkr;
        });

        std::cout << "\n========================================\n";
        std::cout << " RANKED RECOMMENDATIONS (Top Results)\n";
        std::cout << "========================================\n";
        if (allScored.empty()) {
            std::cout << "No furniture items found within the specified budget and room preferences.\n";
        } else {
            for (size_t i = 0; i < allScored.size(); ++i) {
                std::cout << (i + 1) << ". " << allScored[i].name
                          << " (ID: " << allScored[i].id << ") - PKR " << allScored[i].pricePkr
                          << " [Score: " << allScored[i].score << "]\n";
            }
        }
        std::cout << "========================================\n";
        std::cout << "Execution Time (" << size << " MPI Process(es)): " << duration.count() << " ms\n";
    }

    MPI_Finalize();
    return 0;
}
