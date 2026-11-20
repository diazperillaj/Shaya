from datetime import datetime

from sqlalchemy import DateTime, Integer, String, Text, func
from sqlalchemy.orm import Mapped, mapped_column

from app.core.db.base import Base


class IdempotencyKey(Base):
    """
    Petición de escritura ya atendida, identificada por la clave que envió el
    cliente en el encabezado `Idempotency-Key`.

    Si el cliente reintenta la misma petición (p. ej. la app móvil perdió la
    respuesta y vuelve a sincronizar), el servidor devuelve la respuesta
    guardada en lugar de ejecutar la operación otra vez.

    `user_id` no es llave foránea: es un registro técnico que no debe impedir
    borrar usuarios ni depender de la transacción del negocio.
    """

    __tablename__ = "idempotency_keys"

    user_id: Mapped[int] = mapped_column(Integer, primary_key=True)
    key: Mapped[str] = mapped_column(String(100), primary_key=True)

    method: Mapped[str] = mapped_column(String(10), nullable=False)
    path: Mapped[str] = mapped_column(String(500), nullable=False)
    request_hash: Mapped[str] = mapped_column(String(64), nullable=False)

    # in_progress | completed
    status: Mapped[str] = mapped_column(String(20), nullable=False)
    response_status: Mapped[int | None] = mapped_column(Integer, nullable=True)
    response_body: Mapped[str | None] = mapped_column(Text, nullable=True)
    response_content_type: Mapped[str | None] = mapped_column(String(100), nullable=True)

    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), nullable=False, server_default=func.now(), index=True
    )
    completed_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True), nullable=True)
