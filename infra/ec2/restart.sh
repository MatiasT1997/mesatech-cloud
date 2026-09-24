#!/usr/bin/env bash
# Reinicia los 3 servicios y muestra su estado y health checks.
# Uso: sudo bash restart.sh
set -uo pipefail

chown mesatech:mesatech /opt/mesatech/*.jar 2>/dev/null || true
systemctl restart mesatech-ms-solicitudes mesatech-ms-catalogo
sleep 5
systemctl restart mesatech-bff

echo "Esperando que los servicios levanten..."
for i in $(seq 1 30); do
  ok=0
  for url in http://127.0.0.1:8081/actuator/health http://127.0.0.1:8082/actuator/health http://127.0.0.1:8080/actuator/health; do
    curl -fs "$url" >/dev/null && ok=$((ok+1))
  done
  [ "$ok" -eq 3 ] && break
  sleep 3
done

systemctl --no-pager --lines=0 status postgresql mesatech-ms-solicitudes mesatech-ms-catalogo mesatech-bff
echo
echo "ms-solicitudes : $(curl -s http://127.0.0.1:8081/actuator/health)"
echo "ms-catalogo    : $(curl -s http://127.0.0.1:8082/actuator/health)"
echo "bff            : $(curl -s http://127.0.0.1:8080/actuator/health)"
echo
echo "Puertos en escucha (8081/8082 deben estar en 127.0.0.1; 8080 en *):"
ss -ltnp | grep -E ':(8080|8081|8082|5432)\s' || true
echo
echo "Logs: sudo journalctl -u mesatech-bff -f"
