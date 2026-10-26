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

## Estado
Hecho: multi-entidad, login y roles, socios con categorías, cuotas, capital con facturas adjuntas,
gráficos, informe de gastos (PDF/HTML), facturas y recibos, loterías, reuniones con acta en PDF,
logo de entidad, copias de seguridad, migraciones, tipos de entidad festera / deportiva / religiosa /
musical / otra con icono por clase, y paquete portable con Maven wrapper.

Pendiente: importar sorteos desde PDF/foto, informes Excel, auditoría de cambios, recuperación de
acceso, pruebas automáticas de interfaz.
