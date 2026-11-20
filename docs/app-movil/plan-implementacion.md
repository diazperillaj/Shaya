# App móvil Shaya — arquitectura e implementación

App Android (Kotlin + Jetpack Compose) que replica el frontend web para el personal de
Shaya y además **registra operaciones sin conexión** y las sincroniza sin duplicarlas.
Toda la lógica de negocio vive en el backend; la app es interfaz, caché local y una cola
de envíos.

## 1. Estrategia

El frontend tiene unas 15 000 líneas en 15 módulos, más cultivo (unas 9 000). En lugar de
escribir cada pantalla desde cero, primero se construyen **piezas genéricas** y luego cada
módulo solo las configura:

1. **Un kit de UI que copia los componentes compartidos de la web**: `DataList` (≈
   `DataTable`: búsqueda y tarjetas), `FormSheet` (≈ `Modal` con formulario), `KpiCard` y
   `ChartCard` con gráficas propias en Compose (≈ `components/charts`), diálogo de
   confirmación y chips de estado. Los catálogos usan un CRUD genérico (`core/crud`)
   configurado con la lista de campos.
2. **Una caché genérica en lugar de una tabla por módulo**: Room guarda cada respuesta GET
   como JSON (`cache(key, json, updated_at)`). Cualquier pantalla funciona sin red con la
   última copia, sin entidades ni DAO por módulo.
3. **Una cola genérica de envíos (outbox)**: cualquier POST/PUT se puede encolar con su
   `Idempotency-Key`. Habilitar el modo sin red en un formulario es una llamada al
   repositorio.
4. **Módulos por lotes de forma parecida**: primero los catálogos (el mismo molde
   repetido), luego consultas, luego los transaccionales, y cultivo al final.

## 2. Cambios en el backend

1. **`POST /auth/token`**: devuelve `{access_token, token_type, expires_in, user}` sin
   escribir cookie. Vigencia de 7 días (`MOBILE_ACCESS_TOKEN_EXPIRE_HOURS`), para
   sincronizar después de una feria sin señal.
2. **Bearer en `get_current_user`**: primero la cookie y, si no hay, el encabezado
   `Authorization: Bearer`. Los permisos por rol no cambian. La web sigue igual.
3. **Idempotencia** (`app/core/idempotency/`, tabla `idempotency_keys` + migración):
   - Aplica a `POST`, `PUT`, `PATCH` y `DELETE` que traigan `Idempotency-Key`. Sin el
     encabezado, todo sigue igual.
   - La clave se reserva por usuario en su propia transacción.
   - Respuesta 2xx: se guarda. Un reintento con la misma clave recibe la respuesta guardada
     (`Idempotent-Replayed: true`) sin volver a ejecutar el endpoint.
   - Respuesta 4xx o 5xx: se libera la clave.
   - Misma clave con otro cuerpo: 422.
   - Clave todavía en curso: 409 con `Retry-After`. Es el único 409 que el cliente
     reintenta; un 409 sin ese encabezado es un conflicto de negocio (cosecha cerrada,
     nombre repetido…).
   - `scripts/purge_idempotency_keys.py` borra las claves viejas.
4. **Asistente**: el mismo Bearer en su `security.py`.
5. Pruebas en `docker-compose.test.yml`. La migración corre sola al arrancar el backend.

## 3. Arquitectura de la app

Por funcionalidad, como el backend y el frontend. Cada módulo usa los mismos nombres de la
web y las mismas tres capas.

```
mobile/app/src/main/java/com/mobile/shaya/
├── ShayaApp.kt / MainActivity.kt
├── core/
│   ├── network/        Retrofit + OkHttp, AuthInterceptor, ApiResult, errores {detail}
│   ├── database/       Room: cache + outbox
│   ├── cache/          Consultas cacheadas (copia local primero, luego el servidor)
│   ├── sync/           Cola, SyncEngine, SyncWorker (WorkManager), conectividad, Pendientes
│   ├── session/        Token y usuario (DataStore), cierre de sesión por 401
│   ├── crud/           Formulario y lista genéricos de los catálogos
│   ├── catalog/        Catálogos compartidos de los selectores
│   ├── model/          Modelos compartidos (personas, gráficas)
│   ├── designsystem/   Tema con la paleta web + kit de UI (sección 1)
│   ├── navigation/     Menú lateral por rol (≈ config/menuConfig.tsx), rutas
│   ├── util/           Formato COP, fechas Bogotá
│   └── di/             AppContainer (inyección manual)
└── features/<módulo>/
    ├── data/           <Módulo>Api.kt, dto/ (= schema.py), <Módulo>Repository.kt
    ├── domain/         Cálculos y validaciones de pantalla, solo si hay lógica
    └── ui/             <Pantalla>Screen.kt + <Pantalla>ViewModel.kt (≈ *Page.tsx)
```

