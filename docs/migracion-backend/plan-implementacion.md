# Migración del backend — plan de implementación (beta)

**Estado:** borrador para revisión · Especificación: [especificacion.md](especificacion.md)

El plan avanza por fases cortas. Cada fase termina con algo desplegable y verificable, y
ninguna deja el sistema en un estado que no se pueda revertir. El tamaño (S/M/L/XL) es
relativo, no una fecha.

## Resumen

| Fase | Entrega | Tamaño | Python sigue atendiendo |
|---|---|---|---|
| 0 | Contrato congelado, línea base de rendimiento y arnés de paridad | M | Todo |
| 1 | Servicio `ml` extraído; el backend Python ya no carga scikit-learn | M | Todo, la proyección vía `ml` |
| 2 | Plataforma Go delante de Python, sin módulos propios (solo proxy) | L | Todo, a través de Go |
| 3 | Propiedad del schema pasa a goose; roles de base separados | S | Todo |
| 4 | Autenticación y catálogos en Go | M | Negocio y cultivo |
| 5 | Inventario y producción en Go | L | Comercial y cultivo |
| 6 | Ventas, ferias y tablero de negocio en Go | L | Cultivo |
| 7 | Cultivo completo en Go | XL | Nada |
| 8 | Corte final: Python fuera | S | — |
| 9 | Endurecimiento posterior al corte | M | — |

## Definición de terminado de un módulo

Un módulo se activa en `NATIVE_MODULES` solo si cumple todo:

1. Todas sus rutas implementadas con el mismo contrato (§4 de la especificación).
2. Pruebas unitarias de sus reglas de negocio y de integración contra Postgres efímero.
3. **Paridad**: los escenarios del módulo dan la misma respuesta y el mismo efecto en la
   base en Python y en Go, sobre una copia de la base real.
4. Matriz ruta × rol en verde.
5. Escrituras con idempotencia probada (reintento, misma clave con otro cuerpo, clave en
   curso).
6. Carga: igual o mejor que la línea base.
7. golangci-lint, gosec y govulncheck sin hallazgos.
8. Activado en producción y observado unos días sin errores nuevos antes de pasar al
   siguiente módulo grande.

---

## Fase 0 — Preparación

Sin código Go todavía. Deja lista la red de seguridad de toda la migración.

1. Exportar `openapi.json` del backend actual a `docs/migracion-backend/contrato/` como
   referencia congelada.
2. Inventario de las 212 rutas en una tabla: módulo, método, ruta, rol requerido,
   escribe o lee, consumidores (web, móvil). Sirve de lista de chequeo de todo el plan.
3. Catálogo de reglas de serialización observadas: qué campos `Decimal` salen como
   string, qué `datetime` llevan zona, dónde aparecen `null`.
4. Línea base de rendimiento con k6 sobre una copia de la base real (en Docker, nunca la
   base real): 5–6 escenarios representativos.
5. Arnés de paridad: base plantilla restaurada desde un `pg_dump` de solo lectura,
   clonada por escenario; corre una lista de peticiones contra una URL y guarda
   respuestas normalizadas. Primero se usa solo contra Python para generar las
   respuestas de referencia.
6. Acordar la política de schema congelado.

**Listo cuando:** contrato, inventario y línea base en el repositorio; el arnés reproduce
respuestas de Python de forma determinista (mismas respuestas en dos corridas).

## Fase 1 — Servicio `ml`

Va antes que Go porque es pequeño, independiente y reduce lo que hay que migrar.

1. Vista `traced_cherry` en Postgres con la lógica de `traced_cherry_select`; el tablero
   de cultivo, las alertas y las features de Python pasan a leerla. Paridad de esos dos
   módulos antes y después.
2. Crear `ml/`: FastAPI, `features.py` y `predictor.py` movidos, espejo de solo lectura de
   los modelos de cultivo, endpoint interno, `healthz`/`readyz`, token interno.
3. Mover `scripts/farm_ml/` y sus pruebas a `ml/`.
4. Rol `ml_ro` en `scripts/init_db_roles.sql` (idempotente, como los del chatbot).
5. `ProjectionService` en Python llama a `ml` por HTTP (timeout, 503 ante fallo).
6. Quitar numpy, scikit-learn, scipy y joblib del backend Python.
7. Docker: servicio `ml` en red interna; pruebas en `docker-compose.test.yml`.

**Listo cuando:** la proyección de calidad responde igual que antes (paridad) desde la web
y la app; el backend arranca sin dependencias de ML; `ml` no es alcanzable desde fuera.

## Fase 2 — Plataforma Go

La fase más importante para el aprendizaje: todo lo transversal, revisado con calma
porque el resto de módulos lo reutiliza. Se construye en este orden, cada paso con sus
pruebas:

1. Esqueleto `api/`: módulo Go, `cmd/api`, configuración tipada, slog, Dockerfile
   *distroless*, Makefile/tareas, golangci-lint.
2. Servidor HTTP: timeouts, apagado ordenado, recuperación de *panics*, request id, log
   de acceso, `healthz`/`readyz`.
