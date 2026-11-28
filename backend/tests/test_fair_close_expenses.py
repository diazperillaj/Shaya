"""
Cierre de una feria: sus gastos salen a gastos generales y su venta se
identifica por la feria.

Antes, cerrar una feria solo sacaba las ventas: el gasto de la feria no
existía para la empresa y la venta consolidada quedaba sin cliente.
"""

from datetime import date, datetime, timezone
from decimal import Decimal

import pytest

from app.models.detail_roasted_coffe import DetailRoastedCoffee
from app.models.expense_category import ExpenseCategory
from app.models.fair import Fair, FairStatusEnum
from app.models.fair_expense import ExpenseCategoryEnum, FairExpense
from app.models.fair_inventory import FairInventory
from app.models.fair_sale import FairSale
from app.models.general_expense import GeneralExpense
from app.models.inventory import Inventory
from app.models.parchment import Parchment
from app.models.payment_method import PaymentMethod
from app.models.person import Person
from app.models.farmer import Farmer
from app.models.process import Process
from app.models.product import Product, ProductTypeEnum
from app.models.roasted_coffe import RoastedCoffee

FAIRS_URL = "/api/v1/fairs"
GENERAL_URL = "/api/v1/general-expenses"
SALES_URL = "/api/v1/sales"
UTC = timezone.utc


@pytest.fixture
def admin(make_user):
    return make_user("admin")


@pytest.fixture
def fair(db_session, admin):
    """Feria abierta con un lote asignado, una venta y dos gastos."""
    db = db_session
    parchment_product = Product(name="Pergamino", quantity=0, type=ProductTypeEnum.parchment)
    ground = Product(name="500g Molido", quantity=0, type=ProductTypeEnum.processed)
    farmer = Farmer(
        farm_name="La Esperanza", village="Vereda", municipality="Municipio",
        person=Person(full_name="Ana Caficultora"),
    )
    cash = PaymentMethod(name="Efectivo feria")
    db.add_all([parchment_product, ground, farmer, cash])
    db.flush()

    inventory = Inventory(product_id=parchment_product.id, date=datetime(2026, 4, 1, tzinfo=UTC), quantity=100)
    db.add(inventory)
    db.flush()
    parchment = Parchment(
        inventory_id=inventory.id, farmer_id=farmer.id, variety="Castillo",
        purchase_price=Decimal("1000"), full_price=Decimal("1000"),
        initial_quantity=Decimal("100"), remaining_quantity=Decimal("0"),
        purchase_date=date(2026, 4, 1),
    )
    db.add(parchment)
    db.flush()
    process = Process(
        invoice_number="F-900", process_date=date(2026, 5, 1), parchment_id=parchment.id,
        parchment_kg=Decimal("100"), resultant_kg=Decimal("80"), yield_percentage=Decimal("80"),
        subtotal=Decimal("0"), iva=Decimal("0"), total=Decimal("0"),
    )
    db.add(process)
    db.flush()
    lot = RoastedCoffee(process_id=process.id)
    db.add(lot)
    db.flush()
    drc = DetailRoastedCoffee(roasted_coffee_id=lot.id, product_id=ground.id, quantity=10, remaining_quantity=5)
    db.add(drc)
    db.flush()

    f = Fair(
        name="Mercado Campesino", start_datetime=datetime(2026, 6, 1, 9, tzinfo=UTC),
        status=FairStatusEnum.open, user_id=admin.id,
    )
    db.add(f)
    db.flush()

    inv = FairInventory(
        fair_id=f.id, detail_roasted_coffee_id=drc.id,
        initial_quantity=5, remaining_quantity=3, unit_value=Decimal("30000"),
    )
    db.add(inv)
    db.flush()
    db.add(FairSale(
        fair_id=f.id, fair_inventory_id=inv.id, payment_method_id=cash.id,
        sale_datetime=datetime(2026, 6, 1, 11, tzinfo=UTC), quantity=2,
        unit_value=Decimal("30000"), total=Decimal("60000"),
    ))
    db.add_all([
        FairExpense(
            fair_id=f.id, user_id=admin.id, category=ExpenseCategoryEnum.food,
            description="Almuerzos del equipo", amount=Decimal("45000"),
            expense_datetime=datetime(2026, 6, 1, 13, tzinfo=UTC),
        ),
        FairExpense(
            fair_id=f.id, user_id=admin.id, category=ExpenseCategoryEnum.transport,
            description="Transporte del stand", amount=Decimal("80000"),
            expense_datetime=datetime(2026, 6, 1, 8, tzinfo=UTC),
        ),
    ])
    db.commit()
    return f


