"""
Vista (filas o tarjetas) que cada usuario elige en cada tabla: se recuerda en
la base, es propia de cada usuario y sirve a todos los roles.
"""

import pytest

from app.models.user_table_view import UserTableView

URL = "/api/v1/preferences/table-views"


def saved(client):
    response = client.get(URL)
    assert response.status_code == 200
    return {row["table_key"]: row["view"] for row in response.json()}


@pytest.mark.parametrize("role", ["admin", "user", "farmer"])
def test_choice_is_remembered(make_user, login, role):
    client = login(make_user(role))
    assert saved(client) == {}

    response = client.put(f"{URL}/sales", json={"view": "cards"})

    assert response.status_code == 200
    assert response.json() == {"table_key": "sales", "view": "cards"}
    assert saved(client) == {"sales": "cards"}


def test_last_choice_wins_and_tables_are_independent(make_user, login):
    client = login(make_user("admin"))

    client.put(f"{URL}/sales", json={"view": "cards"})
    client.put(f"{URL}/customers", json={"view": "cards"})
    client.put(f"{URL}/sales", json={"view": "table"})

    assert saved(client) == {"customers": "cards", "sales": "table"}


def test_each_user_has_its_own_views(make_user, login):
    admin, staff = make_user("admin"), make_user("user")
    login(admin).put(f"{URL}/sales", json={"view": "cards"})

    assert saved(login(staff)) == {}


@pytest.mark.parametrize(
    "table_key, view",
    [("sales", "grid"), ("sales", None), ("Ventas del mes", "cards"), ("x" * 61, "cards")],
)
def test_invalid_choice_is_rejected(make_user, login, table_key, view):
    client = login(make_user("admin"))

    assert client.put(f"{URL}/{table_key}", json={"view": view}).status_code == 422
    assert saved(client) == {}


def test_views_do_not_block_deleting_the_user(db_session, make_user, login):
    staff = make_user("user")
    login(staff).put(f"{URL}/sales", json={"view": "cards"})
    staff_id = staff.id

    response = login(make_user("admin")).delete(f"/api/v1/users/delete/{staff_id}")

    assert response.status_code == 200
    assert db_session.query(UserTableView).filter_by(user_id=staff_id).count() == 0
