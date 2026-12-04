#!/usr/bin/env bash
# =============================================================================
#  MesaTech Cloud - EP3 - Medicion de consumer lag por grupo y particion
#
#  Uso:
#     ./medir-lag.sh "antes-del-lote"
#     ./medir-lag.sh "con-eventos-pendientes"
#     ./medir-lag.sh "despues-de-la-recuperacion"
#
#  Cada ejecucion imprime en pantalla y ANEXA a lag.txt, con marca de tiempo
#  UTC, para poder comparar los tres momentos que pide la evaluacion.
#  El lag por particion es LOG-END-OFFSET menos CURRENT-OFFSET; el total del
#  grupo es la suma de sus tres particiones.
# =============================================================================
set -euo pipefail

ETIQUETA="${1:-medicion}"
BROKER="localhost:29092"
SALIDA="lag.txt"

GRUPOS=(
  "ms-solicitudes-creadas"
  "ms-solicitudes-estado"
  "ms-catalogo-prioridad"
)

TS="$(date -u +%Y-%m-%dT%H:%M:%SZ)"

{
  echo "==============================================================================="
  echo "  $TS   ·   $ETIQUETA"
  echo "==============================================================================="
} | tee -a "$SALIDA"

for g in "${GRUPOS[@]}"; do
  {
    echo
    echo "--- grupo: $g"
  } | tee -a "$SALIDA"

  SALIDA_GRUPO="$(docker exec kafka kafka-consumer-groups \
      --bootstrap-server "$BROKER" --describe --group "$g" 2>/dev/null || true)"

  if [ -z "$SALIDA_GRUPO" ]; then
    echo "    (el grupo todavia no existe: ningun consumidor se ha conectado)" | tee -a "$SALIDA"
    continue
  fi

  echo "$SALIDA_GRUPO" | tee -a "$SALIDA"

  TOTAL="$(echo "$SALIDA_GRUPO" | awk '$6 ~ /^[0-9]+$/ { s += $6 } END { print s+0 }')"
  echo "    LAG TOTAL DEL GRUPO: $TOTAL" | tee -a "$SALIDA"
done

echo | tee -a "$SALIDA"
echo "Guardado en $SALIDA"
