# Standalone C++ MS-MPI Recommendation Engine

This directory contains a standalone C++ Message Passing Interface (MPI) recommendation engine developed for Windows using Microsoft MPI (MS-MPI).

## 1. Prerequisites & Installation on Windows
1. **Download and Install MS-MPI:**
   - Download both `msmpisetup.exe` (Runtime) and `msmpisdk.msi` (SDK) from the official [Microsoft MS-MPI Download Center](https://www.microsoft.com/en-us/download/details.aspx?id=57467).
   - Install both packages (default paths: `C:\Program Files\Microsoft MPI\` and `C:\Program Files (x86)\Microsoft SDKs\MPI\`).
2. **C++ Compiler:**
   - Ensure Visual Studio (MSVC) or MinGW is installed with CMake support.

---

## 2. Compilation Instructions
Using CMake and MSVC Developer Command Prompt:
```bash
cd mpi-engine
mkdir build
cd build
cmake ..
cmake --build . --config Release
```
This produces the executable: `build/Release/furnexa_mpi.exe`.

---

## 3. Execution Instructions (`mpiexec`)
Run the recommendation engine using `mpiexec` across different process counts:

* **1 MPI Process (Sequential Baseline):**
  ```bash
  mpiexec -n 1 build/Release/furnexa_mpi.exe "Living Room" "Modern" 100000
  ```
* **2 MPI Processes:**
  ```bash
  mpiexec -n 2 build/Release/furnexa_mpi.exe "Living Room" "Modern" 100000
  ```
* **4 MPI Processes:**
  ```bash
  mpiexec -n 4 build/Release/furnexa_mpi.exe "Living Room" "Modern" 100000
  ```

---

## 4. Sample Output
```text
[Rank 0] Initializing MS-MPI Recommendation Engine with 4 process(es).
[Rank 0] Preferences -> Room: Living Room, Style: Modern, Max Budget: PKR 100000

========================================
 RANKED RECOMMENDATIONS (Top Results)
========================================
1. Ergonomic Velvet Sofa (ID: 1) - PKR 85000 [Score: 73.5]
2. Industrial Coffee Table (ID: 5) - PKR 18000 [Score: 56.4]
========================================
Execution Time (4 MPI Processes): 2.14 ms
```

---

## 5. Validation & Performance Experiment
* **Verification:** Each MPI rank prints its process rank and partition size during scatter/gather phases, verifying that the catalogue work is genuinely partitioned across multiple processes.
* **Performance Analysis:** For small datasets (e.g., 10–100 items), MPI process startup and communication overhead (`MPI_Bcast`, `MPI_Scatterv`, `MPI_Gatherv`) can exceed pure computation time. As dataset size scales into thousands of catalogue records, parallel scoring across 2, 4, or more ranks demonstrates significant speedup.

---

## 6. Future JSON & Backend Integration
This standalone engine is designed to be invoked by the Python FastAPI backend (`backend/main.py`), which passes structured user requirements and catalogue payloads, executing `furnexa_mpi.exe` and parsing JSON recommendations back to the Android app.
