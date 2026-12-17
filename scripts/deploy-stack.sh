#!/usr/bin/env bash
# Build, push, and deploy the frontend and backend as one release.
# Usage: REGISTRY=myuser TAG=1.0.0 bash scripts/deploy-stack.sh
set -euo pipefail

REGISTRY="${REGISTRY:?Set REGISTRY to your Docker Hub user or organization}"
TAG="${TAG:-$(git rev-parse --short HEAD 2>/dev/null || echo '0.0.1')}"
NAMESPACE="webapps"
BACKEND_IMAGE="${REGISTRY}/infoveri-backend:${TAG}"
FRONTEND_IMAGE="${REGISTRY}/infoveri-frontend:${TAG}"

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "${SCRIPT_DIR}/.." && pwd)"
OVERLAY_DIR="${ROOT_DIR}/k8s/overlays/prod"

echo "==> Building backend image ${BACKEND_IMAGE}..."
docker build -t "${BACKEND_IMAGE}" "${ROOT_DIR}/dms-backend"

echo "==> Building frontend image ${FRONTEND_IMAGE}..."
docker build \
  --build-arg VITE_API_BASE_URL=/api \
  -t "${FRONTEND_IMAGE}" \
  "${ROOT_DIR}/frontend"

echo "==> Pushing both images..."
docker push "${BACKEND_IMAGE}"
docker push "${FRONTEND_IMAGE}"

echo "==> Updating production overlay..."
(
  cd "${OVERLAY_DIR}"
  kustomize edit set image "DOCKERHUB_USER_PLACEHOLDER/infoveri-backend=${BACKEND_IMAGE}"
  kustomize edit set image "DOCKERHUB_USER_PLACEHOLDER/infoveri-frontend=${FRONTEND_IMAGE}"
)

echo "==> Applying full stack to namespace ${NAMESPACE}..."
kubectl apply -k "${OVERLAY_DIR}"

echo "==> Waiting for both deployments..."
kubectl -n "${NAMESPACE}" rollout status deployment/infoveri-backend --timeout=300s
kubectl -n "${NAMESPACE}" rollout status deployment/infoveri-frontend --timeout=300s
echo "==> Full stack deployed with tag ${TAG}"
