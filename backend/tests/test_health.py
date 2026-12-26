"""El estado del servicio es público y refleja si la base responde."""

from sqlalchemy.exc import OperationalError

from app.core.db.session import get_db
from app.main import app


class BrokenSession:
    def execute(self, *_):
        raise OperationalError("SELECT 1", {}, Exception("servidor: db, clave: secreta"))


def test_health_is_public(client):
    response = client.get("/api/v1/health")

    assert response.status_code == 200
    assert response.json()["dependencias"] == {"db": "ok"}


def test_health_reports_a_database_failure(client):
    previous = app.dependency_overrides.get(get_db)
    app.dependency_overrides[get_db] = BrokenSession
    try:
        response = client.get("/api/v1/health")
    finally:
        if previous:
            app.dependency_overrides[get_db] = previous
        else:
            app.dependency_overrides.pop(get_db)

    assert response.status_code == 503
    assert response.json()["dependencias"] == {"db": "error"}
    # El detalle del error queda en el registro, no en la respuesta
    assert "secreta" not in response.text
