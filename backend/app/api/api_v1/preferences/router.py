from typing import List

from fastapi import APIRouter, Depends
from sqlalchemy.orm import Session

from app.api.api_v1.auth.dependencies import get_current_user
from app.api.api_v1.preferences.schema import (
    TableKey,
    TableViewResponse,
    TableViewUpdate,
)
from app.api.api_v1.preferences.service import PreferenceService
from app.core.db.session import get_db

router = APIRouter()


@router.get("/table-views", response_model=List[TableViewResponse])
def get_table_views(
    db: Session = Depends(get_db),
    current_user=Depends(get_current_user),
):
    """Vistas que el usuario de la sesión eligió; las demás tablas usan la vista por defecto."""
    return PreferenceService(db).get_table_views(current_user.id)


@router.put("/table-views/{table_key}", response_model=TableViewResponse)
def set_table_view(
    table_key: TableKey,
    payload: TableViewUpdate,
    db: Session = Depends(get_db),
    current_user=Depends(get_current_user),
):
    return PreferenceService(db).set_table_view(current_user.id, table_key, payload.view)
