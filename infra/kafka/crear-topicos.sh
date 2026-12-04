#!/usr/bin/env bash
# =============================================================================
#  MesaTech Cloud - EP3 - Creacion explicita de los topicos
#  Tres topicos de negocio + uno auxiliar de rechazos, TRES particiones cada uno.
#  Ejecutar en la EC2 del broker:   ./crear-topicos.sh
# =============================================================================
set -euo pipefail

BROKER="localhost:29092"
PARTICIONES=3
REPLICAS=1

TOPICOS=(
  "mesatech.solicitudes.creadas"
  "mesatech.solicitudes.estado"
  "mesatech.catalogo.prioridad"
  "mesatech.eventos.rechazados"
)

echo "Creando topicos en $BROKER"
echo

for t in "${TOPICOS[@]}"; do
  if docker exec kafka kafka-topics --bootstrap-server "$BROKER" --list 2>/dev/null | grep -qx "$t"; then
    echo "  ya existe : $t"
  else
    docker exec kafka kafka-topics --bootstrap-server "$BROKER" \
      --create --topic "$t" \
      --partitions "$PARTICIONES" --replication-factor "$REPLICAS" >/dev/null
    echo "  creado    : $t"
  fi
done

echo
echo "=== Topologia resultante ==="
for t in "${TOPICOS[@]}"; do
  docker exec kafka kafka-topics --bootstrap-server "$BROKER" --describe --topic "$t"
  echo
done
