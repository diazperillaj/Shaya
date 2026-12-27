from sqlalchemy import CheckConstraint, ForeignKey, Integer, String
from sqlalchemy.orm import Mapped, mapped_column

from app.core.db.base import Base


class UserTableView(Base):
    """
    Cómo prefiere ver un usuario cada tabla de la aplicación: en filas
    (`table`) o en tarjetas (`cards`).

    `table_key` es el nombre que la interfaz le da a la tabla (p. ej. `sales`).
    Solo hay fila para las tablas en las que el usuario eligió una vista.
    """

    __tablename__ = "user_table_views"
    __table_args__ = (
        CheckConstraint("view IN ('table', 'cards')", name="ck_user_table_views_view"),
    )

    user_id: Mapped[int] = mapped_column(
        Integer, ForeignKey("users.id", ondelete="CASCADE"), primary_key=True
    )
    table_key: Mapped[str] = mapped_column(String(60), primary_key=True)
    view: Mapped[str] = mapped_column(String(10), nullable=False)
