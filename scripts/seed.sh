#!/usr/bin/env bash
set -euo pipefail

BASE_URL="${BASE_URL:-http://localhost:8080}"

USER_A="11111111-1111-1111-1111-111111111111"
USER_B="22222222-2222-2222-2222-222222222222"
USER_C="33333333-3333-3333-3333-333333333333"

post_login() {
  curl -s -o /dev/null -w "POST /events %{http_code}\n" \
    -X POST "$BASE_URL/events" \
    -H 'Content-Type: application/json' \
    -d "{\"userId\":\"$1\",\"loginTime\":\"$2\"}"
}

echo "Seeding logins"
post_login "$USER_A" "2026-07-20T08:00:00Z"
post_login "$USER_A" "2026-07-20T20:00:00Z"
post_login "$USER_B" "2026-07-20T09:00:00Z"
post_login "$USER_C" "2026-07-21T09:00:00Z"
post_login "$USER_A" "2026-08-01T09:00:00Z"

echo
echo "Queries"
echo "Daily 2026-07-20 (expect 2):"
curl -s "$BASE_URL/analytics/daily?date=2026-07-20"; echo
echo "Daily 2026-07-21 (expect 1):"
curl -s "$BASE_URL/analytics/daily?date=2026-07-21"; echo
echo "Monthly 2026-07 (expect 3):"
curl -s "$BASE_URL/analytics/monthly?month=2026-07"; echo
echo "Monthly 2026-08 (expect 1):"
curl -s "$BASE_URL/analytics/monthly?month=2026-08"; echo