def mirrors(db_session, fair):
    return (
        db_session.query(GeneralExpense)
        .join(FairExpense, GeneralExpense.fair_expense_id == FairExpense.id)
        .filter(FairExpense.fair_id == fair.id)
        .all()
    )


def test_open_fair_keeps_its_expenses_to_itself(db_session, fair):
    assert mirrors(db_session, fair) == []


def test_closing_a_fair_moves_its_expenses_to_general_expenses(login, admin, db_session, fair):
    response = login(admin).post(f"{FAIRS_URL}/{fair.id}/close")

    assert response.status_code == 200
    moved = {
        (m.description, m.amount, m.category.name, m.expense_date)
        for m in mirrors(db_session, fair)
    }
    assert moved == {
        ("Almuerzos del equipo", Decimal("45000.00"), "Alimentación", date(2026, 6, 1)),
        ("Transporte del stand", Decimal("80000.00"), "Transporte", date(2026, 6, 1)),
    }


def test_moved_expense_names_the_fair_in_the_expenses_tab(login, admin, db_session, fair):
    client = login(admin)
    client.post(f"{FAIRS_URL}/{fair.id}/close")

    rows = client.get(f"{GENERAL_URL}/get").json()

    from_fair = [r for r in rows if r["fair"] is not None]
    assert len(from_fair) == 2
    assert {r["fair"]["name"] for r in from_fair} == {"Mercado Campesino"}


def test_editing_a_fair_expense_updates_its_general_expense(login, admin, db_session, fair):
    client = login(admin)
    client.post(f"{FAIRS_URL}/{fair.id}/close")
    expense = (
        db_session.query(FairExpense)
        .filter(FairExpense.fair_id == fair.id, FairExpense.amount == Decimal("45000.00"))
        .one()
    )

    response = client.put(
        f"{FAIRS_URL}/{fair.id}/expenses/{expense.id}",
        json={
            "category": "supplies",
            "description": "Vasos y servilletas",
            "amount": 52000,
            "expense_datetime": "2026-06-02T13:00:00Z",
        },
    )

    assert response.status_code == 200
    mirror = db_session.query(GeneralExpense).filter_by(fair_expense_id=expense.id).one()
    db_session.refresh(mirror)
    assert mirror.description == "Vasos y servilletas"
    assert mirror.amount == Decimal("52000.00")
    assert mirror.expense_date == date(2026, 6, 2)
    assert mirror.category.name == "Insumos"


def test_deleting_a_fair_expense_removes_its_general_expense(login, admin, db_session, fair):
    client = login(admin)
    client.post(f"{FAIRS_URL}/{fair.id}/close")
    expense = (
        db_session.query(FairExpense)
        .filter(FairExpense.fair_id == fair.id, FairExpense.amount == Decimal("80000.00"))
        .one()
    )
    expense_id = expense.id

    response = client.delete(f"{FAIRS_URL}/{fair.id}/expenses/{expense_id}")

    assert response.status_code == 200
    assert db_session.query(GeneralExpense).filter_by(fair_expense_id=expense_id).first() is None
    assert len(mirrors(db_session, fair)) == 1


def test_deleting_the_fair_removes_its_general_expenses(login, admin, db_session, fair):
    client = login(admin)
    client.post(f"{FAIRS_URL}/{fair.id}/close")

    response = client.delete(f"{FAIRS_URL}/delete/{fair.id}")

    assert response.status_code == 200
    assert (
        db_session.query(GeneralExpense)
        .filter(GeneralExpense.fair_expense_id.isnot(None))
        .count()
        == 0
    )


def test_consolidated_sale_is_identified_by_its_fair(login, admin, db_session, fair):
    client = login(admin)
    closed = client.post(f"{FAIRS_URL}/{fair.id}/close").json()

    sale = client.get(f"{SALES_URL}/get/{closed['sale_id']}").json()

    assert sale["customer"] is None
    assert sale["fair"] == {"id": fair.id, "name": "Mercado Campesino"}


def test_a_normal_sale_has_no_fair(login, admin, db_session, fair):
    """La venta de una feria se distingue; las demás siguen sin feria."""
    client = login(admin)
    client.post(f"{FAIRS_URL}/{fair.id}/close")

    rows = client.get(f"{SALES_URL}/get").json()

    assert [r["fair"] is not None for r in rows] == [True]


def test_food_category_is_created_once(login, admin, db_session, fair):
    client = login(admin)
    client.post(f"{FAIRS_URL}/{fair.id}/close")

    assert db_session.query(ExpenseCategory).filter_by(name="Alimentación").count() == 1
