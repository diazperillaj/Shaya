import logging

from fastapi import Depends, FastAPI
from fastapi.responses import JSONResponse
from sqlalchemy import text
from sqlalchemy.exc import SQLAlchemyError
from sqlalchemy.orm import Session

from app import models_registry  # noqa: F401  (registra todos los modelos ORM)
from app.api.api_v1.api_v1 import api_router

#Seguridad CORS
from fastapi.middleware.cors import CORSMiddleware

from app.core.db.session import get_db
from app.core.exceptions.handlers import register_exception_handlers
from app.core.idempotency.middleware import IdempotencyMiddleware

logger = logging.getLogger(__name__)

app = FastAPI(title="Shaya Project")

# Reintentos sin duplicados (cola sin conexión de la app móvil). Se agrega
# antes que CORS para quedar por dentro de él.
app.add_middleware(IdempotencyMiddleware)

#Seguridad CORS
app.add_middleware(
    CORSMiddleware,
    allow_origins=[
        "http://localhost:5173",
        "http://127.0.0.1:5173",
    ],
    # Permite acceder desde otros dispositivos de la red local (ej. celular)
    allow_origin_regex=r"http://(192\.168\.\d{1,3}\.\d{1,3}|10\.\d{1,3}\.\d{1,3}\.\d{1,3}):5173",
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


register_exception_handlers(app)


@app.get("/")
def root():
    return {"message": "Shaya API running"}

@app.get("/api/v1")
def api_root():
    return {"message": "API v1 working"}


@app.get("/api/v1/health", tags=["health"])
def health(db: Session = Depends(get_db)) -> JSONResponse:
    """Estado del servicio y de su base de datos; 503 si la base no responde."""
    try:
        db.execute(text("SELECT 1"))
        database = "ok"
    except SQLAlchemyError as exc:
        logger.error("Health db: %s", exc)
        database = "error"

    healthy = database == "ok"
    return JSONResponse(
        status_code=200 if healthy else 503,
        content={
            "status": "ok" if healthy else "degradado",
            "servicio": "shaya-backend",
            "dependencias": {"db": database},
        },
    )

#Ruta inicial de los endpoints
app.include_router(api_router, prefix="/api/v1")
