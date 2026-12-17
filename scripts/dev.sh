#!/usr/bin/env bash
# Starts Infoveri backend and frontend in the current terminal (Ctrl+C stops both).
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "${SCRIPT_DIR}/.." && pwd)"

# Load root .env if present so the backend picks up DB/Supabase/JWT variables.
if [[ -f "${ROOT_DIR}/.env" ]]; then
  set -a
  # shellcheck disable=SC1091
  source "${ROOT_DIR}/.env"
  set +a
fi

cleanup() {
  trap - EXIT INT TERM
  kill 0 2>/dev/null || true
}
trap cleanup EXIT INT TERM

echo "Starting Infoveri backend on http://localhost:8080 ..."
(cd "${ROOT_DIR}/dms-backend" && ./mvnw spring-boot:run) &

echo "Starting Infoveri frontend on http://localhost:5173 ..."
(cd "${ROOT_DIR}/frontend" && npm run dev) &

wait
