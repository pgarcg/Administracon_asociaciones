# Control de Asociaciones y Clubs

Aplicación de escritorio en Java (JavaFX + SQLite) para la gestión de asociaciones festeras (fallas, peñas taurinas, clavarías, comisiones de fiestas…), asociaciones religiosas y musicales, y clubs deportivos (por disciplina).

## Qué incluye

- **Multi-entidad:** una instalación puede gestionar varias entidades; cada una con su tipo, subtipo o disciplina, logo propio y datos aislados.
- **Usuarios y roles** por entidad (ADMIN, GESTOR, CONSULTA) con contraseñas protegidas (PBKDF2).
- **Socios y abonados** con categorías, altas y bajas lógicas.
- **Cuotas** individuales y masivas; al cobrarlas se genera el ingreso en Capital.
- **Capital:** ingresos y gastos, saldo, factura adjunta a cada gasto, gráficos por periodo.
- **Facturas y recibos** emitidos (numeración correlativa) y recibidos, con impresión y adjuntos.
- **Informe de gastos** en PDF o HTML con las facturas adjuntas como anexos.
- **Loterías:** números, participaciones, premios y reparto.
- **Reuniones:** convocatoria, orden del día, acta e impresión en PDF.
- **Copias de seguridad** y restauración desde la propia aplicación.

Documentación: [guía de usuario](docs/GUIA_USUARIO.md) (también en [Word](docs/GUIA_USUARIO.docx) y [PDF](docs/GUIA_USUARIO.pdf)) y [arquitectura](docs/ARQUITECTURA.md).

## Estructura

```
src/main/java/com/asociaciones/
  model/   Registros y entidades del dominio
  db/      DatabaseManager (SQLite, esquema y migraciones), Jdbc
  dao/     Acceso a datos, un DAO por tabla
  ui/      Ventana principal, vistas y diálogos JavaFX
  util/    PasswordUtil, FacturaHtml
src/main/resources/
  db/schema.sql        Esquema base y catálogos iniciales
  fxml/                Pantallas FXML
src/test/java/         Pruebas unitarias (JUnit 5)
```

## Datos

La base de datos se guarda en `%LOCALAPPDATA%\ControlAsociaciones\data\asociaciones.db`, o en `./data` si esa carpeta ya existía junto al programa. Se puede cambiar con `-Dasociaciones.datos=<carpeta>`. Junto a ella se guardan los adjuntos (`facturas`), logos (`logos`), informes (`informes`) y actas (`reuniones`).

Los cambios de esquema se aplican solos al arrancar mediante migraciones numeradas (`PRAGMA user_version`); nunca se reordenan, solo se añaden al final.

## Cómo arrancar (desarrollo)

Requisitos: JDK 21 o superior. Maven viene incluido (`mvnw`).

```bash
./mvnw javafx:run
```

La primera vez Maven descarga JavaFX, SQLite y PDFBox (hace falta conexión).

## Pruebas

```bash
./mvnw test
```

Cubren contraseñas, base de datos (migraciones, copia y restauración), DAOs, facturas, modelos y generación de HTML. La interfaz JavaFX se prueba a mano.

## Instalación (usuarios finales)

No hace falta instalar Java ni Maven: el paquete lleva su propio Java.

1. Descomprime `ControlAsociaciones-portable.zip` donde quieras (por ejemplo `C:\Programas\ControlAsociaciones`).
2. Ejecuta `ControlAsociaciones.exe`. En el primer arranque configura la entidad y crea el administrador.

Los datos se guardan en `%LOCALAPPDATA%\ControlAsociaciones\data\asociaciones.db`, fuera de la carpeta del programa, así que **actualizar o borrar el programa no borra los datos**. Haz copias desde *Archivo → Hacer copia de seguridad*. Para actualizar, sustituye la carpeta del programa por la nueva versión; la base de datos se actualiza sola.

### Crear el paquete (desarrolladores)

```powershell
powershell -ExecutionPolicy Bypass -File installer\crear-instalador.ps1
```

Genera en `dist\` la carpeta portable y el `.zip`. Si tienes [WiX Toolset](https://wixtoolset.org) instalado, también genera un instalador `.exe` con acceso directo en el menú Inicio. Requiere JDK 21+. Si existe `installer\icono.ico`, se usa como icono de la aplicación.

## Repositorio

Código en GitHub: <https://github.com/pgarcg/Administracon_asociaciones> (rama `main`). `target/`, `dist/`, `data/` y `*.db` no se versionan.

## Próximos pasos

- Informes y exportación a Excel de socios y capital.
- Recibos periódicos automáticos y control de morosos.
- Importar sorteos de lotería desde PDF o foto.
- Auditoría de cambios y recuperación de acceso.
- Pruebas automáticas de la interfaz.
