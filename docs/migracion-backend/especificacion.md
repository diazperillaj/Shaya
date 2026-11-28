# Migración del backend — especificación

**Estado:** borrador para revisión

El backend de Shaya pasa de un monolito modular en Python (FastAPI) a tres piezas:

| Servicio | Lenguaje | Responsabilidad |
|---|---|---|
| **`api`** (monolito modular) | Go + Gin | Todo el negocio: autenticación, catálogos, inventario, procesos, ventas, ferias, gastos, tableros y cultivo. Única puerta de entrada de `/api/v1`. |
| **`ml`** (servicio interno) | Python | Proyección de calidad de los ciclos de cultivo y su pipeline de entrenamiento. Sin acceso público. |
| **`chatbot`** (existente) | Python | Asistente conversacional. No cambia de responsabilidad. |

Objetivos, en orden de prioridad:

1. **Cero regresiones.** La web y la app móvil no cambian una sola línea durante la
   migración: mismas rutas, mismos códigos de estado, mismo JSON.
2. **Igual o más seguro que hoy**, cerrando los huecos conocidos (§6.9).
3. **Más rendimiento medible**: menor latencia p95/p99 bajo concurrencia, menos memoria y
   arranque más rápido, comparados contra una línea base tomada antes de empezar (§9).
4. **Migración reversible por módulo** en cualquier momento.

Fuera de alcance: cambiar el modelo de datos, rediseñar endpoints o agregar
funcionalidad. Las mejoras de contrato se hacen después del corte, versionadas.

---

## 1. Punto de partida

| Pieza | Tamaño |
|---|---|
| Backend Python | ≈ 21 800 líneas en `app/` (≈ 10 200 de cultivo), ≈ 4 900 de pruebas |
| Endpoints | 212 (76 GET, 67 POST, 35 PUT, 34 DELETE) en 17 módulos de negocio y 19 de cultivo |
| Migraciones | 10 de Alembic sobre el schema `public` |
| ML | `farm_operations/ml/` (`features.py`, `predictor.py`, artefacto `quality_model_v1.joblib`) + `scripts/farm_ml/` (generador sintético, entrenamiento, evaluación) |
| Transversales | Sesión por cookie (web) o Bearer (móvil), roles `admin`/`user`/`farmer`, alcance por finca, idempotencia para la cola sin conexión, errores `{detail}` |

Consumidores del backend: frontend web (React), app Android (con cola sin conexión e
`Idempotency-Key`) y, de forma indirecta, el chatbot (valida el mismo JWT y lee la base
con un usuario de solo lectura).

## 2. Decisión: dónde vive el machine learning

El ML se usa en un único punto: `GET` de proyección de calidad (por lote y por fincas),
servido por `ProjectionService`, que resuelve el alcance del usuario y luego llama a
`project_cycles(db, cycle_ids, as_of)`.

**Decisión: un servicio propio `ml/`, no dentro del chatbot.**

| Criterio | `ml/` propio | Dentro del chatbot |
|---|---|---|
| Dependencias | numpy y scikit-learn fijados a la versión del artefacto | El chatbot trae pandas, que arrastra numpy; subir pandas cambiaría numpy y el predictor **rechaza** el modelo si la versión no coincide |
| Exposición | Solo red interna | El chatbot es público en `/chat/`: el ML quedaría detrás de un servicio expuesto |
| Perfil de carga | Inferencia corta y de CPU | Streams SSE largos esperando al LLM externo |
| Despliegue | Reentrenar = redesplegar solo `ml` | Reentrenar = reiniciar el asistente |
| Costo | Un contenedor más (≈ 150–250 MB) | Ninguno |

Si el servidor estuviera corto de memoria, unirlo al chatbot es viable, pero en un
proceso separado dentro de la misma imagen no; se perdería la ventaja de las
dependencias. El chatbot podrá consumir `ml` más adelante (una tool de proyección) por la
misma API interna.

### 2.1 Contrato del servicio `ml`

```
POST /internal/v1/quality-projections
Authorization: Bearer <INTERNAL_TOKEN de quien llama>
X-Request-ID: <propagado>

{ "cycle_ids": [12, 15], "as_of": "2026-11-23" }

200 → { "projections": [ { crop_cycle_id, cycle_number, plot_id, plot_name, farm_id,
                           farm_name, as_of, score, defects_pct, yield_factor,
                           completeness, stages, model_version, disclaimer } ] }
503 → { "detail": "La proyección de calidad no está disponible: ..." }
```

