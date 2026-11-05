-- =============================================================================
-- RDS Catálogo · base mesatech_catalogo · PostgreSQL 17
--
-- Las tablas las crea Hibernate con spring.jpa.hibernate.ddl-auto=update al
-- arrancar ms-catalogo. Este script documenta el esquema resultante y sirve
-- para reconstruirlo manualmente si se desea.
-- =============================================================================

CREATE TABLE IF NOT EXISTS categorias (
    id          BIGSERIAL PRIMARY KEY,
    nombre      VARCHAR(80)  NOT NULL UNIQUE,
    descripcion VARCHAR(255),
    activa      BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS prioridades (
    id         BIGSERIAL PRIMARY KEY,
    nombre     VARCHAR(80) NOT NULL UNIQUE,
    nivel      INTEGER     NOT NULL,
    sla_horas  INTEGER     NOT NULL
);

-- Consultas de verificación usadas en las evidencias
-- SELECT id, nombre, descripcion, activa FROM categorias ORDER BY id;
-- SELECT id, nombre, nivel, sla_horas FROM prioridades ORDER BY nivel;
