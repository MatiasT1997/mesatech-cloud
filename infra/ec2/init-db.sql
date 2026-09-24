-- MesaTech Cloud - bases de datos (una por microservicio)
-- Se ejecuta con: sudo -u postgres psql -v pass_sol='...' -v pass_cat='...' -f init-db.sql
-- Las tablas las crea cada microservicio (JPA ddl-auto=update).

SELECT format('CREATE ROLE solicitudes_user LOGIN PASSWORD %L', :'pass_sol')
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'solicitudes_user')\gexec

SELECT format('CREATE ROLE catalogo_user LOGIN PASSWORD %L', :'pass_cat')
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'catalogo_user')\gexec

-- Si el rol ya existia, se actualiza la contrasena
SELECT format('ALTER ROLE solicitudes_user PASSWORD %L', :'pass_sol')\gexec
SELECT format('ALTER ROLE catalogo_user PASSWORD %L', :'pass_cat')\gexec

SELECT 'CREATE DATABASE mesatech_solicitudes OWNER solicitudes_user'
WHERE NOT EXISTS (SELECT 1 FROM pg_database WHERE datname = 'mesatech_solicitudes')\gexec

SELECT 'CREATE DATABASE mesatech_catalogo OWNER catalogo_user'
WHERE NOT EXISTS (SELECT 1 FROM pg_database WHERE datname = 'mesatech_catalogo')\gexec

-- Cada usuario solo puede conectarse a su propia base
REVOKE CONNECT ON DATABASE mesatech_solicitudes FROM PUBLIC;
REVOKE CONNECT ON DATABASE mesatech_catalogo FROM PUBLIC;
GRANT CONNECT ON DATABASE mesatech_solicitudes TO solicitudes_user;
GRANT CONNECT ON DATABASE mesatech_catalogo TO catalogo_user;