- **La autorización se queda en `api`.** `api` valida sesión y rol, resuelve qué ciclos
  activos puede ver el usuario (alcance por finca) y solo entonces llama a `ml` con ids
  ya autorizados. `ml` nunca decide permisos.
- `GET /healthz` (vivo) y `GET /readyz` (modelo cargado y compatible + base accesible),
  con `model_version`.
- Límite de `cycle_ids` por llamada (p. ej. 500) y tiempo máximo de respuesta.
- `api` llama con timeout corto (≈ 3 s), sin reintentos automáticos sobre 5xx, y traduce
  un fallo de `ml` a `503 {detail}`, igual que hoy cuando falta el modelo.

### 2.2 Datos del servicio `ml`

- Lee la base directo con un rol `ml_ro`: `SELECT` solo sobre las tablas de cultivo que
  usan las features (lista explícita, no `ALL TABLES`).
- La consulta de trazabilidad (`traced_cherry_select`) hoy la comparten las features, el
  tablero de cultivo y las alertas. Se convierte en una **vista de Postgres**
  (`traced_cherry`) creada por migración: `api` y `ml` la leen y la regla vive en un solo
  lugar.
- `ml` mantiene un espejo de solo lectura de los modelos de cultivo (SQLAlchemy). Una
  prueba compara ese espejo contra el schema real para detectar desvíos cuando `api`
  migre la base.
- El generador sintético y el entrenamiento (`scripts/farm_ml/`) se mudan a `ml/`.
  Escriben en la base, así que solo corren contra bases efímeras o de desarrollo, nunca
  con `ml_ro` ni contra producción.

## 3. Decisión: arquitectura del servicio `api` en Go

### 3.1 Stack

| Necesidad | Elección | Por qué |
|---|---|---|
| HTTP | **Gin** | Pedido explícito; middleware y binding maduros |
| Base de datos | **pgx v5** (pool) + **sqlc** | SQL escrito a mano y verificado en compilación; sin ORM que esconda las consultas. Las búsquedas dinámicas (filtros y orden) se arman con pgx y listas blancas |
| Migraciones | **goose** (SQL) | Archivos SQL versionados; se pueden embeber en el binario |
| Dinero y cantidades | **shopspring/decimal** | ≈ 90 columnas `Numeric`; nunca `float64` para montos |
| Validación | go-playground/validator (el de Gin) + mensajes propios en español | Reproduce los mensajes actuales |
| JWT | golang-jwt v5 | HS256 compatible con el token actual |
| Contraseñas | golang.org/x/crypto/bcrypt | Lee los hashes `$2b$` de passlib |
| Rate limiting | go-redis + redis_rate (GCRA) | Reutiliza el Redis existente; funciona con varias réplicas |
| Configuración | Variables de entorno tipadas (caarlos0/env), validadas al arrancar | Falla rápido si falta un secreto |
| Logs | `log/slog` en JSON | Estándar de Go, estructurado |
| Pruebas | `testing` + testify + Postgres efímero en Docker | Mismo esquema de `docker-compose.test.yml` |
| Calidad | golangci-lint, govulncheck, gosec | En cada cambio |

### 3.2 Estructura

```
api/
├── cmd/api/main.go                 arranque: config, pool, redis, router, apagado ordenado
├── internal/
│   ├── platform/                   transversal, sin lógica de negocio
│   │   ├── config/                 variables de entorno tipadas
│   │   ├── database/               pool pgx, transacciones (WithTx)
│   │   ├── httpx/                  servidor, errores {detail}, binding, paginación
│   │   ├── auth/                   JWT, bcrypt, sesión, roles
│   │   ├── ratelimit/
│   │   ├── idempotency/
│   │   ├── legacyproxy/            reenvío a Python de lo no migrado (§5)
│   │   ├── mlclient/               cliente del servicio ml
│   │   └── observability/          slog, request id, métricas
│   └── modules/
│       ├── users/  customers/  farmers/  products/  inventory/  processes/  sales/ ...
│       └── farm/                   cultivo: access/ farms/ plots/ crop_cycles/ harvests/ ...
│           └── <módulo>/
│               ├── module.go       registra rutas y construye dependencias
│               ├── handler.go      Gin: binding, validación, respuesta
│               ├── service.go      reglas de negocio y transacciones
│               ├── repository.go   acceso a datos (sqlc)
│               └── dto.go          contratos JSON de entrada y salida
├── db/
│   ├── migrations/                 goose
│   └── queries/<módulo>/*.sql      fuente de sqlc
└── sqlc.yaml
```

