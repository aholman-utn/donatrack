#!/usr/bin/env bash
set -u

INTERVALO_SEGUNDOS=$((12 * 60))

URLS=(
  "https://servicio-logistica-latest.onrender.com"
  "https://donatrack-donaciones-jjlb.onrender.com"
  "https://donatrack-incentivos-jjgy.onrender.com"
  "https://donatrack-notificaciones-497j.onrender.com"
  "https://donatrack-iam.onrender.com"
  "https://donatrack-gateway-mtht.onrender.com"
)

detener() {
  echo ""
  echo "Keep-alive detenido."
  exit 0
}

trap detener INT TERM

echo "Iniciando keep-alive cada 12 minutos (${#URLS[@]} servicios). Presioná Ctrl+C para salir."

while true; do
  inicio=$(date +%s)
  echo ""
  echo "[$(date '+%H:%M:%S')] Enviando ping a Render..."
  for url in "${URLS[@]}"; do
    (
      salida=$(curl -s -o /dev/null -w "%{http_code} %{time_total}" --connect-timeout 15 --max-time 180 "$url")
      estado=$?
      codigo=${salida%% *}
      tiempo=${salida##* }
      if [ "$estado" -ne 0 ] || [ "$codigo" = "000" ]; then
        echo "  ERR (exit $estado, ${tiempo}s) -> $url"
      else
        echo "  $codigo (${tiempo}s) -> $url"
      fi
    ) &
  done
  wait

  transcurrido=$(( $(date +%s) - inicio ))
  espera=$(( INTERVALO_SEGUNDOS - transcurrido ))
  if [ "$espera" -gt 0 ]; then
    sleep "$espera" &
    wait $!
  fi
done

