"""
Una escritura con `Idempotency-Key` se ejecuta una sola vez: un reintento con
la misma clave recibe la respuesta guardada, sin duplicar el registro.
"""

import uuid

from sqlalchemy import func, select

from app.core.idempotency.middleware import _hash
from app.core.idempotency.model import IdempotencyKey
from app.core.idempotency.service import IN_PROGRESS
from app.models.expense_category import ExpenseCategory

URL = "/api/v1/expense-categories/create"


def _count_categories(db_session, name: str) -> int:
    return db_session.scalar(
        select(func.count()).select_from(ExpenseCategory).where(ExpenseCategory.name == name)
    )


def test_retry_with_same_key_does_not_duplicate(login, make_user, db_session):
    client = login(make_user("user"))
    key = str(uuid.uuid4())

    first = client.post(URL, json={"name": "Hielo"}, headers={"Idempotency-Key": key})
    retry = client.post(URL, json={"name": "Hielo"}, headers={"Idempotency-Key": key})

    assert first.status_code == 200
    assert retry.status_code == 200
    assert retry.json() == first.json()
    assert retry.headers.get("Idempotent-Replayed") == "true"
    assert "Idempotent-Replayed" not in first.headers
    assert _count_categories(db_session, "Hielo") == 1


def test_same_key_with_other_body_is_rejected(login, make_user):
    client = login(make_user("user"))
    key = str(uuid.uuid4())

    client.post(URL, json={"name": "Hielo"}, headers={"Idempotency-Key": key})
    response = client.post(URL, json={"name": "Vasos"}, headers={"Idempotency-Key": key})

    assert response.status_code == 422


def test_failed_request_releases_the_key(login, make_user, db_session):
    client = login(make_user("user"))
    key = str(uuid.uuid4())

    invalid = client.post(URL, json={"name": ""}, headers={"Idempotency-Key": key})

    assert invalid.status_code == 422
    assert db_session.scalar(select(func.count()).select_from(IdempotencyKey)) == 0


def test_key_in_progress_asks_to_retry(login, make_user, db_session):
    user = make_user("user")
    client = login(user)
    key = str(uuid.uuid4())
    body = b'{"name":"Hielo"}'
    db_session.add(
        IdempotencyKey(
            user_id=user.id,
            key=key,
            method="POST",
            path=URL,
            request_hash=_hash("POST", URL, b"", body),
            status=IN_PROGRESS,
        )
    )
    db_session.commit()

    response = client.post(
        URL, content=body, headers={"Idempotency-Key": key, "Content-Type": "application/json"}
    )

    # Solo este 409 lleva Retry-After: la app lo reintenta; los de negocio quedan rechazados
    assert response.status_code == 409
    assert response.headers.get("Retry-After") == "5"
    assert _count_categories(db_session, "Hielo") == 0


def test_keys_are_scoped_per_user(client, make_user, db_session, login):
    key = str(uuid.uuid4())

    login(make_user("user", username="vendedor_a")).post(
        URL, json={"name": "Hielo"}, headers={"Idempotency-Key": key}
    )
    second = login(make_user("user", username="vendedor_b")).post(
        URL, json={"name": "Vasos"}, headers={"Idempotency-Key": key}
    )

    assert second.status_code == 200
    assert "Idempotent-Replayed" not in second.headers


def test_without_header_nothing_changes(login, make_user, db_session):
    client = login(make_user("user"))

    client.post(URL, json={"name": "Hielo"})
    # Sin clave, el reintento se ejecuta de nuevo y choca con el nombre repetido
    second = client.post(URL, json={"name": "Hielo"})

    assert second.status_code == 409
    assert "Idempotency" not in second.json()["detail"]
    assert "Retry-After" not in second.headers
    assert "Idempotent-Replayed" not in second.headers
    assert db_session.scalar(select(func.count()).select_from(IdempotencyKey)) == 0


def test_key_without_session_still_gets_401(client):
    response = client.post(URL, json={"name": "Hielo"}, headers={"Idempotency-Key": "abc"})

    assert response.status_code == 401
