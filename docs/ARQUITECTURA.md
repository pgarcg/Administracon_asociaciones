# Documentación técnica y esquema de la aplicación

Java 21 · JavaFX 21 · SQLite (`sqlite-jdbc`) · Maven. ~4.000 líneas en `src/main`.
Paquete raíz: `com.asociaciones`. Arranque: `com.asociaciones.ui.MainApp`.

## 1. Capas

```mermaid
flowchart TD
    subgraph UI["ui  (JavaFX)"]
        MainApp --> MainWindowController
        MainWindowController --> Vistas["HomeView · SociosView · CapitalView · FacturasView · LoteriasView · UsuariosView"]
        Vistas --> Helpers["Ui · Sesion · FacturaEditor · FacturaAcciones · Iconos"]
    end
    subgraph DAO["dao  (acceso a datos)"]
        EntidadDao; SocioDao; CuotaDao; MovimientoDao; FacturaDao; LoteriaDao; UsuarioDao
    end
    subgraph DB["db"]
        DatabaseManager --> Jdbc
    end
    Vistas --> DAO
    DAO --> Jdbc
    DatabaseManager --> SQLite[(data/asociaciones.db)]
    UI -.usa.-> Model["model (records)"]
    DAO -.usa.-> Model
    FacturaAcciones --> FacturaHtml["util/FacturaHtml"]
```

| Paquete | Responsabilidad |
|---|---|
| `ui` | Pantallas. Cada pestaña implementa `Vista` (`nodo()` + `recargar()`). `Sesion` guarda usuario, entidad activa y rol. `Ui` ofrece formularios, diálogos, tema CSS. |
| `dao` | Un DAO por tabla. SQL con `PreparedStatement` vía `Jdbc.consultar/actualizar/escalar`. Las operaciones que tocan varias tablas (cobrar cuota, crear factura) usan **transacción**. |
| `db` | `DatabaseManager`: abre la conexión única, aplica `schema.sql`, **migraciones**, copia/restauración. |
| `model` | `record`s inmutables (`Socio`, `Cuota`, `Movimiento`, `Factura`, `Loteria`…) y enums (`Rol`, `Factura.Tipo/Estado/Documento`, `Movimiento.Tipo`). |
| `util` | `PasswordUtil` (PBKDF2), `FacturaHtml` (documento imprimible). |
| `resources` | `fxml/` (ventana principal y alta de entidad), `css/app.css` (tema), `db/schema.sql`. |

## 2. Modelo de datos

```mermaid
erDiagram
    TIPO_ENTIDAD ||--o{ SUBTIPO_ENTIDAD : tiene
    TIPO_ENTIDAD ||--o{ ENTIDAD : clasifica
    SUBTIPO_ENTIDAD ||--o{ ENTIDAD : concreta
    ENTIDAD ||--o{ SOCIO : tiene
    ENTIDAD ||--o{ MOVIMIENTO : registra
    ENTIDAD ||--o{ LOTERIA : juega
    ENTIDAD ||--o{ FACTURA : emite_recibe
    SOCIO ||--o{ CUOTA : debe
    SOCIO |o--o{ PARTICIPACION : compra
    SOCIO |o--o{ FACTURA : destinatario
    LOTERIA ||--o{ PARTICIPACION : reparte
    FACTURA ||--|{ FACTURA_LINEA : contiene
    CUOTA |o--o{ FACTURA : documenta
    PARTICIPACION |o--o{ FACTURA : documenta
    USUARIO }o--o{ ENTIDAD : "usuario_entidad (rol)"
    ENTIDAD { int id PK  string nombre  string cif  int activa }
    SOCIO { int id PK  int entidad_id FK  string nombre  string categoria  string fecha_baja }
    CUOTA { int id PK  int socio_id FK  real importe  int pagada }
    MOVIMIENTO { int id PK  string tipo  real importe  string origen }
    FACTURA { int id PK  string tipo  string documento  string numero  string estado  int cuota_id FK  int participacion_id FK }
    FACTURA_LINEA { int id PK  int factura_id FK  real cantidad  real precio_unitario  real iva_pct }
    LOTERIA { int id PK  string numero  real precio_particip  int total_particip  real premio }
    PARTICIPACION { int id PK  int loteria_id FK  int socio_id FK  int cantidad  int pagada }
    USUARIO { int id PK  string nombre_usuario  string password_hash }
```

Notas:

- **Multi-entidad:** casi todo cuelga de `entidad_id`; la entidad activa filtra cada consulta.
- **Borrado lógico:** `entidad.activa`, `socio.fecha_baja`. Las facturas se **anulan**, no se borran.
- **Importes:** `REAL` (suficiente por ahora; migrar a céntimos si se necesita rigor contable).
- `usuario_entidad(usuario_id, entidad_id, rol)` es la relación N:M con el rol (`ADMIN`/`GESTOR`/`CONSULTA`).

## 3. Reglas de negocio clave

### Capital y origen de los apuntes
`movimiento.origen` enlaza el apunte automático con quien lo generó, para poder deshacerlo:

