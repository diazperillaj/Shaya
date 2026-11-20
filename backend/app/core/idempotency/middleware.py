"""
Middleware de idempotencia para las escrituras de la API.

Aplica a `POST`, `PUT`, `PATCH` y `DELETE` bajo `/api/v1/` que traigan el
encabezado `Idempotency-Key` (la app móvil lo envía en cada operación de su
cola sin conexión). Sin el encabezado, la petición sigue exactamente igual.

    clave nueva                      → se ejecuta; un 2xx queda guardado,
                                       cualquier otro resultado libera la clave
    clave atendida, misma petición   → se devuelve la respuesta guardada
                                       (`Idempotent-Replayed: true`)
    clave atendida, otra petición    → 422
    clave en curso                   → 409 con `Retry-After` (el cliente
                                       reintenta luego; un 409 sin ese
                                       encabezado es un conflicto de negocio)

La clave es por usuario: se identifica con el mismo token de la sesión. Sin
token válido la petición sigue y el endpoint responde 401 como siempre.
"""

import hashlib
import inspect

from starlette.concurrency import run_in_threadpool
from starlette.datastructures import Headers
from starlette.requests import Request
from starlette.responses import JSONResponse, Response
from starlette.types import ASGIApp, Message, Receive, Scope, Send

from app.core.db.session import get_db
from app.core.idempotency import service
from app.core.idempotency.service import Outcome
from app.core.security import decode_token, get_request_token

HEADER = "idempotency-key"
REPLAYED_HEADER = "Idempotent-Replayed"
METHODS = frozenset({"POST", "PUT", "PATCH", "DELETE"})
PREFIX = "/api/v1/"
# El login no es una escritura de negocio: no se guarda su respuesta (el token)
EXCLUDED_PREFIXES = ("/api/v1/auth/",)
MAX_KEY_LENGTH = 100


class IdempotencyMiddleware:
    def __init__(self, app: ASGIApp) -> None:
        self.app = app

    async def __call__(self, scope: Scope, receive: Receive, send: Send) -> None:
        if not _applies(scope):
            await self.app(scope, receive, send)
            return

        key = Headers(scope=scope).get(HEADER, "").strip()
        if not key:
            await self.app(scope, receive, send)
            return
        if len(key) > MAX_KEY_LENGTH:
            await _error(400, "Idempotency-Key demasiado larga", scope, receive, send)
            return

        user_id = _user_id(scope)
        if user_id is None:
            await self.app(scope, receive, send)
            return

        body = await _read_body(receive)
        method, path = scope["method"], scope["path"]
        request_hash = _hash(method, path, scope.get("query_string", b""), body)

        db, close_db = _open_session(scope["app"])
        try:
            reservation = await run_in_threadpool(
                service.reserve, db, user_id, key, method, path, request_hash
            )

            if reservation.outcome is Outcome.REPLAY:
                response = Response(
                    content=reservation.body,
                    status_code=reservation.status_code,
                    media_type=reservation.content_type,
                    headers={REPLAYED_HEADER: "true"},
                )
                await response(scope, receive, send)
                return
            if reservation.outcome is Outcome.MISMATCH:
                await _error(
                    422, "La Idempotency-Key ya se usó con otra petición", scope, receive, send
                )
                return
            if reservation.outcome is Outcome.IN_PROGRESS:
                await _error(
                    409,
                    "La petición con esta Idempotency-Key sigue en curso",
                    scope,
                    receive,
                    send,
                    headers={"Retry-After": "5"},
                )
                return

            await self._run_and_store(scope, receive, send, body, db, user_id, key)
        finally:
            close_db()

    async def _run_and_store(self, scope, receive, send, body, db, user_id, key) -> None:
        captured = {"status": 500, "content_type": None, "chunks": []}
        body_sent = False

        async def replay_receive() -> Message:
            # El cuerpo ya se leyó para calcular el hash: se entrega de nuevo
            nonlocal body_sent
            if not body_sent:
                body_sent = True
                return {"type": "http.request", "body": body, "more_body": False}
            return await receive()

        async def capture_send(message: Message) -> None:
            if message["type"] == "http.response.start":
                captured["status"] = message["status"]
                captured["content_type"] = Headers(raw=message.get("headers", [])).get(
                    "content-type"
                )
            elif message["type"] == "http.response.body":
                captured["chunks"].append(message.get("body", b""))
            await send(message)

        try:
            await self.app(scope, replay_receive, capture_send)
        except Exception:
            await run_in_threadpool(service.release, db, user_id, key)
            raise

        if 200 <= captured["status"] < 300:
            await run_in_threadpool(
                service.complete,
                db,
                user_id,
                key,
                captured["status"],
                b"".join(captured["chunks"]).decode("utf-8", errors="replace"),
                captured["content_type"],
            )
        else:
            await run_in_threadpool(service.release, db, user_id, key)


def _applies(scope: Scope) -> bool:
    if scope["type"] != "http" or scope["method"] not in METHODS:
        return False
    path = scope["path"]
    return path.startswith(PREFIX) and not path.startswith(EXCLUDED_PREFIXES)


def _user_id(scope: Scope) -> int | None:
    token = get_request_token(Request(scope))
    payload = decode_token(token) if token else None
    try:
        return int(payload["sub"]) if payload else None
    except (KeyError, TypeError, ValueError):
        return None


async def _read_body(receive: Receive) -> bytes:
    chunks = []
    while True:
        message = await receive()
        if message["type"] != "http.request":
            break
        chunks.append(message.get("body", b""))
        if not message.get("more_body", False):
            break
    return b"".join(chunks)


def _hash(method: str, path: str, query: bytes, body: bytes) -> str:
    digest = hashlib.sha256()
    for part in (method.encode(), path.encode(), query, body):
        digest.update(part)
        digest.update(b"\n")
    return digest.hexdigest()


def _open_session(app):
    """Sesión de base de datos, respetando `dependency_overrides` (las pruebas la reemplazan)."""
    factory = app.dependency_overrides.get(get_db, get_db)
    result = factory()
    if inspect.isgenerator(result):
        return next(result), result.close
    return result, lambda: None


async def _error(status_code: int, detail: str, scope, receive, send, headers=None) -> None:
    await JSONResponse(status_code=status_code, content={"detail": detail}, headers=headers)(
        scope, receive, send
    )
