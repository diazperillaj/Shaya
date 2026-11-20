"""
Borra las claves de idempotencia antiguas.

Una clave solo sirve mientras el cliente pueda reintentar la petición; pasado
ese tiempo es un registro que crece sin uso.

    python -m scripts.purge_idempotency_keys            # más de 30 días
    python -m scripts.purge_idempotency_keys --days 60
"""

import argparse

from app import models_registry  # noqa: F401
from app.core.db.session import SessionLocal
from app.core.idempotency.service import purge_older_than


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[1])
    parser.add_argument("--days", type=int, default=30, help="Antigüedad mínima en días")
    args = parser.parse_args()

    with SessionLocal() as db:
        removed = purge_older_than(db, args.days)
    print(f"Claves borradas: {removed}")


if __name__ == "__main__":
    main()