| Origen | Lo crea | Se elimina al… |
|---|---|---|
| `CUOTA:<id>` | `CuotaDao.cobrar` | anular el cobro |
| `PART:<id>` | cobro de una participación | eliminar la venta / la lotería |
| `LOTERIA:<id>` | "registrar parte de la entidad" del reparto | eliminar la lotería (se reemplaza si se repite) |
| `FACTURA:<id>` | `FacturaDao.marcarPagada` (solo facturas **no vinculadas**) | deshacer pago o anular |

### Facturas
- Numeración emitidas: `F-AAAA/NNNN` (factura) y `R-AAAA/NNNN` (recibo), correlativa por entidad y año, con índice único parcial.
- Una factura con `cuota_id` o `participacion_id` es **vinculada**: no crea movimiento propio; su estado se **sincroniza** con el cobro de su origen (`FacturaDao.sincronizarEstados`).
- No se puede eliminar una cuota/venta/lotería con facturas vigentes: primero se anulan.

### Seguridad y permisos
- Contraseñas: PBKDF2-HMAC-SHA256, 120 000 iteraciones, sal aleatoria (`iter:sal:hash`).
- `Sesion.rolActivo()` se calcula por entidad. Las vistas desactivan botones si el rol es `CONSULTA`; solo `ADMIN` ve *Usuarios* y restaura copias.
- Las comprobaciones de rol están en la **interfaz**, no en los DAO.

## 4. Flujos principales

```mermaid
sequenceDiagram
    participant U as Usuario
    participant V as SociosView
    participant C as CuotaDao
    participant M as MovimientoDao
    participant F as FacturaDao
    U->>V: Marcar como cobrada
    V->>C: cobrar(cuota)
    C->>C: BEGIN · cuota.pagada=1
    C->>M: crearConOrigen(INGRESO, "CUOTA:id")
    C->>C: COMMIT
    U->>V: Factura de la cuota
    V->>F: crear(factura vinculada)
    F-->>V: estado sincronizado = PAGADA
```

**Arranque (`MainApp.start`)**: abre BD (esquema + migraciones) → si no hay entidades, *Configuración inicial* → si no hay usuarios, *Crear administrador*; si hay, *Login* → `Sesion.iniciar` → ventana principal.

**Navegación:** la barra lateral selecciona una pestaña del `TabPane` (cabeceras ocultas por CSS). La pestaña mostrada se recarga al seleccionarla (se escucha `selectedItemProperty`, no el índice: al cambiar el índice, `getSelectedItem()` aún devuelve la pestaña anterior).

## 5. Base de datos y migraciones

- Fichero: `%LOCALAPPDATA%ControlAsociacionesdatasociaciones.db`. Orden de búsqueda (`DatabaseManager.carpetaDatos`): propiedad `-Dasociaciones.datos`, luego `./data` si ya contiene la base (desarrollo), y por último la carpeta del usuario. `data/` está ignorado por git.
- `schema.sql` crea las tablas con `CREATE … IF NOT EXISTS` (se divide por `;`: **no pongas `;` dentro de comentarios**).
- Cambios sobre tablas ya existentes: añadir una entrada **al final** de `MIGRACIONES` en `DatabaseManager` (nunca editar ni reordenar). La versión se guarda en `PRAGMA user_version`. Actuales: `1` = `movimiento.origen`, `2` = `socio.categoria`.

## 6. Cómo ampliar

| Quiero… | Hacer |
|---|---|
| Añadir un campo a una tabla | Migración nueva + `record` + DAO (SQL y `mapear`) + formulario en la vista. |
| Añadir una pantalla | Clase `XView implements Vista`; registrarla en `MainWindowController.initialize` (`anadirPestana`), valor en `Seccion` y botón en `construirBarraLateral`. |
| Nueva categoría de factura | `FacturaEditor.categorias`. |
| Nueva categoría de socio | `SociosView.categorias`. |
| Cambiar el aspecto | `resources/css/app.css` (colores de marca arriba del todo). |

## 7. Compilar, ejecutar y probar

```bash
mvn javafx:run      # ejecutar
mvn test            # tests (JUnit 5)
```

`RepositorioTest` cubre la capa de datos con SQLite en memoria (cobros, facturas, roles, migraciones, copia…). No hay tests de interfaz en el repositorio.

## 8. Límites conocidos

- Sin empaquetado/instalador; hace falta JDK 21 y Maven.
- Roles comprobados solo en UI; sin registro de auditoría.
- Sin bloqueo por intentos de login fallidos ni recuperación de contraseña del único ADMIN.
- Facturación interna: sin Verifactu/SII ni informes PDF nativos (se imprime desde el navegador).
- Sin importación de documentos (PDF/foto de sorteos), ni exportación a Excel/PDF.

## 9. Empaquetado

`installer/crear-instalador.ps1` ejecuta `mvn package` (el plugin `maven-dependency-plugin` copia las librerías a `target/lib`) y luego `jpackage`:

- Clase de entrada `com.asociaciones.Launcher`: JavaFX no arranca por classpath si la clase principal hereda de `Application`.
- Runtime reducido con `--add-modules` (incluye `java.scripting`, necesario para FXML).
- Salida: `dist/ControlAsociaciones/` (portable), `.zip` y, con WiX instalado, `.exe`.