Reglas del monolito modular:

- Un módulo expone a los demás **solo su `service`** (interfaces), nunca su repositorio
  ni sus consultas. Se verifica con depguard en el linter.
- `platform/` no importa nada de `modules/`.
- Las lecturas cruzadas para tableros se hacen con consultas propias del módulo de
  tablero, de solo lectura, documentadas como tales.
- Las transacciones las abre el `service`; el repositorio recibe la transacción.
- Se mantiene la división actual handler → service → repository de FastAPI
  (router → service → modelos), así cada módulo se traduce uno a uno.

## 4. Contrato de la API

El contrato vigente se congela antes de empezar: se exporta el `openapi.json` de FastAPI
al repositorio y es la referencia de la migración. Puntos de paridad que se verifican
campo a campo, porque Go y Pydantic serializan distinto por defecto:

| Tema | Comportamiento a reproducir |
|---|---|
| Errores | `{"detail": "<mensaje>"}`; los 422 de validación con el mismo formato y los mismos mensajes personalizados (`document`, `phone`, `password`…) |
| Decimales | Pydantic v2 serializa `Decimal` como **string** (`"12500.00"`); verificar por campo y replicar exacto |
| Fechas | `date` → `YYYY-MM-DD`; `datetime` con o sin zona según el campo hoy (Go agrega `Z` por defecto) |
| Nulos | `null` explícito donde hoy aparece, no campos omitidos |
| Enteros y booleanos | Mismos tipos JSON |
| Campos extra en el cuerpo | Se ignoran, como hace Pydantic hoy |
| Orden de listas | El mismo `ORDER BY` |
| Códigos | 401 sin sesión, 403 rol insuficiente, 404 fuera de alcance (no revela existencia), 409 conflicto de negocio, 409 + `Retry-After` solo para idempotencia en curso |
| Cookie | `access_token`, `HttpOnly`, `SameSite=Lax`, `Secure` según configuración, mismo `max_age` |
| Idempotencia | Misma tabla `idempotency_keys`, mismo hash de petición, mismos códigos y encabezado `Idempotent-Replayed` |

## 5. Estrategia de migración: *strangler fig*

`api` (Go) se pone delante desde el primer día y reenvía a Python lo que aún no migró:

```
Caddy (HTTPS) → nginx (web) ── /api/  → api (Go) ──┬─ módulo migrado: lo atiende Go
                            │                       └─ módulo no migrado: proxy → backend (Python)
                            └─ /chat/ → chatbot ─────── (sin cambios)
                                api ── red interna ──→ ml
```

- Cada módulo se activa con una lista en configuración (`NATIVE_MODULES=users,customers`).
  **Revertir un módulo = quitarlo de la lista y reiniciar.** Revertir todo = apuntar
  `/api/` de nginx otra vez a Python.
- El código Python de un módulo migrado no se borra hasta el corte final.
- Las rutas reenviadas a Python no pasan por la idempotencia de Go (la aplica Python),
  pero sí por el rate limiting y los logs de Go.
- Durante la convivencia ambos servicios escriben en la misma base. Un módulo pertenece a
  un solo servicio a la vez, así que no hay escrituras concurrentes de dos
  implementaciones sobre la misma regla.
- El mismo mecanismo funciona en producción, en desarrollo y para la app móvil, sin
  cambiar la configuración de nginx por cada módulo.

## 6. Seguridad

### 6.1 Autenticación

- **Compatibilidad total durante la convivencia:** HS256, mismo `SECRET_KEY`, `sub` con el
  id del usuario, cookie `access_token` (web) o `Authorization: Bearer` (móvil), cookie
  con prioridad. Python, Go y el chatbot validan el mismo token.
- Correcciones que no rompen compatibilidad: `exp` e `iat` en UTC (hoy se calculan con
  hora local sin zona), algoritmo fijado al validar (sin `none` ni confusión de
  algoritmos), tolerancia de reloj de pocos segundos y vigencia web tomada de la
  configuración (hoy está fija en 8 h en el código).
- Contraseñas: bcrypt compatible con passlib, **truncando a 72 bytes igual que hoy** (la
  librería de Go devuelve error con más de 72 bytes en lugar de truncar). Ante un usuario
  inexistente se compara contra un hash ficticio para no revelar por tiempo de respuesta
  qué usuarios existen.

### 6.2 Autorización

- Middlewares `RequireStaff`, `RequireAdmin` y `RequireFarmRole` equivalentes a las
  dependencias actuales.
