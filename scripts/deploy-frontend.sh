#!/usr/bin/env bash
# Manual frontend build, push, and EKS deployment script.
# Usage: REGISTRY=myuser TAG=1.0.0 ./scripts/deploy-frontend.sh
set -euo pipefail

REGISTRY="${REGISTRY:-DOCKERHUB_USER_PLACEHOLDER}"
IMAGE_NAME="infoveri-frontend"
TAG="${TAG:-$(git rev-parse --short HEAD 2>/dev/null || echo '0.0.1')}"
NAMESPACE="webapps"
FULL_IMAGE="${REGISTRY}/${IMAGE_NAME}:${TAG}"

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "${SCRIPT_DIR}/.." && pwd)"

echo "==> Building frontend image ${FULL_IMAGE}..."
docker build \
  --build-arg VITE_API_BASE_URL=/api \
  -t "${FULL_IMAGE}" \
  "${ROOT_DIR}/frontend"

echo "==> Pushing ${FULL_IMAGE}..."
docker push "${FULL_IMAGE}"

echo "==> Updating prod Kustomize overlay..."
if command -v kustomize >/dev/null 2>&1; then
  (cd "${ROOT_DIR}/k8s/overlays/prod" && kustomize edit set image "${REGISTRY}/${IMAGE_NAME}=${FULL_IMAGE}")
else
  echo "kustomize CLI not found; update k8s/overlays/prod/kustomization.yaml manually if needed."
fi

echo "==> Applying Kustomize manifests to namespace ${NAMESPACE}..."
kubectl apply -k "${ROOT_DIR}/k8s/overlays/prod"

echo "==> Waiting for rollout..."
kubectl -n "${NAMESPACE}" rollout status deployment/infoveri-frontend --timeout=180s
echo "==> Frontend deployed: ${FULL_IMAGE}"
