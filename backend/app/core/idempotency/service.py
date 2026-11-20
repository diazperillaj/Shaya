"""
Reserva, completa y libera claves de idempotencia.

Cada operación hace su propio `commit()`: la reserva tiene que quedar visible
antes de ejecutar el endpoint (que también confirma su propia transacción),
para que un reintento simultáneo la encuentre.
"""

from dataclasses import dataclass
from datetime import datetime, timedelta, timezone
from enum import Enum

from sqlalchemy import delete, select
from sqlalchemy.dialects.postgresql import insert
from sqlalchemy.orm import Session

from app.core.idempotency.model import IdempotencyKey

IN_PROGRESS = "in_progress"
COMPLETED = "completed"


class Outcome(Enum):
    NEW = "new"                  # clave nueva: ejecutar el endpoint
    REPLAY = "replay"            # ya atendida: devolver la respuesta guardada
    MISMATCH = "mismatch"        # misma clave, otra petición
    IN_PROGRESS = "in_progress"  # otra petición con la clave sigue en curso


@dataclass(frozen=True)
class Reservation:
    outcome: Outcome
    status_code: int | None = None
    body: str | None = None
    content_type: str | None = None


def reserve(
    db: Session, user_id: int, key: str, method: str, path: str, request_hash: str
) -> Reservation:
    inserted = db.execute(
        insert(IdempotencyKey)
        .values(
            user_id=user_id,
            key=key,
            method=method,
            path=path,
            request_hash=request_hash,
            status=IN_PROGRESS,
        )
        .on_conflict_do_nothing(index_elements=["user_id", "key"])
        .returning(IdempotencyKey.key)
    ).first()
    db.commit()

    if inserted:
        return Reservation(Outcome.NEW)

    record = db.execute(
        select(IdempotencyKey).where(
            IdempotencyKey.user_id == user_id, IdempotencyKey.key == key
        )
    ).scalar_one()

    if record.request_hash != request_hash:
        return Reservation(Outcome.MISMATCH)
    if record.status != COMPLETED:
        return Reservation(Outcome.IN_PROGRESS)
    return Reservation(
        Outcome.REPLAY,
        status_code=record.response_status,
        body=record.response_body,
        content_type=record.response_content_type,
    )


def complete(
    db: Session, user_id: int, key: str, status_code: int, body: str, content_type: str | None
) -> None:
    record = db.get(IdempotencyKey, (user_id, key))
    if record is None:
        return
    record.status = COMPLETED
    record.response_status = status_code
    record.response_body = body
    record.response_content_type = content_type
    record.completed_at = datetime.now(timezone.utc)
    db.commit()


def release(db: Session, user_id: int, key: str) -> None:
    """Borra la reserva: la petición falló y un reintento debe ejecutarse de nuevo."""
    db.execute(
        delete(IdempotencyKey).where(
            IdempotencyKey.user_id == user_id, IdempotencyKey.key == key
        )
    )
    db.commit()


def purge_older_than(db: Session, days: int) -> int:
    """Borra las claves con más de `days` días. Devuelve cuántas borró."""
    limit = datetime.now(timezone.utc) - timedelta(days=days)
    result = db.execute(delete(IdempotencyKey).where(IdempotencyKey.created_at < limit))
    db.commit()
    return result.rowcount or 0
