# Guía de usuario

Aplicación de escritorio para gestionar **asociaciones festeras** (fallas, peñas, clavarías, comisiones…), **clubs deportivos**, asociaciones religiosas y musicales: socios, cuotas, capital, facturas, loterías y reuniones.

> Capturas de la interfaz en [`capturas/`](capturas/).

## 1. Primer arranque

1. **Configuración inicial:** indica nombre, tipo de entidad (festera / deportiva / religiosa / musical / otra), subtipo o disciplina (puedes añadir uno nuevo con *Añadir nuevo…*), y opcionalmente CIF y dirección. Si cierras esta ventana sin guardar, la aplicación se cierra.
2. **Crear administrador:** elige usuario y contraseña (mínimo 6 caracteres). Este usuario será **ADMIN** de la entidad.
3. Se abre la ventana principal.

En los siguientes arranques te pedirá **usuario y contraseña** (el usuario no distingue mayúsculas).

## 2. La ventana principal

- **Barra lateral** (izquierda), por grupos:
  - *General:* Inicio.
  - *Personas:* Socios / Festeros · Abonados.
  - *Economía:* Capital · Gráficos · Facturas y recibos · Informe de gastos · Loterías.
  - *Organización:* Reuniones.
  - *Administración:* Usuarios y roles (solo ADMIN).
- **Cabecera:** apartado actual, **entidad activa** (desplegable) y tu usuario y rol.
- **Menú superior:**
  - *Archivo:* hacer y restaurar copias de seguridad.
  - *Entidades:* añadir otra entidad, editar la activa, cambiar o quitar el logo, desactivar.
  - *Usuario:* cambiar mi contraseña.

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
- **Cuota a todos los socios…** carga el mismo importe a todos los activos (pide confirmación).
- Al **cobrar** una cuota se crea automáticamente un **ingreso en Capital**. Si anulas el cobro, el ingreso desaparece.

## 4. Capital

Ingresos y gastos de la entidad, con el **saldo** al pie.

- **Nuevo ingreso / Nuevo gasto:** fecha (aaaa-mm-dd), categoría, concepto, importe (admite coma decimal). Al registrar un gasto la aplicación ofrece **adjuntar la factura** (foto o escaneo: JPG, PNG, BMP, GIF o PDF).
- **Ver adjunto:** abre la factura adjunta del apunte seleccionado; si no tiene, ofrece adjuntarla.
- **Eliminar apunte:** solo los manuales. Los generados por un cobro (cuota, lotería, factura) se deshacen **desde su origen**.

### Gráficos
Ingresos y gastos por mes (o por año si eliges *Todos los años*), y reparto por categoría en gráficos de tarta. Elige el **periodo** arriba.

### Informe de gastos
Lista los gastos de un año (o de todos) con su factura adjunta. Muestra el total y cuántos gastos están **sin factura**.

- **Generar PDF…:** resumen por categoría, detalle y, una por página, las facturas adjuntas. Pensado para imprimir o entregar al tesorero o a la junta.
- **Generar HTML…:** lo mismo para abrir en el navegador.

Los informes se guardan en la carpeta de datos (`informes`).

## 5. Facturas y recibos

Tipos:

| Documento | Para qué |
|---|---|
| **Factura emitida** | Cobrar a un tercero: cuotas, loterías, alquiler de material, patrocinios… |
| **Recibo** | Justificante, p. ej. *recibo de entrega* de participaciones sin pagar. |
| **Factura recibida** | Un proveedor te factura: alquiler de material, DJ/orquesta, suministros y, en clubs, **material deportivo** e instalaciones/arbitrajes. Es un **gasto**. |

Cómo se usan:

1. **Nueva factura… / Nuevo recibo… / Registrar factura recibida…**: datos del cliente o proveedor, categoría y **líneas** (descripción, cantidad, precio sin IVA, IVA 0/4/10/21 %). Puedes marcarla ya pagada. Al registrar una recibida se ofrece **adjuntar** la factura del proveedor.
2. Las emitidas reciben **número automático** (`F-2026/0001`; recibos `R-2026/0001`), con numeración correlativa por año. En las recibidas escribes el número del proveedor.
3. **Ver / imprimir** abre el documento en el navegador: imprime o *Guardar como PDF*.
4. **Marcar pagada** crea el ingreso (emitida) o el gasto (recibida) en Capital; **Deshacer pago** lo revierte.
5. **Adjuntar factura… / Ver adjunto:** guarda la foto o PDF de la factura. Los gastos adjuntos salen en el *Informe de gastos*.
6. **Anular:** las facturas no se borran (para conservar la numeración). Una anulada no cuenta en los totales.

Facturas ligadas a cuotas o loterías: se crean desde sus pantallas y **siguen el cobro de su origen** (no duplican el ingreso).