- Alcance por finca (`FarmAccess`) como servicio del módulo `farm/access`: admin ve todo,
  farmer solo sus fincas; fuera de alcance responde 404.
- Matriz ruta × rol automatizada (equivalente a `test_route_access.py`) que recorre las
  212 rutas: ninguna ruta queda sin control de acceso por omisión.

### 6.3 Rate limiting

En Redis con GCRA, con encabezados `RateLimit-*` y `Retry-After`, respuesta
`429 {"detail": ...}`.

| Política | Clave | Límite inicial (a calibrar con la línea base) |
|---|---|---|
| Login (`/auth/login`, `/auth/token`) | IP + usuario, y solo IP | 5/min por par, 20/min por IP, bloqueo progresivo tras fallos seguidos |
| Anónimo | IP | 60/min |
| Lectura autenticada | usuario | 300/min, ráfaga 100 |
| Escritura autenticada | usuario | 120/min con **ráfaga amplia**: la app móvil vacía su cola sin conexión de golpe al recuperar señal |
| Endpoints pesados (tableros, proyección de calidad, reportes) | usuario | 30/min |

- Si Redis falla: la API general sigue (*fail-open*, con alerta en logs); el login pasa a
  un límite en memoria (*fail-closed* relativo).
- La IP real se toma de `X-Forwarded-For` solo desde los proxies de confianza (nginx de la
  red de Docker); Gin con `SetTrustedProxies`.
- nginx agrega una primera capa gruesa (`limit_req`) contra inundaciones.

### 6.4 Entrada y salida

- Tamaño máximo de cuerpo por ruta (`MaxBytesReader`); consultas siempre parametrizadas
  (sqlc/pgx); orden y filtros dinámicos solo desde listas blancas.
- Origen verificado (`Origin`/`Referer`) en métodos de escritura cuando la sesión llega
  por cookie, como defensa CSRF además de `SameSite=Lax`.
- CORS desde configuración (hoy los orígenes están fijos en el código y `FRONTEND_URL` no
  se usa).
- `Cache-Control: no-store` en respuestas de autenticación y datos de sesión.
- Errores 500 sin trazas ni detalles internos; el detalle va al log con el request id.

### 6.5 Servicio a servicio

- `ml` vive en una red de Docker interna, sin puerto publicado ni ruta en nginx.
- Cada llamador tiene su propio token interno (`api` hoy, `chatbot` mañana), comparado en
  tiempo constante.
- `X-Request-ID` se propaga para seguir una petición entre servicios.

### 6.6 Base de datos: mínimo privilegio

| Rol | Uso | Permisos |
|---|---|---|
| `shaya_migrator` | goose, al desplegar | Dueño del schema (DDL) |
| `shaya_api` | `api` en ejecución | DML sobre `public`; sin DDL |
| `ml_ro` | servicio `ml` | `SELECT` sobre las tablas de cultivo de las features |
| `chatbot_ro` / `chatbot_app` | chatbot | Sin cambios |

`statement_timeout` por rol para que ninguna consulta bloquee la base indefinidamente.

### 6.7 Servidor

- Timeouts de servidor (`ReadHeaderTimeout`, `ReadTimeout`, `WriteTimeout`,
  `IdleTimeout`), contexto con límite en cada consulta y apagado ordenado (termina las
  peticiones en curso al recibir `SIGTERM`).
- Recuperación de *panics* con respuesta 500 `{detail}`.
- Imagen *distroless* sin shell, usuario no root, sistema de archivos de solo lectura.
- Secretos solo por entorno; los logs nunca registran `Authorization`, cookies ni
  contraseñas.

### 6.8 Cadena de suministro

`go.sum` versionado, govulncheck y gosec en cada cambio, dependencias fijadas en las
imágenes de Python (`ml` con numpy y scikit-learn exactos al artefacto).

### 6.9 Huecos actuales que la migración cierra

| Hoy | En `api` |
|---|---|
| Sin límite de intentos en login | Rate limiting por IP y usuario (§6.3) |
| `exp` calculado con hora local sin zona | UTC explícito |
| Vigencia web fija en el código | Desde configuración |
| Cerrar sesión solo borra la cookie; un token móvil de 7 días no se puede revocar | Fase de endurecimiento: `token_version` por usuario (cerrar todas las sesiones, cambio de contraseña) |
| No existe forma de desactivar un usuario sin borrarlo | Fase de endurecimiento: `is_active` verificado en cada petición |
| El chatbot comparte `SECRET_KEY`: puede emitir tokens | Fase de endurecimiento: firma asimétrica (EdDSA), `api` único emisor y los demás verifican con la llave pública |
| CORS fijo en el código | Desde configuración |
| Errores de sesión de base impresos con `print` | Logs estructurados |

