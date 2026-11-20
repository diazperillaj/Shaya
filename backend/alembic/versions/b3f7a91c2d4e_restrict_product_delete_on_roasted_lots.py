"""restrict product delete on roasted lots

La llave foránea `detail_roasted_coffees.product_id` pasa de ON DELETE
CASCADE a ON DELETE RESTRICT: eliminar un producto ya no borra en cascada
sus lotes de café tostado. Un producto con lotes queda protegido en la base
de datos, igual que con sus líneas de proceso, costos e inventarios.

El downgrade restaura la regla CASCADE.

Revision ID: b3f7a91c2d4e
Revises: 1e889c6528ea
Create Date: 2026-11-13

"""
from typing import Sequence, Union

from alembic import op


# revision identifiers, used by Alembic.
revision: str = 'b3f7a91c2d4e'
down_revision: Union[str, Sequence[str], None] = '1e889c6528ea'
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None

FK_NAME = 'detail_roasted_coffees_product_id_fkey'


def _recreate(ondelete: str) -> None:
    op.drop_constraint(FK_NAME, 'detail_roasted_coffees', type_='foreignkey')
    op.create_foreign_key(
        FK_NAME, 'detail_roasted_coffees', 'products',
        ['product_id'], ['id'], ondelete=ondelete,
    )


def upgrade() -> None:
    _recreate('RESTRICT')


def downgrade() -> None:
    _recreate('CASCADE')
