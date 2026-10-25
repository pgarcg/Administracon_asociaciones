-- Esquema inicial: base de entrada principal de la aplicacion.
-- Define QUE somos (tipo de entidad) y permite que, desde el principio,
-- convivan varias entidades (multi-entidad) aunque se empiece con una sola.

PRAGMA foreign_keys = ON;

-- Catalogo de tipos de entidad de alto nivel.
CREATE TABLE IF NOT EXISTS tipo_entidad (
    id      INTEGER PRIMARY KEY,
    codigo  TEXT NOT NULL UNIQUE,   -- FESTERA, DEPORTIVA, RELIGIOSA, MUSICAL, OTRO
    nombre  TEXT NOT NULL
);

-- Catalogo de subtipos/disciplinas, dependiente del tipo de entidad.
-- Para FESTERA: falla, peña taurina, clavaria, comision de fiestas, club de actividades, otro.
-- Para DEPORTIVA: la disciplina deportiva (futbol, baloncesto, pelota valenciana...).
-- Es una tabla abierta: el usuario puede añadir nuevos subtipos/disciplinas desde la app.
CREATE TABLE IF NOT EXISTS subtipo_entidad (
    id               INTEGER PRIMARY KEY AUTOINCREMENT,
    tipo_entidad_id  INTEGER NOT NULL REFERENCES tipo_entidad(id),
    nombre           TEXT NOT NULL,
    UNIQUE (tipo_entidad_id, nombre)
);

-- Cada fila es una entidad gestionada por la aplicacion (una asociacion o un club).
-- La instalacion arranca con una unica fila aqui, pero la tabla admite mas
-- desde el momento cero: "añadir otra entidad" simplemente inserta una fila nueva.
CREATE TABLE IF NOT EXISTS entidad (
    id                  INTEGER PRIMARY KEY AUTOINCREMENT,
    nombre              TEXT NOT NULL,
    tipo_entidad_id     INTEGER NOT NULL REFERENCES tipo_entidad(id),
    subtipo_entidad_id  INTEGER REFERENCES subtipo_entidad(id),
    cif                 TEXT,
    direccion           TEXT,
    localidad           TEXT,
    provincia           TEXT,
    fecha_alta          TEXT NOT NULL DEFAULT (datetime('now')),
    activa              INTEGER NOT NULL DEFAULT 1
);

-- Usuarios de la aplicacion (personas que acceden, no socios).
CREATE TABLE IF NOT EXISTS usuario (
    id               INTEGER PRIMARY KEY AUTOINCREMENT,
    nombre_usuario   TEXT NOT NULL UNIQUE,
    nombre_completo  TEXT,
    email            TEXT,
    password_hash    TEXT,
    fecha_alta       TEXT NOT NULL DEFAULT (datetime('now'))
);

-- Relacion N:M entre usuarios y entidades: un usuario puede pertenecer a una
-- o varias entidades (y con un rol distinto en cada una), lo que permite
-- comparar/consultar segun a que entidad(es) esta vinculado.
CREATE TABLE IF NOT EXISTS usuario_entidad (
    usuario_id  INTEGER NOT NULL REFERENCES usuario(id),
    entidad_id  INTEGER NOT NULL REFERENCES entidad(id),
    rol         TEXT NOT NULL DEFAULT 'ADMIN',  -- ADMIN, GESTOR, CONSULTA...
    fecha_alta  TEXT NOT NULL DEFAULT (datetime('now')),
    PRIMARY KEY (usuario_id, entidad_id)
);

-- Catalogo inicial de tipos.
INSERT OR IGNORE INTO tipo_entidad (id, codigo, nombre) VALUES
    (1, 'FESTERA',   'Asociacion festera'),
    (2, 'DEPORTIVA', 'Club deportivo'),
    (3, 'OTRO',      'Otra entidad'),
    (4, 'RELIGIOSA', 'Asociacion religiosa'),
    (5, 'MUSICAL',   'Asociacion musical');

-- Subtipos festeros de partida (ampliable desde la app).
INSERT OR IGNORE INTO subtipo_entidad (tipo_entidad_id, nombre) VALUES
    (1, 'Falla'),
    (1, 'Peña taurina'),
    (1, 'Clavaria'),
    (1, 'Comision de fiestas'),
    (1, 'Club de actividades'),
    (1, 'Otro');

-- Disciplinas deportivas de partida (ampliable desde la app).
INSERT OR IGNORE INTO subtipo_entidad (tipo_entidad_id, nombre) VALUES
    (2, 'Futbol'),
    (2, 'Futbol sala'),
    (2, 'Baloncesto'),
    (2, 'Balonmano'),
    (2, 'Voleibol'),
    (2, 'Pelota valenciana'),
    (2, 'Ciclismo'),
    (2, 'Atletismo'),
    (2, 'Natacion'),
    (2, 'Otro deporte'),
    (2, 'Ajedrez'),
    (2, 'Tenis'),
    (2, 'Padel');

