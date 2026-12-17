#!/usr/bin/env bash
# Builds and tests both backend and frontend from the monorepo root.
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "${SCRIPT_DIR}/.." && pwd)"

echo "==> Building and testing dms-backend (Maven verify)..."
(
  cd "${ROOT_DIR}/dms-backend"
  chmod +x mvnw
  ./mvnw -B clean verify
)

echo "==> Building and testing frontend (npm ci, lint, test, build)..."
(
  cd "${ROOT_DIR}/frontend"
  npm ci
  npm run lint
  npm test -- --run
  npm run build
)

echo "==> All builds and tests passed."
