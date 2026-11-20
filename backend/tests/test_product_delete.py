"""
Eliminar un producto nunca borra sus lotes de café tostado.

La llave foránea `detail_roasted_coffees.product_id` es RESTRICT: la base de
datos rechaza el borrado aunque el producto no tenga líneas de proceso (caso
de los lotes creados por reempaque o por una entrada a un producto nuevo), y
la API responde 409 indicando los lotes.
"""

from datetime import date, datetime, timezone
from decimal import Decimal

import pytest
from sqlalchemy import text
from sqlalchemy.exc import IntegrityError

from app.models.detail_roasted_coffe import DetailRoastedCoffee
from app.models.farmer import Farmer
from app.models.inventory import Inventory
from app.models.parchment import Parchment
from app.models.person import Person
from app.models.process import Process
from app.models.product import Product, ProductTypeEnum
from app.models.roasted_coffe import RoastedCoffee

URL = "/api/v1/products/delete"


@pytest.fixture
def repacked_lot(db_session):
    """Un lote de una presentación que solo existe por reempaque (sin línea de proceso)."""
    db = db_session
    parchment_product = Product(name="Pergamino", quantity=0, type=ProductTypeEnum.parchment)
    repack = Product(name="Reempaque 500g", quantity=500, type=ProductTypeEnum.processed)
    db.add_all([parchment_product, repack])
    farmer = Farmer(farm_name="La Esperanza", village="Vereda", municipality="Municipio",
                    person=Person(full_name="Ana Caficultora"))
    db.add(farmer)
    db.flush()

    inventory = Inventory(product_id=parchment_product.id,
                          date=datetime(2026, 4, 1, tzinfo=timezone.utc), quantity=100)
    db.add(inventory)
    db.flush()
    parchment = Parchment(
        inventory_id=inventory.id, farmer_id=farmer.id, purchase_price=Decimal("1000000"),
        full_price=Decimal("1250000"), initial_quantity=Decimal("100"),
        remaining_quantity=Decimal("90"), purchase_date=date(2026, 4, 1),
    )
    db.add(parchment)
    db.flush()
    process = Process(
        invoice_number="F-900", process_date=date(2026, 5, 1), parchment_id=parchment.id,
        parchment_kg=Decimal("10"), resultant_kg=Decimal("8"), yield_percentage=Decimal("80"),
        subtotal=Decimal("0"), iva=Decimal("0"), total=Decimal("0"),
    )
    db.add(process)
    db.flush()
    group = RoastedCoffee(process_id=process.id)
    db.add(group)
    db.flush()
    lot = DetailRoastedCoffee(roasted_coffee_id=group.id, product_id=repack.id,
                              quantity=10, remaining_quantity=10)
    db.add(lot)
    db.flush()
    return repack, lot


def test_database_rejects_deleting_a_product_with_lots(db_session, repacked_lot):
    product, lot = repacked_lot

    savepoint = db_session.begin_nested()
    with pytest.raises(IntegrityError):
        db_session.execute(text("DELETE FROM products WHERE id = :id"), {"id": product.id})
    savepoint.rollback()

    assert db_session.get(DetailRoastedCoffee, lot.id) is not None


def test_api_refuses_to_delete_a_product_with_lots(db_session, repacked_lot, login, make_user):
    product, lot = repacked_lot
    client = login(make_user("admin"))

    response = client.delete(f"{URL}/{product.id}")

    assert response.status_code == 409
    assert "lote(s) de inventario maquilado" in response.json()["detail"]
    assert db_session.get(Product, product.id) is not None
    assert db_session.get(DetailRoastedCoffee, lot.id) is not None
