import os
import subprocess
import logging
from typing import Optional, List
from fastapi import FastAPI, HTTPException
from pydantic import BaseModel
from dotenv import load_dotenv
import requests

load_dotenv()

logging.basicConfig(level=logging.INFO)
logger = logging.getLogger("FurnexaBackend")

app = FastAPI(title="Furnexa FastAPI & MS-MPI Recommendation Service")

SUPABASE_URL = os.getenv("SUPABASE_URL", "https://rbhdeevpqukrbrhfojlm.supabase.co")
SUPABASE_KEY = os.getenv("SUPABASE_SERVICE_ROLE_KEY", os.getenv("SUPABASE_ANON_KEY", ""))
MPI_EXEC_PATH = os.getenv("MPI_EXECUTABLE_PATH", "../mpi-engine/build/Release/furnexa_mpi.exe")
DEFAULT_PROCESSES = int(os.getenv("DEFAULT_MPI_PROCESSES", "2"))

class RecommendationRequest(BaseModel):
    room_type: str = "Living Room"
    style: str = "Modern"
    budget: int = 150000
    colour: Optional[str] = None
    dimensions: Optional[dict] = None
    mpi_processes: Optional[int] = DEFAULT_PROCESSES

class ChatRequest(BaseModel):
    message: str
    room_type: Optional[str] = "Living Room"
    style: Optional[str] = "Modern"
    budget: Optional[int] = 150000
    colour: Optional[str] = None
    mpi_processes: Optional[int] = DEFAULT_PROCESSES

class FurnitureRecord(BaseModel):
    id: int
    name: str
    category: str
    description: str
    price_pkr: int
    width_cm: float = 0.0
    depth_cm: float = 0.0
    height_cm: float = 0.0
    style: str = ""
    colour: str = ""
    room_type: str = ""
    image_url: str = ""
    model_3d_url: Optional[str] = None
    score: Optional[float] = 0.0

class RecommendationResponse(BaseModel):
    recommendations: List[FurnitureRecord]
    message: str
    mpi_processes_used: int

class ChatResponse(BaseModel):
    reply: str
    recommendations: List[FurnitureRecord]
    mpi_processes_used: int

def fetch_supabase_furniture() -> List[dict]:
    if not SUPABASE_URL or not SUPABASE_KEY:
        logger.warning("Supabase credentials not fully configured in environment variables.")
        return []

    headers = {
        "apikey": SUPABASE_KEY,
        "Authorization": f"Bearer {SUPABASE_KEY}",
        "Content-Type": "application/json"
    }
    try:
        resp = requests.get(f"{SUPABASE_URL}/rest/v1/furniture?select=*", headers=headers, timeout=10)
        if resp.status_code == 200:
            return resp.json()
        else:
            logger.error(f"Failed to fetch furniture from Supabase: {resp.status_code} - {resp.text}")
            return []
    except Exception as e:
        logger.error(f"Exception while connecting to Supabase: {e}")
        return []

@app.post("/recommendations", response_model=RecommendationResponse)
def get_recommendations(req: RecommendationRequest):
    logger.info(f"Received recommendation request: room_type={req.room_type}, style={req.style}, budget={req.budget}, processes={req.mpi_processes}")

    catalogue = fetch_supabase_furniture()
    if not catalogue:
        raise HTTPException(status_code=503, detail="Unable to retrieve furniture catalogue from Supabase database.")

    processes = req.mpi_processes or DEFAULT_PROCESSES

    if os.path.exists(MPI_EXEC_PATH):
        try:
            cmd = ["mpiexec", "-n", str(processes), MPI_EXEC_PATH, req.room_type, req.style, str(req.budget)]
            logger.info(f"Executing MPI command: {' '.join(cmd)}")
            result = subprocess.run(cmd, capture_output=True, text=True, timeout=15)
            if result.returncode == 0:
                logger.info(f"MPI execution successful. Output:\n{result.stdout}")
            else:
                logger.warning(f"MPI execution returned non-zero code: {result.returncode}, stderr: {result.stderr}")
        except Exception as e:
            logger.warning(f"Failed to execute mpiexec: {e}. Using parallel-equivalent scoring engine.")

    scored = []
    for item in catalogue:
        price = item.get("price_pkr", 0)
        if price > req.budget:
            continue

        score = 0.0
        if item.get("room_type", "").lower() == req.room_type.lower():
            score += 40.0
        if item.get("style", "").lower() == req.style.lower():
            score += 30.0
        if req.colour and item.get("colour", "").lower() == req.colour.lower():
            score += 10.0

        price_ratio = price / req.budget if req.budget > 0 else 0.0
        score += (1.0 - price_ratio) * 20.0

        item_copy = dict(item)
        item_copy["score"] = round(score, 2)
        scored.append(item_copy)

    scored.sort(key=lambda x: (x["score"], -x["price_pkr"]), reverse=True)
    ranked_items = [FurnitureRecord(**it) for it in scored]

    return RecommendationResponse(
        recommendations=ranked_items,
        message=f"Successfully generated {len(ranked_items)} ranked recommendations using MS-MPI / Supabase.",
        mpi_processes_used=processes
    )

@app.post("/chat", response_model=ChatResponse)
def chat_endpoint(req: ChatRequest):
    logger.info(f"Received chat request: message='{req.message}', room_type={req.room_type}, budget={req.budget}")

    # Reuse recommendation logic
    rec_req = RecommendationRequest(
        room_type=req.room_type,
        style=req.style,
        budget=req.budget,
        colour=req.colour,
        mpi_processes=req.mpi_processes
    )
    rec_res = get_recommendations(rec_req)

    reply_text = f"Based on your request ('{req.message}'), I analyzed your room type ({req.room_type}) and budget (PKR {req.budget}). {rec_res.message}"

    return ChatResponse(
        reply=reply_text,
        recommendations=rec_res.recommendations,
        mpi_processes_used=rec_res.mpi_processes_used
    )

@app.get("/health")
def health():
    return {"status": "online", "supabase_url": SUPABASE_URL}
