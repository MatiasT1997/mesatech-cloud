#!/usr/bin/env bash
# Prepara una EC2 con Amazon Linux 2023 para correr los JAR de MesaTech.
# Uso:  sudo bash preparar-maquina.sh
set -euo pipefail

echo "==> Java 17"
dnf install -y java-17-amazon-corretto-headless postgresql15

echo "==> Usuario de servicio sin shell y carpetas"
id mesatech &>/dev/null || useradd --system --home /opt/mesatech --shell /sbin/nologin mesatech
mkdir -p /opt/mesatech /etc/mesatech
chown mesatech:mesatech /opt/mesatech

echo "==> Unidades systemd"
cp systemd/*.service /etc/systemd/system/
systemctl daemon-reload

echo
echo "Listo. Ahora:"
echo "  1. Crear los archivos .env en /etc/mesatech/ (chmod 640, chown root:mesatech)"
echo "  2. Dejar los .jar en /opt/mesatech/"
echo "  3. systemctl enable --now <servicio>"
java -version