-- Asociaciones religiosas (clavarios, cofradias...) y musicales (ampliable desde la app).
INSERT OR IGNORE INTO subtipo_entidad (tipo_entidad_id, nombre) VALUES
    (4, 'Clavaria'),
    (4, 'Cofradia'),
    (4, 'Hermandad'),
    (4, 'Mayordomia'),
    (4, 'Otra'),
    (5, 'Banda de musica'),
    (5, 'Coro'),
    (5, 'Charanga'),
    (5, 'Escuela de musica'),
    (5, 'Dolçaina i tabal'),
    (5, 'Rondalla'),
    (5, 'Otra');

-- ---------------------------------------------------------------------
-- Socios y cuotas (por entidad)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS socio (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    entidad_id  INTEGER NOT NULL REFERENCES entidad(id),
    nombre      TEXT NOT NULL,
    dni         TEXT,
    telefono    TEXT,
    email       TEXT,
    fecha_alta  TEXT NOT NULL DEFAULT (date('now')),
    fecha_baja  TEXT
);

CREATE TABLE IF NOT EXISTS cuota (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    socio_id     INTEGER NOT NULL REFERENCES socio(id),
    concepto     TEXT NOT NULL,
    importe      REAL NOT NULL,
    fecha        TEXT NOT NULL DEFAULT (date('now')),
    pagada       INTEGER NOT NULL DEFAULT 0,
    fecha_pago   TEXT
);

-- ---------------------------------------------------------------------
-- Capital: ingresos y gastos (por entidad)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS movimiento (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    entidad_id  INTEGER NOT NULL REFERENCES entidad(id),
    fecha       TEXT NOT NULL,
    tipo        TEXT NOT NULL CHECK (tipo IN ('INGRESO', 'GASTO')),
    categoria   TEXT,
    concepto    TEXT NOT NULL,
    importe     REAL NOT NULL CHECK (importe >= 0)
);

-- ---------------------------------------------------------------------
-- Loterias: numeros, participaciones y reparto
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS loteria (
    id                INTEGER PRIMARY KEY AUTOINCREMENT,
    entidad_id        INTEGER NOT NULL REFERENCES entidad(id),
    nombre            TEXT NOT NULL,
    numero            TEXT NOT NULL,
    fecha_sorteo      TEXT,
    precio_particip   REAL NOT NULL DEFAULT 0,
    total_particip    INTEGER NOT NULL DEFAULT 0,
    premio            REAL
);

CREATE TABLE IF NOT EXISTS participacion (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    loteria_id   INTEGER NOT NULL REFERENCES loteria(id),
    socio_id     INTEGER REFERENCES socio(id),
    comprador    TEXT NOT NULL,
    cantidad     INTEGER NOT NULL CHECK (cantidad > 0),
    pagada       INTEGER NOT NULL DEFAULT 0
)
;

-- ---------------------------------------------------------------------
-- Facturas y recibos (emitidos por la entidad o recibidos de proveedores)
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS factura (
    id                 INTEGER PRIMARY KEY AUTOINCREMENT,
    entidad_id         INTEGER NOT NULL REFERENCES entidad(id),
    tipo               TEXT NOT NULL CHECK (tipo IN ('EMITIDA', 'RECIBIDA')),
    documento          TEXT NOT NULL DEFAULT 'FACTURA' CHECK (documento IN ('FACTURA', 'RECIBO')),
    numero             TEXT NOT NULL,
    fecha              TEXT NOT NULL,
    tercero_nombre     TEXT NOT NULL,
    tercero_nif        TEXT,
    tercero_direccion  TEXT,
    socio_id           INTEGER REFERENCES socio(id),
    categoria          TEXT,
    notas              TEXT,
    estado             TEXT NOT NULL DEFAULT 'PENDIENTE' CHECK (estado IN ('PENDIENTE', 'PAGADA', 'ANULADA')),
    fecha_pago         TEXT,
    cuota_id           INTEGER REFERENCES cuota(id),
    participacion_id   INTEGER REFERENCES participacion(id)
);

CREATE UNIQUE INDEX IF NOT EXISTS ux_factura_emitida_numero
    ON factura (entidad_id, numero) WHERE tipo = 'EMITIDA';

CREATE TABLE IF NOT EXISTS factura_linea (
    id               INTEGER PRIMARY KEY AUTOINCREMENT,
    factura_id       INTEGER NOT NULL REFERENCES factura(id),
    descripcion      TEXT NOT NULL,
    cantidad         REAL NOT NULL DEFAULT 1,
    precio_unitario  REAL NOT NULL,
    iva_pct          REAL NOT NULL DEFAULT 0
)
