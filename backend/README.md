# Furnexa FastAPI & MS-MPI Backend Service

This directory contains the Python FastAPI backend service that bridges the Android client and the Supabase PostgreSQL database to the compiled C++ MS-MPI parallel recommendation engine.

---

## 1. Requirements
* Python 3.10+
* Microsoft MPI (MS-MPI) installed on Windows
* Compiled C++ executable (`mpi-engine/build/Release/furnexa_mpi.exe`)

---

## 2. Setup Instructions
1. **Install Python Dependencies:**
   ```bash
   cd backend
   pip install -r requirements.txt
   ```
2. **Configure Environment Variables:**
   Copy `.env.example` to `.env` and fill in your Supabase URL and service-role / anon key:
   ```bash
   cp .env.example .env
   ```
3. **Run FastAPI Server:**
   ```bash
   uvicorn main:app --host 0.0.0.0 --port 8000 --reload
   ```

---

## 3. API Documentation & Testing
Once running, open your browser to:
* **Interactive Swagger UI:** `http://localhost:8000/docs`
* **Health Check:** `http://localhost:8000/health`

### Example `POST /recommendations` Payload
```json
{
  "room_type": "Living Room",
  "style": "Modern",
  "budget": 100000,
  "colour": "Emerald Green",
  "mpi_processes": 2
}
```
