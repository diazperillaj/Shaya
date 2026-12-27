"""add user table views

Tabla `user_table_views`: la vista (filas o tarjetas) que cada usuario eligió
en cada tabla de la aplicación.

FK CASCADE: las preferencias se van con el usuario y no impiden borrarlo.

Revision ID: f4b8d2e6a913
Revises: a1c73f0d5b82
Create Date: 2026-12-26

"""
from typing import Sequence, Union

from alembic import op
import sqlalchemy as sa


# revision identifiers, used by Alembic.
revision: str = 'f4b8d2e6a913'
down_revision: Union[str, Sequence[str], None] = 'a1c73f0d5b82'
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    op.create_table(
        'user_table_views',
        sa.Column('user_id', sa.Integer(), nullable=False),
        sa.Column('table_key', sa.String(length=60), nullable=False),
        sa.Column('view', sa.String(length=10), nullable=False),
        sa.CheckConstraint("view IN ('table', 'cards')", name='ck_user_table_views_view'),
        sa.ForeignKeyConstraint(['user_id'], ['users.id'], ondelete='CASCADE'),
        sa.PrimaryKeyConstraint('user_id', 'table_key'),
    )


def downgrade() -> None:
    op.drop_table('user_table_views')
