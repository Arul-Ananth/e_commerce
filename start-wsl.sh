#!/usr/bin/env bash
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
BACKEND_DIR="${REPO_ROOT}/backend-services"
FRONTEND_DIR="${REPO_ROOT}/frontend"
SECRETS_FILE="${BACKEND_DIR}/secrets.properties"

BACKEND_ONLY=false
LOADTEST_MODE=false
FLUSH_REDIS=false

usage() {
  cat <<'EOF'
Usage: ./start-wsl.sh [options]

Starts MySQL, Redis, the Spring Boot backend (:8080), and the React frontend (:5173) in WSL.

Options:
  --backend-only   Start MySQL, Redis, and the Spring Boot backend only (skip frontend)
  --loadtest       Enable the local load-test payment gateway for this session
  --flush-redis    Run 'redis-cli flushall' before starting the backend
  -h, --help       Show this help message
EOF
}

while [[ $# -gt 0 ]]; do
  case "$1" in
    --backend-only) BACKEND_ONLY=true; shift ;;
    --loadtest)     LOADTEST_MODE=true; shift ;;
    --flush-redis)  FLUSH_REDIS=true; shift ;;
    -h|--help)      usage; exit 0 ;;
    *)
      echo "Unknown option: $1" >&2
      usage
      exit 1
      ;;
  esac
done

require_cmd() {
  if ! command -v "$1" >/dev/null 2>&1; then
    echo "ERROR: '$1' is not installed or not on PATH in WSL." >&2
    exit 1
  fi
}

echo "==> Checking toolchain"
require_cmd java
require_cmd mvn
require_cmd curl
if [[ "${BACKEND_ONLY}" == false ]]; then
  require_cmd npm
fi

if [[ ! -f "${SECRETS_FILE}" ]]; then
  echo "ERROR: Missing ${SECRETS_FILE}" >&2
  echo "Copy backend-services/secrets.properties.example to backend-services/secrets.properties and configure APP_JWT_SECRET and DB credentials." >&2
  exit 1
fi

is_port_open() {
  local host="$1"
  local port="$2"
  (echo >/dev/tcp/"${host}"/"${port}") >/dev/null 2>&1
}

echo "==> Checking MySQL (127.0.0.1:3306)"
if ! is_port_open 127.0.0.1 3306; then
  echo "    MySQL not listening on 127.0.0.1:3306; attempting 'sudo service mysql start'..."
  if command -v service >/dev/null 2>&1; then
    sudo service mysql start || true
  fi
  for _ in $(seq 1 15); do
    if is_port_open 127.0.0.1 3306; then
      break
    fi
    sleep 1
  done
fi

if is_port_open 127.0.0.1 3306; then
  echo "    MySQL is reachable on 127.0.0.1:3306"
else
  echo "ERROR: MySQL is still not reachable on 127.0.0.1:3306. Start MySQL and retry." >&2
  exit 1
fi

echo "==> Checking Redis (127.0.0.1:6379)"
if command -v redis-cli >/dev/null 2>&1; then
  if ! redis-cli ping >/dev/null 2>&1; then
    echo "    Redis not responding; attempting 'sudo service redis-server start'..."
    if command -v service >/dev/null 2>&1; then
      sudo service redis-server start || true
    fi
    sleep 1
  fi

  if redis-cli ping >/dev/null 2>&1; then
    echo "    Redis is UP (PONG)"
    if [[ "${FLUSH_REDIS}" == true ]]; then
      echo "    Flushing local Redis cache..."
      redis-cli flushall >/dev/null
    fi
  else
    echo "    WARNING: Redis is not reachable. Backend will run using MySQL only."
  fi
else
  if is_port_open 127.0.0.1 6379; then
    echo "    Redis port 6379 is open (redis-cli not installed)"
  else
    echo "    WARNING: redis-cli not found and port 6379 is closed. Backend will run using MySQL only."
  fi
fi

if [[ "${LOADTEST_MODE}" == true ]]; then
  echo "==> Load-test payment gateway enabled for this session"
  export APP_PAYMENT_GATEWAY=loadtest
  export APP_LOADTEST_PAYMENT_ENABLED=true
  export APP_LOADTEST_PAYMENT_WEBHOOK_SECRET="${APP_LOADTEST_PAYMENT_WEBHOOK_SECRET:-loadtest-secret}"
fi

BACKEND_PID=""
FRONTEND_PID=""

cleanup() {
  echo ""
  echo "==> Shutting down..."
  if [[ -n "${FRONTEND_PID}" ]] && kill -0 "${FRONTEND_PID}" >/dev/null 2>&1; then
    kill "${FRONTEND_PID}" >/dev/null 2>&1 || true
  fi
  if [[ -n "${BACKEND_PID}" ]] && kill -0 "${BACKEND_PID}" >/dev/null 2>&1; then
    kill "${BACKEND_PID}" >/dev/null 2>&1 || true
  fi
  wait >/dev/null 2>&1 || true
}
trap cleanup INT TERM EXIT

echo "==> Starting Spring Boot backend (http://localhost:8080)"
(
  cd "${BACKEND_DIR}"
  exec mvn spring-boot:run
) &
BACKEND_PID=$!

BACKEND_START_TIMEOUT="${BACKEND_START_TIMEOUT:-240}"
echo "==> Waiting for backend health check (http://localhost:8080/actuator/health, timeout ${BACKEND_START_TIMEOUT}s)..."
BACKEND_READY=false
for _ in $(seq 1 "${BACKEND_START_TIMEOUT}"); do
  if ! kill -0 "${BACKEND_PID}" >/dev/null 2>&1; then
    echo "ERROR: Backend process exited before becoming healthy." >&2
    exit 1
  fi
  if curl -fsS http://localhost:8080/actuator/health >/dev/null 2>&1; then
    BACKEND_READY=true
    break
  fi
  sleep 1
done

if [[ "${BACKEND_READY}" != true ]]; then
  echo "ERROR: Backend did not respond on /actuator/health within ${BACKEND_START_TIMEOUT} seconds." >&2
  exit 1
fi

echo "==> Backend is UP at http://localhost:8080"

if [[ "${BACKEND_ONLY}" == true ]]; then
  echo "==> Running in --backend-only mode. Press Ctrl+C to stop."
  wait "${BACKEND_PID}"
  exit 0
fi

echo "==> Starting React frontend (http://localhost:5173)"
(
  cd "${FRONTEND_DIR}"
  ARCH="$(uname -m)"
  ROLLUP_PKG=""
  if [[ "${ARCH}" == "x86_64" ]]; then
    ROLLUP_PKG="node_modules/@rollup/rollup-linux-x64-gnu"
  elif [[ "${ARCH}" == "aarch64" || "${ARCH}" == "arm64" ]]; then
    ROLLUP_PKG="node_modules/@rollup/rollup-linux-arm64-gnu"
  fi
  if [[ ! -d node_modules || ( -n "${ROLLUP_PKG}" && ! -d "${ROLLUP_PKG}" ) ]]; then
    echo "    Installing Linux frontend dependencies (npm ci)..."
    rm -rf node_modules
    npm ci
  fi
  exec npm start
) &
FRONTEND_PID=$!

echo "==> Stack running:"
echo "    Backend:  http://localhost:8080"
echo "    Frontend: http://localhost:5173"
echo "    Press Ctrl+C to stop both services."

wait "${BACKEND_PID}" "${FRONTEND_PID}"