Los cambios que tocan el token (revocación, EdDSA) se hacen **después del corte**, porque
Python tendría que implementarlos también mientras conviven.

## 7. Datos y migraciones de schema

- **Schema congelado durante la migración**: no se agregan cambios de modelo salvo
  correcciones necesarias.
- Al iniciar la plataforma Go, la propiedad del schema pasa de Alembic a goose: una
  migración base generada con `pg_dump --schema-only` en el `head` actual de Alembic. Desde
  ese momento Python deja de correr `alembic upgrade head` al arrancar. La tabla
  `alembic_version` se conserva hasta el corte final.
- El chatbot mantiene su propio Alembic sobre el schema `chat` (sin cambios).
- Todo cambio de schema posterior revisa también las consultas del chatbot y el espejo de
  modelos de `ml`.

## 8. Observabilidad

- Log de acceso por petición: método, ruta, estado, duración, usuario, request id, y si
  la atendió Go o Python (útil durante la convivencia).
- `GET /healthz` (vivo) y `GET /readyz` (base y Redis), fuera de `/api/v1`.
- Métricas Prometheus en un puerto interno: latencia por ruta, errores, pool de
  conexiones, rechazos por rate limiting.
- `pprof` solo en la red interna.

## 9. Rendimiento

Antes de migrar se mide la línea base de Python con k6 sobre una copia de la base real:
listados con búsqueda, un tablero de negocio, el tablero de cultivo, creación de un
proceso y una venta. Se registran p50/p95/p99, peticiones por segundo, memoria y CPU.

Cada módulo migrado se mide igual y no puede quedar peor. Expectativa realista: donde
domina la consulta SQL (tableros), la ganancia viene de mejorar consultas, no del
lenguaje; donde domina el framework (CRUD, serialización, concurrencia), Go debería
mejorar latencia de cola, memoria y arranque de forma clara.

## 10. Pruebas

| Nivel | Qué cubre |
|---|---|
| Unitarias (Go) | Reglas de negocio: costos, IVA, rendimiento, inventario, alertas |
| Integración (Go) | Repositorios y servicios contra Postgres efímero (base que termina en `_test`) |
| **Paridad** | El mismo escenario HTTP contra Python y contra Go sobre la misma base; se comparan estado, cuerpo JSON normalizado y efecto en la base. Corre sobre una copia restaurada de la base real, clonando una base plantilla por escenario |
| Acceso | Matriz ruta × rol completa |
| Seguridad | Rate limiting, idempotencia, token vencido o manipulado, CSRF por origen, cuerpo excesivo |
| Carga | k6 contra la línea base |
| `ml` | Unitarias de features y predictor (las actuales), contrato del endpoint interno, espejo de modelos vs schema |

Todas las pruebas corren en Docker y nunca contra la base real.

## 11. Despliegue

- Nuevos servicios en `docker-compose.yml`: `api` (Go) y `ml`; red `internal` para `ml`.
- `api` corre las migraciones goose antes de arrancar (con `shaya_migrator`), como hoy
  hace el backend con Alembic.
- nginx cambia una sola vez: `/api/` apunta a `api` en lugar de `backend`.
- Python (`backend`) sigue desplegado, sin puerto público, hasta el corte final.

## 12. Riesgos

| Riesgo | Mitigación |
|---|---|
| Diferencias sutiles de serialización rompen la web o la app | Pruebas de paridad campo a campo antes de activar cada módulo |
| Redondeo distinto en montos | `decimal` en Go con la misma escala y modo de redondeo que `Numeric`/`Decimal`; pruebas con casos límite |
| Zona horaria de negocio (`America/Bogota`) aplicada distinto | Paquete de fechas único en `platform`, probado contra los casos de Python |
| La cola sin conexión reintenta en pleno cambio de módulo | Misma tabla y mismo hash de idempotencia en ambos servicios |
| Desvío entre el espejo de modelos de `ml` y el schema | Prueba automática de comparación |
| Migración larga con dos backends | Corte por módulos, cada uno reversible; orden de menor a mayor riesgo |
| Curva de aprendizaje de Go | Plataforma y primer módulo construidos con calma y revisados como referencia para el resto |
