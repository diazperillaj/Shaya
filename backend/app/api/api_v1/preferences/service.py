from typing import List

from fastapi import HTTPException, status
from sqlalchemy.dialects.postgresql import insert
from sqlalchemy.exc import SQLAlchemyError
from sqlalchemy.orm import Session

from app.api.api_v1.preferences.schema import TableViewOption, TableViewResponse
from app.models.user_table_view import UserTableView


class PreferenceService:
    """Preferencias de interfaz de cada usuario."""

    def __init__(self, db: Session):
        self.db = db

    def get_table_views(self, user_id: int) -> List[UserTableView]:
        return (
            self.db.query(UserTableView)
            .filter(UserTableView.user_id == user_id)
            .order_by(UserTableView.table_key)
            .all()
        )

    def set_table_view(
        self, user_id: int, table_key: str, view: TableViewOption
    ) -> TableViewResponse:
        # Una sola sentencia: dos clics seguidos no chocan por la llave primaria
        statement = (
            insert(UserTableView)
            .values(user_id=user_id, table_key=table_key, view=view)
            .on_conflict_do_update(
                index_elements=[UserTableView.user_id, UserTableView.table_key],
                set_={"view": view},
            )
        )
        try:
            self.db.execute(statement)
            self.db.commit()
        except SQLAlchemyError:
            self.db.rollback()
            raise HTTPException(
                status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
                detail="Error al guardar la vista de la tabla",
            )
        return TableViewResponse(table_key=table_key, view=view)
