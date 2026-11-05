-- =============================================================================
-- RDS Solicitudes · base mesatech_solicitudes · PostgreSQL 17
-- =============================================================================

CREATE TABLE IF NOT EXISTS solicitudes (
    id                  BIGSERIAL PRIMARY KEY,
    titulo              VARCHAR(120)  NOT NULL,
    descripcion         VARCHAR(2000) NOT NULL,
    categoria_id        BIGINT        NOT NULL,
    prioridad_id        BIGINT        NOT NULL,
    solicitante_id      VARCHAR(100)  NOT NULL,
    solicitante_nombre  VARCHAR(150),
    solicitante_email   VARCHAR(200),
    estado              VARCHAR(20)   NOT NULL,
    operador_id         VARCHAR(100),
    operador_nombre     VARCHAR(150),
    fecha_creacion      TIMESTAMPTZ   NOT NULL,
    fecha_actualizacion TIMESTAMPTZ
);

CREATE TABLE IF NOT EXISTS historial_estados (
    id              BIGSERIAL PRIMARY KEY,
    solicitud_id    BIGINT       NOT NULL REFERENCES solicitudes(id),
    estado_anterior VARCHAR(20),
    estado_nuevo    VARCHAR(20)  NOT NULL,
    comentario      VARCHAR(1000),
    usuario_id      VARCHAR(100),
    usuario_nombre  VARCHAR(150),
    fecha           TIMESTAMPTZ  NOT NULL
);

-- -----------------------------------------------------------------------------
-- EP2: copia local de categorías recibida por RabbitMQ.
-- La clave primaria es el id ORIGINAL de RDS Catálogo, no una autogenerada:
-- así la referencia al registro de origen queda conservada.
-- Este microservicio NUNCA consulta la base de datos de Catálogo.
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS categorias_catalogo (
    categoria_id BIGINT       PRIMARY KEY,
    nombre       VARCHAR(80)  NOT NULL,
    descripcion  VARCHAR(255),
    activa       BOOLEAN      NOT NULL DEFAULT TRUE,
    event_id     VARCHAR(36)  NOT NULL,
    tipo_evento  VARCHAR(60)  NOT NULL,
    fecha_evento TIMESTAMPTZ  NOT NULL,
    recibido_en  TIMESTAMPTZ  NOT NULL
);

-- Consultas de verificación usadas en las evidencias
-- SELECT categoria_id, nombre, event_id, fecha_evento, recibido_en
--   FROM categorias_catalogo ORDER BY categoria_id;
-- SELECT id, titulo, estado, categoria_id FROM solicitudes ORDER BY id;
