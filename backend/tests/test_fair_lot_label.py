"""
Etiqueta de lote en ferias: "ID - Variedad | Presentación".

Dos bolsas de la misma presentación que vienen de lotes distintos deben
distinguirse en el detalle de la feria y no mezclarse en el reporte.
"""

from datetime import date, datetime, timezone
from decimal import Decimal

import pytest

from app.models.detail_roasted_coffe import DetailRoastedCoffee
from app.models.fair import Fair, FairStatusEnum
from app.models.fair_inventory import FairInventory
from app.models.fair_sale import FairSale
from app.models.farmer import Farmer
from app.models.inventory import Inventory
from app.models.parchment import Parchment
from app.models.payment_method import PaymentMethod
from app.models.person import Person
from app.models.process import Process
from app.models.product import Product, ProductTypeEnum
from app.models.roasted_coffe import RoastedCoffee

URL = "/api/v1/fairs"
UTC = timezone.utc


@pytest.fixture
def admin(make_user):
    return make_user("admin")


@pytest.fixture
def fair(db_session, admin):
    """Una feria con '500g Molido' de dos lotes: uno Castillo y uno sin variedad."""
    db = db_session
    parchment_product = Product(name="Pergamino", quantity=0, type=ProductTypeEnum.parchment)
    ground = Product(name="500g Molido", quantity=0, type=ProductTypeEnum.processed)
    farmer = Farmer(farm_name="La Esperanza", village="Vereda", municipality="Municipio",
                    person=Person(full_name="Ana Caficultora"))
    cash = PaymentMethod(name="Efectivo prueba")
    db.add_all([parchment_product, ground, farmer, cash])
    db.flush()

    def lot(variety, invoice):
        inventory = Inventory(product_id=parchment_product.id, date=datetime(2026, 4, 1, tzinfo=UTC), quantity=100)
        db.add(inventory)
        db.flush()
        parchment = Parchment(
            inventory_id=inventory.id, farmer_id=farmer.id, variety=variety,
            purchase_price=Decimal("1000"), full_price=Decimal("1000"),
            initial_quantity=Decimal("100"), remaining_quantity=Decimal("0"),
            purchase_date=date(2026, 4, 1),
        )
        db.add(parchment)
        db.flush()
        process = Process(
            invoice_number=invoice, process_date=date(2026, 5, 1), parchment_id=parchment.id,
            parchment_kg=Decimal("100"), resultant_kg=Decimal("80"), yield_percentage=Decimal("80"),
            subtotal=Decimal("0"), iva=Decimal("0"), total=Decimal("0"),
        )
        db.add(process)
        db.flush()
        roasted = RoastedCoffee(process_id=process.id)
        db.add(roasted)
        db.flush()
        drc = DetailRoastedCoffee(roasted_coffee_id=roasted.id, product_id=ground.id, quantity=10, remaining_quantity=5)
        db.add(drc)
        db.flush()
        return roasted, drc

    castillo, castillo_drc = lot("Castillo", "F-1")
    plain, plain_drc = lot(None, "F-2")

    f = Fair(name="Mercado", start_datetime=datetime(2026, 6, 1, 15, tzinfo=UTC),
             status=FairStatusEnum.open, user_id=admin.id)
    db.add(f)
    db.flush()
    for drc in (castillo_drc, plain_drc):
        inv = FairInventory(fair_id=f.id, detail_roasted_coffee_id=drc.id,
                            initial_quantity=5, remaining_quantity=4, unit_value=Decimal("30000"))
        db.add(inv)
        db.flush()
        db.add(FairSale(fair_id=f.id, fair_inventory_id=inv.id, payment_method_id=cash.id,
                        sale_datetime=datetime(2026, 6, 1, 16, tzinfo=UTC), quantity=1,
                        unit_value=Decimal("30000"), total=Decimal("30000")))
    db.flush()

    return {
        "fair": f,
        "castillo": f"{castillo.id} - Castillo | 500g Molido",
        "plain": f"{plain.id} | 500g Molido",
    }


def test_fair_detail_exposes_lot_and_variety(login, admin, fair):
    response = login(admin).get(f"{URL}/get/{fair['fair'].id}")

    assert response.status_code == 200
    varieties = sorted(
        (i["detail_roasted_coffee"]["roasted_coffee_id"], i["detail_roasted_coffee"]["variety"])
        for i in response.json()["inventory"]
    )
    assert [v for _, v in varieties] == ["Castillo", None]


def test_report_separates_lots_of_same_presentation(login, admin, fair):
    response = login(admin).get(f"{URL}/{fair['fair'].id}/report")

    assert response.status_code == 200
    body = response.json()
    expected = {fair["castillo"], fair["plain"]}
    assert set(body["sales_by_product"]["labels"]) == expected
    assert {i["product_name"] for i in body["inventory_status"]} == expected
