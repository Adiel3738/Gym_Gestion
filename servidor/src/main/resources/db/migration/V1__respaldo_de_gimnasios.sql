-- Todo lleva id_negocio en su llave: los datos de un gimnasio nunca se mezclan con los de otro.
-- Los momentos están en UTC. Los días (vence, dia) son del calendario del gimnasio. El dinero son centavos.
-- No hay llaves foráneas entre los datos respaldados: el equipo ya las garantiza y una copia debe poder guardar todo.

CREATE TABLE claves (
    id_clave   BIGINT AUTO_INCREMENT PRIMARY KEY,
    nombre     VARCHAR(120) NOT NULL UNIQUE,
    hash       CHAR(64) NOT NULL UNIQUE,
    id_negocio CHAR(36),
    activa     BOOLEAN NOT NULL DEFAULT TRUE,
    creada_utc DATETIME(6) NOT NULL,
    usada_utc  DATETIME(6),
    INDEX idx_claves_negocio (id_negocio)
) DEFAULT CHARSET = utf8mb4;

-- Historial completo: permite ver cómo estaba un registro antes de un cambio equivocado.
CREATE TABLE eventos (
    id_negocio   CHAR(36) NOT NULL,
    id_evento    CHAR(32) NOT NULL,
    tabla        VARCHAR(20) NOT NULL,
    id_registro  CHAR(36) NOT NULL,
    datos        JSON NOT NULL,
    creado_utc   DATETIME(6) NOT NULL,
    recibido_utc DATETIME(6) NOT NULL,
    PRIMARY KEY (id_negocio, id_evento),
    INDEX idx_eventos_registro (id_negocio, tabla, id_registro, creado_utc)
) DEFAULT CHARSET = utf8mb4;

CREATE TABLE negocios (
    id_negocio CHAR(36) NOT NULL, id CHAR(36) NOT NULL,
    nombre VARCHAR(255) NOT NULL, telefono VARCHAR(60), direccion VARCHAR(255), logo MEDIUMTEXT,
    precio_visita_centavos BIGINT, creado_utc DATETIME(6) NOT NULL, version_perfil INT NOT NULL,
    PRIMARY KEY (id_negocio, id)
) DEFAULT CHARSET = utf8mb4;

CREATE TABLE usuarios (
    id_negocio CHAR(36) NOT NULL, id CHAR(36) NOT NULL,
    nombre VARCHAR(255) NOT NULL, acceso VARCHAR(120) NOT NULL, rol VARCHAR(30) NOT NULL, activo BOOLEAN NOT NULL,
    creado_utc DATETIME(6) NOT NULL,
    PRIMARY KEY (id_negocio, id)
) DEFAULT CHARSET = utf8mb4;

CREATE TABLE socios (
    id_negocio CHAR(36) NOT NULL, id CHAR(36) NOT NULL,
    numero INT NOT NULL, nombre VARCHAR(255) NOT NULL, telefono VARCHAR(60), correo VARCHAR(320), observaciones TEXT,
    activo BOOLEAN NOT NULL, creado_utc DATETIME(6) NOT NULL, version INT NOT NULL,
    PRIMARY KEY (id_negocio, id), INDEX idx_socios_numero (id_negocio, numero)
) DEFAULT CHARSET = utf8mb4;

CREATE TABLE planes (
    id_negocio CHAR(36) NOT NULL, id CHAR(36) NOT NULL,
    nombre VARCHAR(255) NOT NULL, precio_centavos BIGINT NOT NULL, duracion VARCHAR(30) NOT NULL,
    activo BOOLEAN NOT NULL, creado_utc DATETIME(6) NOT NULL, version INT NOT NULL,
    PRIMARY KEY (id_negocio, id)
) DEFAULT CHARSET = utf8mb4;

CREATE TABLE pagos (
    id_negocio CHAR(36) NOT NULL, id CHAR(36) NOT NULL,
    folio INT NOT NULL, concepto VARCHAR(255) NOT NULL, total_centavos BIGINT NOT NULL, forma VARCHAR(30) NOT NULL,
    id_usuario CHAR(36) NOT NULL, cobrado_utc DATETIME(6) NOT NULL, cancelado_utc DATETIME(6),
    cancelado_por CHAR(36), motivo_cancelacion VARCHAR(500),
    PRIMARY KEY (id_negocio, id), INDEX idx_pagos_fecha (id_negocio, cobrado_utc)
) DEFAULT CHARSET = utf8mb4;

CREATE TABLE membresias (
    id_negocio CHAR(36) NOT NULL, id CHAR(36) NOT NULL,
    id_socio CHAR(36) NOT NULL, id_plan CHAR(36) NOT NULL, id_pago CHAR(36) NOT NULL,
    inicio DATE NOT NULL, vence DATE NOT NULL, dia_corte INT NOT NULL,
    PRIMARY KEY (id_negocio, id), INDEX idx_membresias_socio (id_negocio, id_socio, vence)
) DEFAULT CHARSET = utf8mb4;

CREATE TABLE visitas (
    id_negocio CHAR(36) NOT NULL, id CHAR(36) NOT NULL,
    id_socio CHAR(36), nombre VARCHAR(255), id_pago CHAR(36), id_usuario CHAR(36) NOT NULL,
    dia DATE NOT NULL, registrada_utc DATETIME(6) NOT NULL,
    PRIMARY KEY (id_negocio, id), INDEX idx_visitas_dia (id_negocio, dia)
) DEFAULT CHARSET = utf8mb4;

CREATE TABLE auditoria (
    id_negocio CHAR(36) NOT NULL, id CHAR(36) NOT NULL,
    id_usuario CHAR(36) NOT NULL, nombre_usuario VARCHAR(255), accion VARCHAR(120) NOT NULL, id_registro CHAR(36) NOT NULL, detalle TEXT NOT NULL,
    fecha_utc DATETIME(6) NOT NULL,
    PRIMARY KEY (id_negocio, id), INDEX idx_auditoria_fecha (id_negocio, fecha_utc)
) DEFAULT CHARSET = utf8mb4;
