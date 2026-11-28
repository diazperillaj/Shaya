"""link fair expenses to general expenses

`general_expenses` gana `fair_expense_id`: el espejo en gastos generales del
gasto de una feria, que se crea al cerrarla.

- El vínculo es con el gasto de la feria, no con la feria, para poder
  sincronizar cada gasto por separado y no duplicarlo.
- Único: un gasto de feria tiene a lo sumo un espejo.
- FK CASCADE: si el gasto de la feria desaparece (o la feria completa, que
  borra sus gastos en cascada), su espejo se va con él.

Solo cambia el esquema. Las ferias ya cerradas quedan como están, porque sus
gastos se registraron a mano en la pestaña Gastos.

Revision ID: a1c73f0d5b82
Revises: c8e2f4a6b1d3
Create Date: 2026-11-28

"""
from typing import Sequence, Union

from alembic import op
import sqlalchemy as sa


# revision identifiers, used by Alembic.
revision: str = 'a1c73f0d5b82'
down_revision: Union[str, Sequence[str], None] = 'c8e2f4a6b1d3'
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    op.add_column('general_expenses', sa.Column('fair_expense_id', sa.Integer(), nullable=True))
    op.create_foreign_key(
        'general_expenses_fair_expense_id_fkey', 'general_expenses', 'fair_expenses',
        ['fair_expense_id'], ['id'], ondelete='CASCADE',
    )
    op.create_unique_constraint(
        'uq_general_expense_fair_expense_id', 'general_expenses', ['fair_expense_id']
    )


def downgrade() -> None:
    # Los espejos pierden su origen, así que se eliminan con la columna.
    op.execute('DELETE FROM general_expenses WHERE fair_expense_id IS NOT NULL')
    op.drop_constraint(
        'uq_general_expense_fair_expense_id', 'general_expenses', type_='unique'
    )
    op.drop_constraint(
        'general_expenses_fair_expense_id_fkey', 'general_expenses', type_='foreignkey'
    )
    op.drop_column('general_expenses', 'fair_expense_id')
