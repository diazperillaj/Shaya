"""
La app móvil inicia sesión con `/auth/token` y envía el token en
`Authorization: Bearer`. La cookie de la web sigue funcionando igual.
"""

from app.core.security import create_access_token, get_password_hash


def _bearer(user) -> dict:
    return {"Authorization": f"Bearer {create_access_token({'sub': str(user.id)})}"}


def test_token_endpoint_returns_bearer_token(client, make_user, db_session):
    user = make_user("user", username="vendedor")
    user.hashed_password = get_password_hash("secreto123")
    db_session.flush()

    response = client.post(
        "/api/v1/auth/token", json={"username": "vendedor", "password": "secreto123"}
    )

    assert response.status_code == 200
    body = response.json()
    assert body["token_type"] == "bearer"
    assert body["expires_in"] == 168 * 3600
    assert body["user"]["username"] == "vendedor"
    assert "access_token" not in response.cookies

    me = client.get(
        "/api/v1/auth/me", headers={"Authorization": f"Bearer {body['access_token']}"}
    )
    assert me.status_code == 200


def test_token_endpoint_rejects_bad_credentials(client, make_user, db_session):
    user = make_user("user", username="vendedor")
    user.hashed_password = get_password_hash("secreto123")
    db_session.flush()

    response = client.post(
        "/api/v1/auth/token", json={"username": "vendedor", "password": "otraclave"}
    )

    assert response.status_code == 401


def test_bearer_opens_staff_routes(client, make_user):
    user = make_user("user")

    response = client.get("/api/v1/payment-methods/get", headers=_bearer(user))

    assert response.status_code != 401
    assert response.status_code != 403


def test_invalid_bearer_is_rejected(client):
    response = client.get("/api/v1/auth/me", headers={"Authorization": "Bearer no-es-un-token"})

    assert response.status_code == 401


def test_farmer_bearer_gets_403_on_staff_routes(client, make_user):
    farmer = make_user("farmer")

    response = client.get("/api/v1/customers/get", headers=_bearer(farmer))

    assert response.status_code == 403