3. Base de datos: pool pgx, sqlc configurado, helper de transacciones, decimales y fechas
   de negocio (`America/Bogota`) en un solo paquete.
4. Errores y validación: respuesta `{detail}`, formato 422 y mensajes personalizados
   idénticos a los actuales.
5. Proxy a Python (`legacyproxy`) y la lista `NATIVE_MODULES`.
6. Autenticación: lectura del token (cookie o Bearer), validación JWT compatible, bcrypt
   compatible, middlewares de rol.
7. Rate limiting en Redis con sus políticas y modo degradado.
8. Idempotencia con la misma tabla y el mismo hash que Python.
9. CORS desde configuración, verificación de origen en escrituras con cookie,
   encabezados de seguridad.
10. Métricas y `pprof` internos.
11. Docker Compose: servicio `api`; nginx apunta `/api/` a `api`. CI con pruebas, lint y
    escaneo de vulnerabilidades.

**Listo cuando:** en producción todo el tráfico de `/api/` pasa por Go y llega a Python
sin una sola diferencia (paridad completa a través del proxy), y el rate limiting ya
protege el login. Revertir = nginx de vuelta a `backend`.

## Fase 3 — Schema y roles

1. Migración base de goose desde `pg_dump --schema-only` en el `head` de Alembic,
   verificada contra una base nueva (mismo schema exacto que producción).
2. `api` corre goose al arrancar; el backend Python deja de correr Alembic.
3. Roles `shaya_migrator` y `shaya_api`, con `statement_timeout`; `api` deja de usar el
   usuario dueño.

**Listo cuando:** una base nueva creada solo con goose es idéntica a la de producción y
producción arranca con los roles separados.

## Fase 4 — Autenticación y catálogos

El primer módulo de negocio es la referencia de todos los demás: se escribe, se revisa y
se ajusta la plantilla antes de seguir.

1. `auth`: `/login`, `/token`, `/me`, `/logout`.
2. `payment_methods` y `expense_categories` (los más simples: fijan la plantilla).
3. `products` (incluye la regla de borrado protegido).
4. `customers` y `farmers` (herencia de `persons`).
5. `users` (solo personal; las cuentas de caficultor las crea cultivo).

**Listo cuando:** los seis módulos cumplen la definición de terminado y están activos.

## Fase 5 — Inventario y producción

El núcleo transaccional; aquí la paridad de montos es crítica.

1. `inventory` (pergamino: entradas, remanentes, costos de pergamino).
2. `processes` + `cost_service` (proceso, detalle, café tostado generado, ajuste de
   pergamino, costo unitario por bolsa e IVA).
3. `roasted_coffee` y su tablero.
4. `roasted_movements`.
5. `general_expenses` y `product_expenses` (incluye gastos ligados a proceso).

**Listo cuando:** crear, editar y borrar procesos deja la base exactamente igual que con
Python en los escenarios de paridad, incluidos los casos con gastos de proceso.

## Fase 6 — Comercial y tablero

1. `sales`.
2. `fairs` y `fair_products` (el servicio más grande del negocio).
3. `dashboard` de negocio: primera medición seria de rendimiento en consultas pesadas.

## Fase 7 — Cultivo

1. `farm/access`: alcance por finca; base de todo cultivo.
2. Catálogos y estructura: `farms`, `plots`, `employees`, `supplies`, `farmer_accounts`.
3. Registro de campo: `crop_cycles`, `labors`, `day_labors`, `climate_records`,
   `soil_analyses`, `payments`.
4. Poscosecha: `harvests`, `wet_processings`, `dryings`, `quality_evals`, `traceability`.
5. `alert_configs` y el motor de alertas.
6. `dashboard` de cultivo.
7. `quality_projection` como cliente del servicio `ml`.

**Listo cuando:** la matriz ruta × rol cubre los tres roles en todo cultivo (un
caficultor nunca ve fincas ajenas) y todos los módulos están activos.

## Fase 8 — Corte final

1. Todos los módulos activos varios días sin incidentes.
2. Quitar `legacyproxy` y el servicio `backend` de Compose.
3. Archivar Alembic del backend y eliminar `alembic_version`.
4. Eliminar `backend/` (Python); el historial queda en git.
5. Medición final contra la línea base y documentación de arquitectura actualizada.

## Fase 9 — Endurecimiento posterior al corte

Cambios que tocan el token y no convenía hacer con dos backends:

1. `is_active` en usuarios, verificado en cada petición.
2. `token_version` por usuario: cerrar todas las sesiones, invalidar al cambiar
   contraseña o desactivar.
3. Firma asimétrica (EdDSA): `api` único emisor; chatbot y `ml` verifican con la llave
   pública. Rotación con `kid`.
4. Revisión de límites de rate limiting con datos reales de uso.

---

## Forma de trabajo

- Todo en `main` local; al cerrar cada paso se revisa, se arma el commit y el push se hace
  con orden explícita.
- Todo se ejecuta y prueba en Docker; la base real solo se lee (`pg_dump` para copias).
- La plataforma (fase 2) y el primer módulo (fase 4) se construyen explicando las
  decisiones de Go a medida que aparecen, porque fijan la plantilla del resto.
