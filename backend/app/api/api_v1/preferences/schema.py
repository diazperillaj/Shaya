from typing import Annotated, Literal

from pydantic import BaseModel, ConfigDict, StringConstraints

TableKey = Annotated[str, StringConstraints(pattern=r"^[a-z0-9_]{1,60}$")]
TableViewOption = Literal["table", "cards"]


class TableViewUpdate(BaseModel):
    view: TableViewOption


class TableViewResponse(BaseModel):
    table_key: str
    view: TableViewOption

    model_config = ConfigDict(from_attributes=True)