> Esto es facturación interna. No sustituye a un programa homologado ni incluye envío a Hacienda; consulta a tu gestor si tienes esa obligación.

## 6. Loterías

1. **Nuevo número…:** sorteo, número, fecha, precio por participación y participaciones totales.
2. **Participaciones…:** *Añadir venta* (a un socio o a un comprador externo; no deja vender más de las disponibles), *Marcar como pagada*, *Eliminar venta*, y **Factura / recibo de entrega…**:
   - venta **pagada** → *factura*;
   - venta **entregada sin pagar** → *recibo de entrega* (se marca pagado cuando cobras la venta).
3. Cobrar una venta genera un **ingreso en Capital**.
4. **Registrar premio…** y **Ver reparto…:** premio por participación y reparto por comprador. Puedes registrar como ingreso la parte de las participaciones sin vender.
5. **Eliminar** un número borra también sus ventas e ingresos; no se puede si tiene facturas o recibos sin anular.

## 7. Reuniones

Organiza las reuniones de la entidad: convocatoria, orden del día y acta.

- **Nueva reunión…:** fecha (aaaa-mm-dd), hora (hh:mm, opcional), lugar, asunto (obligatorio) y orden del día (un punto por línea).
- **Editar / acta…** (o doble clic): tras la reunión, escribe asistentes y acuerdos y marca *Reunión celebrada*.
- **Estado:** *Convocada* (fecha futura), *Pendiente de acta* (fecha pasada sin marcar como celebrada) o *Celebrada*.
- **Imprimir PDF…:** genera la convocatoria (o el acta, si está celebrada) con el logo de la entidad y espacio para las firmas de secretario/a y presidente/a. Se guarda en la carpeta de datos (`reuniones`).
- **Eliminar:** borra la reunión.

## 8. Usuarios y roles (solo ADMIN)

| Rol | Puede |
|---|---|
| **ADMIN** | Todo, incluida la gestión de usuarios, añadir entidades y restaurar copias. |
| **GESTOR** | Altas, bajas y modificaciones de datos. |
| **CONSULTA** | Solo ver (los botones de modificar se desactivan). |

- *Dar acceso a usuario…* crea un usuario nuevo (con contraseña) o da acceso a uno existente.
- *Cambiar rol…*, *Restablecer contraseña…* y *Quitar acceso*. Solo puedes restablecer la contraseña de un usuario si eres ADMIN en todas las entidades a las que accede.
- Siempre debe quedar **al menos un ADMIN** por entidad.
- Cada usuario puede cambiar su propia contraseña en *Usuario → Cambiar mi contraseña…* (mínimo 6 caracteres).

## 9. Entidades

- **Añadir otra entidad…:** quien la crea queda como ADMIN.
- **Editar entidad activa…:** nombre, CIF, dirección, localidad y provincia (ADMIN).
- **Cambiar logo… / Quitar logo:** el logo propio (PNG, JPG, GIF o BMP) aparece en la aplicación y en los PDF; sin él se usa el icono predefinido (ADMIN).
- **Desactivar entidad activa…:** deja de aparecer, pero los datos se conservan.

## 10. Copias de seguridad

*Archivo → Hacer copia de seguridad…* guarda un `.zip` con la base de datos y las carpetas de adjuntos. *Restaurar…* (solo ADMIN) admite esas copias `.zip` y las antiguas `.db` (solo datos): sustituye los datos por los de la copia, guarda antes la base de datos actual como `asociaciones.db.antes-de-restaurar` y cierra la aplicación; vuelve a abrirla.

La base de datos vive en `%LOCALAPPDATA%\ControlAsociaciones\data\asociaciones.db` (o en `.\data` si ya existía esa carpeta junto al programa). Junto a ella se guardan las carpetas `facturas` (adjuntos), `logos`, `informes` y `reuniones`.

> **Importante:** las copias antiguas `.db` **no** contienen las facturas adjuntas ni los logos. **Haz copias con regularidad.**

## 11. Preguntas frecuentes

- **¿Por qué no puedo borrar un apunte de Capital?** Lo generó un cobro; anula el cobro desde la cuota, la venta o la factura.
- **¿Por qué no puedo eliminar una cuota?** Está cobrada (anula el cobro) o tiene una factura (anúlala antes).
- **¿Por qué no puedo eliminar una lotería?** Tiene facturas o recibos sin anular.
- **El informe de gastos dice «sin factura».** Abre ese gasto en *Capital* (o la factura en *Facturas y recibos*) y adjúntala.
- **Olvidé la contraseña.** Otro ADMIN puede restablecerla en *Usuarios y roles*. Si eras el único, hay que restaurar una copia o intervenir la base de datos.
