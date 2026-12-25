#!/usr/bin/env bash
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
FRONTEND_DIR="${REPO_ROOT}/frontend"
BUILD_DIR="${FRONTEND_DIR}/dist"
DEPLOY_DIR="/var/www/commerce-platform/frontend/dist"

SKIP_BUILD=false
if [[ "${1:-}" == "--skip-build" ]]; then
  SKIP_BUILD=true
elif [[ $# -gt 0 ]]; then
  echo "Usage: $0 [--skip-build]" >&2
  exit 1
fi

if ! command -v rsync >/dev/null 2>&1; then
  echo "rsync not found. Install it in WSL with: sudo apt-get update && sudo apt-get install -y rsync" >&2
  exit 1
fi

if [[ "${SKIP_BUILD}" == false ]]; then
  echo "==> Building frontend"
  cd "${FRONTEND_DIR}"
  npm run build
fi

if [[ ! -f "${BUILD_DIR}/index.html" ]]; then
  echo "Build output missing: ${BUILD_DIR}/index.html" >&2
  exit 1
fi

echo "==> Deploying static files to ${DEPLOY_DIR}"
sudo mkdir -p "${DEPLOY_DIR}"
sudo rsync -a --delete "${BUILD_DIR}/" "${DEPLOY_DIR}/"
echo "==> Done"
