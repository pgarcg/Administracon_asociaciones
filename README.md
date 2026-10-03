# Control de Asociaciones y Clubs

Aplicacion de escritorio en Java (JavaFX) para la gestion de asociaciones
festeras (fallas, peñas taurinas, clavarias, comisiones de fiestas, clubs
de actividades...) y clubs deportivos (por disciplina), incluyendo mas
adelante socios, capital y loterias.

## Estado actual

Esta primera entrega monta la **base de entrada principal**: la pantalla y
el modelo de datos que fijan que tipo de entidad se va a gestionar antes de
tocar nada mas.

- Al arrancar por primera vez (no hay ninguna entidad en la base de datos)
  se abre de forma obligatoria la pantalla **"Configuracion inicial"**:
  nombre de la entidad, tipo (Asociacion festera / Club deportivo / Otra) y,
  segun el tipo, su **subtipo** (falla, peña taurina, clavaria, comision de
  fiestas, club de actividades, otro) o su **disciplina** (futbol,
  baloncesto, pelota valenciana, etc.). Ambas listas son catalogos abiertos:
  desde la propia pantalla se puede pulsar "Añadir nuevo..." para dar de
  alta un subtipo o disciplina que no esté en la lista.
- En arranques posteriores se abre la ventana principal, que lista las
  entidades ya dadas de alta y permite **añadir otra entidad** desde el
  menu "Entidades". El modelo ya esta pensado para multi-entidad desde el
  primer dia: se empieza con una sola, pero la base de datos admite varias
  sin cambios de esquema.
- Hay una tabla `usuario` y una relacion `usuario_entidad` (usuario -
  entidad - rol) preparada para cuando se aborde el control de accesos:
  un mismo usuario podra estar vinculado a una o varias entidades.

## Estructura

```
src/main/java/com/pedro/asociaciones/
  model/   Entidad, TipoEntidad, SubtipoEntidad, TipoEntidadCodigo
  db/      DatabaseManager (SQLite embebida, aplica el esquema al arrancar)
  dao/     EntidadDao, TipoEntidadDao, SubtipoEntidadDao
  ui/      MainApp, SetupEntidadController, MainWindowController
src/main/resources/
  db/schema.sql        Esquema + catalogos iniciales (tipos/subtipos/disciplinas)
  fxml/setup_entidad.fxml
  fxml/main_window.fxml
```

La base de datos se guarda en `./data/asociaciones.db` (SQLite), junto a
donde se ejecute la aplicacion. Se crea sola la primera vez.

## Como arrancar (en tu equipo, con Maven e internet)

```bash
mvn javafx:run
```

La primera vez Maven necesita descargar JavaFX y el driver de SQLite desde
Maven Central (por eso hace falta conexion a internet la primera vez; luego
queda todo en el repositorio local `~/.m2`). El `pom.xml` detecta solo si
tu sistema es Windows/Linux/Mac para bajar las librerias nativas de
JavaFX correctas.

Requisitos: JDK 21 y Maven (ya los tienes instalados). Si prefieres usar
Scene Builder para retocar las pantallas, los ficheros `.fxml` estan en
`src/main/resources/fxml/`.

## Siguientes pasos sugeridos

1. Pantalla de gestion de socios (altas, bajas, cuotas) por entidad.
2. Modulo de capital: ingresos/gastos, saldo por entidad.
3. Modulo de loterias: numeros, participaciones, reparto de beneficios.
4. Pantalla de usuarios y roles (usar la tabla `usuario_entidad` ya creada).
5. Selector de "entidad activa" en la ventana principal cuando haya mas
   de una, para cambiar el contexto de trabajo sin reiniciar la app.
