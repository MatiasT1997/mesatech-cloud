#!/usr/bin/env bash
# =============================================================================
# MesaTech Cloud - Preparacion de la instancia EC2 (Amazon Linux 2023)
# Instala Java 17 y PostgreSQL 15, crea las bases de datos y los servicios systemd.
#
# Uso (en la EC2, desde la carpeta donde subiste infra/ec2):
#   export DB_PASS_SOLICITUDES='...'  DB_PASS_CATALOGO='...'
#   export ENTRA_TENANT_ID='...'      ENTRA_API_AUDIENCE='...'
#   sudo -E bash setup-ec2.sh
# =============================================================================
set -euo pipefail

: "${DB_PASS_SOLICITUDES:?Defina DB_PASS_SOLICITUDES}"
: "${DB_PASS_CATALOGO:?Defina DB_PASS_CATALOGO}"
: "${ENTRA_TENANT_ID:?Defina ENTRA_TENANT_ID}"
: "${ENTRA_API_AUDIENCE:?Defina ENTRA_API_AUDIENCE}"

APP_DIR=/opt/mesatech
CONF_DIR=/etc/mesatech
HERE="$(cd "$(dirname "$0")" && pwd)"

echo "==> 1/5 Paquetes: Java 17 + PostgreSQL 15"
dnf install -y java-17-amazon-corretto-headless postgresql15 postgresql15-server

echo "==> 2/5 Inicializando PostgreSQL"
if [ ! -f /var/lib/pgsql/data/PG_VERSION ]; then
  postgresql-setup --initdb
fi
# Solo conexiones locales (127.0.0.1) con password (scram-sha-256)
PG_HBA=/var/lib/pgsql/data/pg_hba.conf
sed -i -E 's/^(host\s+all\s+all\s+127\.0\.0\.1\/32\s+)\S+/\1scram-sha-256/' "$PG_HBA"
sed -i -E 's/^(host\s+all\s+all\s+::1\/128\s+)\S+/\1scram-sha-256/' "$PG_HBA"
systemctl enable --now postgresql
systemctl restart postgresql

echo "==> 3/5 Bases de datos y usuarios (una BD por microservicio)"
# El usuario postgres no puede leer dentro de /home/ec2-user: se copia a /tmp
cp "$HERE/init-db.sql" /tmp/init-db.sql
chmod 644 /tmp/init-db.sql
sudo -u postgres psql -v ON_ERROR_STOP=1 \
  -v pass_sol="$DB_PASS_SOLICITUDES" -v pass_cat="$DB_PASS_CATALOGO" \
  -f /tmp/init-db.sql
rm -f /tmp/init-db.sql

echo "==> 4/5 Usuario de sistema, carpetas y variables de entorno"
id mesatech &>/dev/null || useradd --system --home "$APP_DIR" --shell /sbin/nologin mesatech
mkdir -p "$APP_DIR" "$CONF_DIR"
chown mesatech:mesatech "$APP_DIR"

cat > "$CONF_DIR/ms-solicitudes.env" <<EOF
DB_URL=jdbc:postgresql://127.0.0.1:5432/mesatech_solicitudes
DB_USER=solicitudes_user
DB_PASSWORD=$DB_PASS_SOLICITUDES
EOF

cat > "$CONF_DIR/ms-catalogo.env" <<EOF
DB_URL=jdbc:postgresql://127.0.0.1:5432/mesatech_catalogo
DB_USER=catalogo_user
DB_PASSWORD=$DB_PASS_CATALOGO
EOF

cat > "$CONF_DIR/bff.env" <<EOF
ENTRA_TENANT_ID=$ENTRA_TENANT_ID
ENTRA_API_AUDIENCE=$ENTRA_API_AUDIENCE
MS_SOLICITUDES_URL=http://127.0.0.1:8081
MS_CATALOGO_URL=http://127.0.0.1:8082
EOF

chown root:mesatech "$CONF_DIR"/*.env
chmod 640 "$CONF_DIR"/*.env

echo "==> 5/5 Servicios systemd"
cp "$HERE"/systemd/*.service /etc/systemd/system/
systemctl daemon-reload
systemctl enable mesatech-ms-solicitudes mesatech-ms-catalogo mesatech-bff

echo
echo "Listo. Ahora copie los .jar a $APP_DIR (bff.jar, ms-solicitudes.jar, ms-catalogo.jar) y ejecute:"
echo "  sudo bash $HERE/restart.sh"
