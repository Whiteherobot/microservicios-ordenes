#!/usr/bin/env bash
# Prueba de punta a punta por el gateway, con todo el compose levantado.
#   scripts/probar.sh [http://localhost:8080]
set -uo pipefail
g="${1:-http://localhost:8080}"
fallas=0

revisar() { # descripción, código esperado, método, ruta, [cuerpo], [Idempotency-Key]
  local codigo
  codigo=$(curl -s -o /tmp/respuesta.json -w '%{http_code}' -X "$3" "$g$4" -H 'Content-Type: application/json' \
    ${6:+-H "Idempotency-Key: $6"} ${5:+-d "$5"})
  if [[ "$codigo" == "$2" ]]; then echo "ok     $1"; else echo "FALLA  $1 ($codigo: $(cat /tmp/respuesta.json))"; fallas=$((fallas + 1)); fi
}

revisar "crear producto" 201 POST /v1/products '{"name":"Monitor 24","price":150,"stock":5,"weight":4.5}'
id=$(python3 -c 'import json; print(json.load(open("/tmp/respuesta.json"))["id"])')
orden="{\"productId\":$id,\"quantity\":2,\"destination\":\"Cuenca\",\"distance\":12}"
revisar "crear orden" 201 POST /v1/orders "$orden" compra-1
total=$(python3 -c 'import json; print(json.load(open("/tmp/respuesta.json"))["total"])')
[[ "$total" == "311.9" ]] && echo "ok     total 300 + envío 11.90" || { echo "FALLA  total $total"; fallas=$((fallas + 1)); }
revisar "la misma Idempotency-Key devuelve la orden" 200 POST /v1/orders "$orden" compra-1
stock=$(curl -s "$g/v1/products/$id" | python3 -c 'import json,sys; print(json.load(sys.stdin)["stock"])')
[[ "$stock" == 3 ]] && echo "ok     el stock bajó una sola vez" || { echo "FALLA  stock $stock"; fallas=$((fallas + 1)); }
revisar "sin stock suficiente" 409 POST /v1/orders "{\"productId\":$id,\"quantity\":9,\"destination\":\"Quito\",\"distance\":400}"
revisar "producto inexistente" 404 POST /v1/orders '{"productId":999,"quantity":1,"destination":"Quito","distance":400}'
revisar "cantidad negativa en product-service" 400 POST "/v1/products/$id/decrease-stock?quantity=-5"

docker compose stop shipping-service >/dev/null 2>&1
revisar "shipping caído: 503" 503 POST /v1/orders "{\"productId\":$id,\"quantity\":1,\"destination\":\"Loja\",\"distance\":200}"
docker compose start shipping-service >/dev/null 2>&1

echo "$fallas fallas"
exit $((fallas > 0))