| Backend | Frontend | Android |
|---|---|---|
| `router.py` | `services/*.api.ts` | `data/<Módulo>Api.kt` |
| `schema.py` | `models/types.ts` | `data/dto/` |
| `service.py` | — | Se queda en el backend; `domain/` solo para lógica de pantalla |
| — | `*Page.tsx`, `components/` | `ui/` |
| `core/` | `components/ui`, `utils/` | `core/` |

Reglas:
- La UI lee del repositorio y el repositorio decide entre la caché y la red.
- Cada ViewModel expone su estado como `StateFlow`.
- Un módulo no importa a otro: lo compartido va en `core/`.
- El backend decide las reglas de negocio.

Librerías: Compose Material 3, Navigation Compose, Retrofit + kotlinx.serialization, Room
(KSP), WorkManager y DataStore. La inyección es manual con un `AppContainer` en lugar de
Hilt: un plugin de compilación menos sobre AGP 9. Paquete `com.mobile.shaya`, `minSdk 32`.

URL base por variante:
- `debug` → `http://127.0.0.1:8096/api/v1/`, la API de desarrollo de
  `docker-compose.mobile.yml`. El emulador llega con `adb reverse tcp:8096 tcp:8096`.
- `release` → `https://demoshaya.duckdns.org/api/v1/`, el entorno de demostración.
  Otra URL va en `local.properties` (`shaya.apiUrl`).

El asistente se toma del mismo dominio: `…/api/v1/` → `…/chat/api/v1/`, como en la web.

## 4. Sin conexión

- **Lectura**: todas las pantallas. Se muestra la caché al instante y se refresca si hay
  red. Sin red se ve la hora de la última copia.
- **Escritura en cola**: solo lo que apunta a datos que ya existen en el servidor:
  - ventas rápidas y gastos de feria;
  - gastos generales;
  - movimientos de café tostado;
  - compra de pergamino;
  - en cultivo: recolección diaria de una cosecha abierta, jornales y clima.

  Cada registro envía su fecha y hora reales, no las del envío.
- **Solo en línea**: lo que crea registros de los que dependen otros o elige lotes con
  existencias. Es decir: ventas directas, procesos, cierre de feria, catálogos, usuarios,
  y en cultivo fincas, lotes, ciclos, cosechas y pagos. Sin red, el formulario lo indica.
- **Cultivo en el campo**: al abrir una finca con señal se guardan también sus cosechas
  abiertas con la recolección y sus empleados, para registrar en el lote sin señal.
- **Cola**:
  - Se envía en orden.
  - 2xx: listo, y se refresca la caché del módulo.
  - 4xx (incluido el 409 de negocio): queda en error con el mensaje del backend, sin
    frenar a los demás. Desde Pendientes se reintenta o se descarta.
  - Red, 5xx o 409 con `Retry-After`: se reintenta con espera creciente.
  - 401: se pide iniciar sesión y no se pierde nada.
  - Un registro nuevo o «Sincronizar ahora» reintenta de inmediato.
  - Cada lista muestra arriba sus envíos pendientes.

## 5. Módulos

| # | Lote | Contenido |
|---|---|---|
| 0 | Backend | Sección 2 + pruebas |
| 1 | Núcleo | Dependencias, `core/` completo, kit de UI, tema, menú por rol |
| 2 | Auth | Login, sesión, `/auth/me`, cierre de sesión |
| 3 | Catálogos | Clientes, caficultores, productos (con costos fijos), usuarios |
| 4 | Inventarios | Pergamino, maquilado (café tostado), movimientos, procesos |
| 5 | Ventas | Ventas, gastos (con categorías y métodos de pago) |
| 6 | Ferias | Lista, detalle, inventario asignado, venta rápida y gasto sin red, informe |
| 7 | Inicio | Tablero con indicadores y gráficas |
| 8 | Cultivo | Fincas, lotes, cosechas y recolección, jornales, clima, empleados |
| 9 | Asistente | Chat con respuesta en streaming e historial |

Cultivo en el celular cubre el trabajo de campo; la planeación (lotes, ciclos, labores,
beneficio, secado, calidad, pagos y su tablero) sigue en la web.

## 6. Pruebas

- **Backend**: `docker compose -f docker-compose.test.yml run --rm tests` (incluye
  `test_mobile_auth.py` y `test_idempotency.py`) y `chatbot-tests`.
- **App**: `./gradlew :app:testDebugUnitTest` desde `mobile/`. Cubren los cálculos y
  validaciones de cada módulo (ventas, procesos, ferias, movimientos, cultivo, tablero),
  la reconstrucción del historial del asistente, el SSE y la cola de envíos frente a cada
  respuesta del servidor (con `MockWebServer`).
- **De punta a punta**: en el emulador contra `docker-compose.mobile.yml`, que levanta una
  copia de la base, el backend y el asistente detrás de un nginx.
