#!/usr/bin/env bash
# End-to-end smoke test through the API gateway: register → login → address → cart → checkout → PAID → receipt.
# Usage: bash scripts/smoke-test.sh [BASE_URL]   (default http://localhost:8080). Needs curl + jq.
set -euo pipefail
BASE="${1:-http://localhost:8080}"
EMAIL="smoke-$(date +%s)@example.com"
PASS="Secret123"
ok()   { printf '  \033[32m✔\033[0m %s\n' "$*"; }
fail() { printf '  \033[31m✘ %s\033[0m\n' "$*"; exit 1; }
req()  { curl -sS -w '\n%{http_code}' "$@"; }   # prints body, then status on the last line
body() { sed '$d' <<<"$1"; }
code() { tail -n1 <<<"$1"; }

echo "Smoke test against $BASE"

printf '  waiting for services'
for i in $(seq 1 36); do
  if [ "$(curl -s -o /dev/null -w '%{http_code}' "$BASE/api/v1/products/1")" = "200" ]; then echo; break; fi
  printf '.'; sleep 5
  [ "$i" = 36 ] && { echo; fail "product-service not reachable via gateway after 3 min"; }
done

r=$(req -X POST "$BASE/api/v1/auth/register" -H 'Content-Type: application/json' \
  -d "{\"email\":\"$EMAIL\",\"password\":\"$PASS\",\"fullName\":\"Smoke Test\"}")
[ "$(code "$r")" = 201 ] && ok "register $EMAIL" || fail "register → $(code "$r") $(body "$r")"

r=$(req -X POST "$BASE/api/v1/auth/login" -H 'Content-Type: application/json' \
  -d "{\"email\":\"$EMAIL\",\"password\":\"$PASS\"}")
TOKEN=$(body "$r" | jq -r .accessToken)
[ "$(code "$r")" = 200 ] && [ -n "$TOKEN" ] && ok "login (JWT issued)" || fail "login → $(code "$r")"
AUTH=(-H "Authorization: Bearer $TOKEN")

r=$(req -X POST "$BASE/api/v1/users/me/addresses" "${AUTH[@]}" -H 'Content-Type: application/json' \
  -d '{"label":"Home","recipientName":"Smoke Test","phone":"9876543210","line1":"1 Beach Road","city":"Kakinada","state":"AP","postalCode":"533001","country":"India"}')
ADDRESS_ID=$(body "$r" | jq -r .id)
[ "$(code "$r")" = 201 ] && ok "address $ADDRESS_ID" || fail "address → $(code "$r") $(body "$r")"

r=$(req "$BASE/api/v1/products/search?q=headphones&size=1")
PRODUCT_ID=$(body "$r" | jq -r '.content[0].id')
[ "$(code "$r")" = 200 ] && [ "$PRODUCT_ID" != null ] && ok "search → product $PRODUCT_ID" || fail "search → $(code "$r")"

r=$(req -X PUT "$BASE/api/v1/cart/items/$PRODUCT_ID" "${AUTH[@]}" -H 'Content-Type: application/json' -d '{"quantity":1}')
[ "$(code "$r")" = 200 ] && ok "cart subtotal $(body "$r" | jq -r .subtotal) INR" || fail "cart → $(code "$r") $(body "$r")"

r=$(req -X POST "$BASE/api/v1/orders" "${AUTH[@]}" -H "Idempotency-Key: smoke-$EMAIL" -H 'Content-Type: application/json' \
  -d "{\"addressId\":$ADDRESS_ID,\"paymentMethod\":\"UPI\"}")
ORDER_ID=$(body "$r" | jq -r .id)
[ "$(code "$r")" = 201 ] && ok "checkout → order $ORDER_ID PENDING_PAYMENT" || fail "checkout → $(code "$r") $(body "$r")"

STATUS=""
for i in $(seq 1 30); do
  STATUS=$(curl -sS "$BASE/api/v1/orders/$ORDER_ID" "${AUTH[@]}" | jq -r .status)
  [ "$STATUS" = PAID ] && break
  sleep 1
done
[ "$STATUS" = PAID ] && ok "saga: order $ORDER_ID → PAID via Kafka (${i}s)" || fail "order stuck in $STATUS"

r=$(req "$BASE/api/v1/payments/orders/$ORDER_ID" "${AUTH[@]}")
[ "$(code "$r")" = 200 ] && ok "receipt $(body "$r" | jq -r .paymentId)" || fail "receipt → $(code "$r")"

echo "ALL CHECKS PASSED"
