# Mapa del proyecto

Resumen rápido para orientarse.

| Quiero… | Leer |
|---|---|
| Arrancar, compilar o crear el paquete | [`../README.md`](../README.md) |
| Usar la aplicación | [`GUIA_USUARIO.md`](GUIA_USUARIO.md) (también `.docx` y `.pdf`) |
| Entender el código, la base de datos y los flujos | [`ARQUITECTURA.md`](ARQUITECTURA.md) |
| Ver cómo se ve | [`capturas/`](capturas/) |

## Flujo de trabajo
Se trabaja en local y se sube a GitHub (rama `main`, remoto `https://github.com/pgarcg/Administracon_asociaciones.git`).
Todo el proyecto vive en este repositorio.

## Estructura
```
control-asociaciones-clubs/      repo git · Maven · Java 21 + JavaFX 21 + SQLite
├── docs/                        guía de usuario, arquitectura, capturas, este mapa
├── installer/                   crear-instalador.ps1 (paquete portable / instalador)
├── graphify-out/                grafo de código (regenerar con /graphify; no se versiona)
└── src/
    ├── main/java/com/asociaciones/{ui,dao,db,model,util}
    ├── main/resources/{css,fxml,db}
    └── test/java/…              pruebas de DAOs, base de datos, modelos y utilidades
```

## Mapa de revisión

Rutas relativas a `src/main/java/com/asociaciones/`; las pruebas están en `src/test/java/com/asociaciones/`.
«Revisado» significa lectura del código (diciembre de 2026), no prueba manual de la interfaz.

| Área | Código | Pruebas | Estado |
|---|---|---|---|
| Base de datos, migraciones y copias | `db/`, `../../../resources/db/schema.sql` | `db/DatabaseManagerTest`, `dao/JdbcTest` | Revisado; copia en zip corregida |
| Usuarios y roles | `dao/UsuarioDao`, `ui/UsuariosView`, `util/PasswordUtil` | `dao/UsuarioDaoTest`, `util/PasswordUtilTest` | Revisado; permisos corregidos |
| Socios y cuotas | `dao/SocioDao`, `dao/CuotaDao`, `ui/SociosView` | `dao/SocioDaoTest`, `dao/CuotaDaoTest` | Revisado |
| Capital | `dao/MovimientoDao`, `ui/CapitalView` | `dao/MovimientoDaoTest` | Revisado |
| Facturas y recibos | `dao/FacturaDao`, `ui/Factura{Editor,Acciones}`, `util/FacturaHtml` | `dao/FacturaDaoTest`, `util/FacturaHtmlTest` | Revisado; fechas y adjuntos corregidos |
| Loterías | `dao/LoteriaDao`, `ui/LoteriasView` | `dao/LoteriaDaoTest` | Revisado |
| Entidades y ventana principal | `dao/*EntidadDao`, `ui/MainWindowController` | `dao/EntidadDaoTest`, `dao/CatalogosDaoTest` | Revisado; permisos corregidos |
| Reuniones | `dao/ReunionDao`, `ui/ReunionesView` | `dao/ReunionDaoTest` | Revisado; sin fallos relevantes |
| Informes, gráficos e inicio | `ui/{InformeGastosView,PdfSimple,GraficosView,HomeView}` | `ui/PdfSimpleTest` | Revisado; fallos menores abajo |

### Fallos conocidos sin corregir

| Prioridad | Fallo | Dónde |
|---|---|---|
| Media | Con socios del mismo nombre se puede elegir a la persona equivocada | `ui/FacturaEditor`, `ui/LoteriasView` |
| Media | Pagar o anular facturas, vender participaciones y la cuota masiva no usan transacción | `dao/FacturaDao`, `ui/LoteriasView`, `ui/SociosView` |
| Baja | Facturas recibidas solo admite adjuntar imágenes; Capital también admite PDF | `ui/FacturasView` |
| Baja | Un adjunto dañado o protegido impide generar todo el informe PDF | `ui/InformeGastosView`, `ui/PdfSimple` |
| Baja | Dos entidades sobrescriben el mismo fichero de informe de gastos | `ui/InformeGastosView` |
| Baja | Las migraciones no usan transacción | `db/DatabaseManager` |
| Baja | El rol CONSULTA puede exportar la base de datos completa | `ui/MainWindowController` |

### Por probar a mano

- [ ] Escribir `1.000` y `1.234,56` en una cuota y en una línea de factura.
- [ ] Hacer una copia `.zip` y restaurarla (con `-Dasociaciones.datos=<carpeta de prueba>`).
- [ ] Intentar dejar una entidad sin ADMIN.
- [ ] Entrar como CONSULTA y abrir *Entidades → Añadir*.
- [ ] Registrar una factura recibida del año pasado como pagada y mirar Capital.

## Estado
Hecho: multi-entidad, login y roles, socios con categorías, cuotas, capital con facturas adjuntas,
gráficos, informe de gastos (PDF/HTML), facturas y recibos, loterías, reuniones con acta en PDF,
logo de entidad, copias de seguridad, migraciones, tipos de entidad festera / deportiva / religiosa /
musical / otra con icono por clase, y paquete portable con Maven wrapper.

Pendiente: importar sorteos desde PDF/foto, informes Excel, auditoría de cambios, recuperación de
acceso, pruebas automáticas de interfaz.
