"""
Gastos de feria espejados en gastos generales (`fair_expense_id`).

La feria es la dueña del dato: su gasto se ve en la pestaña Gastos, pero no
se edita ni se elimina desde ahí, y si el gasto de la feria desaparece, su
espejo se va con él.
"""

from datetime import date, datetime, timezone
from decimal import Decimal

import pytest
from sqlalchemy import delete

from app.models.expense_category import ExpenseCategory
from app.models.fair import Fair, FairStatusEnum
from app.models.fair_expense import ExpenseCategoryEnum, FairExpense
from app.models.general_expense import GeneralExpense

GENERAL_URL = "/api/v1/general-expenses"
UTC = timezone.utc


@pytest.fixture
def admin(make_user):
    return make_user("admin")


@pytest.fixture
def category(db_session):
    return db_session.query(ExpenseCategory).filter_by(name="Transporte").one()


@pytest.fixture
def mirrored(db_session, admin, category):
    """Un gasto de feria con su espejo en gastos generales."""
    db = db_session
    fair = Fair(
        name="Expoartesanías",
        start_datetime=datetime(2026, 6, 1, 9, tzinfo=UTC),
        status=FairStatusEnum.closed,
        user_id=admin.id,
    )
    db.add(fair)
    db.flush()

    fair_expense = FairExpense(
        fair_id=fair.id,
        user_id=admin.id,
        category=ExpenseCategoryEnum.transport,
        description="Transporte del stand",
        amount=Decimal("80000"),
        expense_datetime=datetime(2026, 6, 1, 10, tzinfo=UTC),
    )
    db.add(fair_expense)
    db.flush()

    general = GeneralExpense(
        expense_date=date(2026, 6, 1),
        amount=Decimal("80000"),
        category_id=category.id,
        fair_expense_id=fair_expense.id,
        description="Transporte del stand",
        created_by=admin.id,
    )
    db.add(general)
    db.commit()

    return {"fair": fair, "fair_expense": fair_expense, "general": general}


def test_expense_from_fair_names_its_origin(login, admin, mirrored):
    response = login(admin).get(f"{GENERAL_URL}/get/{mirrored['general'].id}")

    assert response.status_code == 200
    body = response.json()
    assert body["fair_expense_id"] == mirrored["fair_expense"].id
    assert body["fair"] == {"id": mirrored["fair"].id, "name": "Expoartesanías"}


def test_plain_expense_has_no_fair(login, admin, category):
    client = login(admin)
    created = client.post(
        f"{GENERAL_URL}/create",
        json={
            "expense_date": "2026-06-02",
            "amount": 15000,
            "category_id": category.id,
            "description": "Papelería",
        },
    )

    assert created.status_code == 200
    assert created.json()["fair_expense_id"] is None
    assert created.json()["fair"] is None


def test_expense_from_fair_cannot_be_updated_here(login, admin, db_session, mirrored):
    expense = mirrored["general"]

    response = login(admin).put(
        f"{GENERAL_URL}/update/{expense.id}",
        json={"amount": 999},
    )

    assert response.status_code == 400
    assert "Expoartesanías" in response.json()["detail"]
    db_session.refresh(expense)
    assert expense.amount == Decimal("80000.00")


def test_expense_from_fair_cannot_be_deleted_here(login, admin, db_session, mirrored):
    expense = mirrored["general"]

    response = login(admin).delete(f"{GENERAL_URL}/delete/{expense.id}")

    assert response.status_code == 400
    assert "Expoartesanías" in response.json()["detail"]
    assert db_session.get(GeneralExpense, expense.id) is not None


def test_deleting_the_fair_expense_removes_its_mirror(db_session, mirrored):
    expense_id = mirrored["general"].id

    db_session.execute(
        delete(FairExpense).where(FairExpense.id == mirrored["fair_expense"].id)
    )
    db_session.commit()

    assert db_session.get(GeneralExpense, expense_id) is None
