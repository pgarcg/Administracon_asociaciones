# Guía de usuario

Aplicación de escritorio para gestionar **asociaciones festeras** (fallas, peñas, clavarías, comisiones…) y **clubs deportivos**: socios, cuotas, capital, facturas y loterías.

> Capturas de la interfaz en [`capturas/`](capturas/).

## 1. Primer arranque

1. **Configuración inicial:** indica nombre, tipo de entidad (festera / deportiva / otra), subtipo o disciplina (puedes añadir uno nuevo con *Añadir nuevo…*), y opcionalmente CIF y dirección. Si cierras esta ventana sin guardar, la aplicación se cierra.
2. **Crear administrador:** elige usuario y contraseña (mínimo 6 caracteres). Este usuario será **ADMIN** de la entidad.
3. Se abre la ventana principal.

En los siguientes arranques te pedirá **usuario y contraseña** (el usuario no distingue mayúsculas).

## 2. La ventana principal

- **Barra lateral** (izquierda): Inicio · Socios / Festeros · Abonados · Capital · Facturas y recibos · Loterías · Usuarios y roles (solo ADMIN).
- **Cabecera:** apartado actual, **entidad activa** (desplegable) y tu usuario y rol.
- **Menú superior:** *Archivo* (copias de seguridad), *Entidades* (añadir, editar, desactivar), *Usuario* (cambiar contraseña).

Todo lo que ves pertenece a la **entidad activa**. Si gestionas varias, cámbiala en el desplegable.

### Inicio
Resumen (socios activos, abonados, saldo, cuotas por cobrar, facturas pendientes) y **accesos directos** a cada apartado. Pulsa una tarjeta para entrar.

## 3. Socios y abonados

*Socios / Festeros* lista a los socios activos. Cada socio tiene **categoría**:

| Tipo de entidad | Categorías |
|---|---|
| Festera | Festero, Abonado, Colaborador, Infantil, Directivo |
| Deportiva | Socio, Abonado, Jugador, Directivo, Colaborador |

- **Nuevo socio… / Editar…:** nombre (obligatorio), DNI, teléfono, email y categoría.
- **Dar de baja / reactivar:** la baja es lógica, los datos se conservan. *Ver también las bajas* las muestra.
- **Filtro de categoría:** el desplegable de la barra de botones. *Abonados* en la barra lateral abre la lista ya filtrada.

### Cuotas
- **Cuotas del socio…** abre su historial: *Añadir cuota*, *Editar*, *Eliminar* (solo pendientes), *Marcar como cobrada*, *Anular cobro*, *Factura de la cuota…*
- **Cuota a todos los socios…** carga el mismo importe a todos los activos.
- Al **cobrar** una cuota se crea automáticamente un **ingreso en Capital**. Si anulas el cobro, el ingreso desaparece.

## 4. Capital

Ingresos y gastos de la entidad, con el **saldo** al pie.

- **Nuevo ingreso / Nuevo gasto:** fecha (aaaa-mm-dd), categoría, concepto, importe (admite coma decimal).
- **Eliminar apunte:** solo los manuales. Los generados por un cobro (cuota, lotería, factura) se deshacen **desde su origen**.

## 5. Facturas y recibos

Tipos:

| Documento | Para qué |
|---|---|
| **Factura emitida** | Cobrar a un tercero: cuotas, loterías, alquiler de material, patrocinios… |
| **Recibo** | Justificante, p. ej. *recibo de entrega* de participaciones sin pagar. |
| **Factura recibida** | Un proveedor te factura: alquiler de material, DJ/orquesta, suministros y, en clubs, **material deportivo** e instalaciones/arbitrajes. Es un **gasto**. |

Cómo se usan:

1. **Nueva factura… / Nuevo recibo… / Registrar factura recibida…**: datos del cliente o proveedor, categoría y **líneas** (descripción, cantidad, precio sin IVA, IVA 0/4/10/21 %). Puedes marcarla ya pagada.
2. Las emitidas reciben **número automático** (`F-2026/0001`; recibos `R-2026/0001`). En las recibidas escribes el número del proveedor.
3. **Ver / imprimir** abre el documento en el navegador: imprime o *Guardar como PDF*.
4. **Marcar pagada** crea el ingreso (emitida) o el gasto (recibida) en Capital; **Deshacer pago** lo revierte.
5. **Anular:** las facturas no se borran (para conservar la numeración). Una anulada no cuenta en los totales.

Facturas ligadas a cuotas o loterías: se crean desde sus pantallas y **siguen el cobro de su origen** (no duplican el ingreso).

> Esto es facturación interna. No sustituye a un programa homologado ni incluye envío a Hacienda; consulta a tu gestor si tienes esa obligación.

## 6. Loterías

1. **Nuevo número…:** sorteo, número, fecha, precio por participación y participaciones totales.
2. **Participaciones…:** *Añadir venta* (a un socio o a un comprador externo; no deja vender más de las disponibles), *Marcar como pagada*, *Eliminar venta*, y **Factura / recibo de entrega…**:
   - venta **pagada** → *factura*;
   - venta **entregada sin pagar** → *recibo de entrega* (se marca pagado cuando cobras la venta).
3. Cobrar una venta genera un **ingreso en Capital**.
4. **Registrar premio…** y **Ver reparto…:** premio por participación y reparto por comprador. Puedes registrar como ingreso la parte de las participaciones sin vender.

## 7. Usuarios y roles (solo ADMIN)

| Rol | Puede |
|---|---|
| **ADMIN** | Todo, incluida la gestión de usuarios y restaurar copias. |
| **GESTOR** | Altas, bajas y modificaciones de datos. |
| **CONSULTA** | Solo ver (los botones de modificar se desactivan). |

*Dar acceso a usuario…* crea un usuario nuevo (con contraseña) o da acceso a uno existente. Siempre debe quedar **al menos un ADMIN** por entidad.

## 8. Entidades

- **Añadir otra entidad…:** quien la crea queda como ADMIN.
- **Editar entidad activa…:** nombre, CIF, dirección (ADMIN).
- **Desactivar entidad activa…:** deja de aparecer, pero los datos se conservan.

## 9. Copias de seguridad

*Archivo → Hacer copia de seguridad…* guarda un `.db` completo. *Restaurar…* (solo ADMIN) sustituye los datos por los de la copia, guarda antes los actuales como `asociaciones.db.antes-de-restaurar` y cierra la aplicación; vuelve a abrirla.

La base de datos vive en `%LOCALAPPDATA%ControlAsociacionesdatasociaciones.db` (o en `./data` si ya existía esa carpeta junto al programa): **haz copias con regularidad**.

## 10. Preguntas frecuentes

- **¿Por qué no puedo borrar un apunte de Capital?** Lo generó un cobro; anula el cobro desde la cuota, la venta o la factura.
- **¿Por qué no puedo eliminar una cuota?** Está cobrada (anula el cobro) o tiene una factura (anúlala antes).
- **Olvidé la contraseña.** Otro ADMIN puede restablecerla en *Usuarios y roles*. Si eras el único, hay que restaurar una copia o intervenir la base de datos.
