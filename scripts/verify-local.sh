#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

echo "==> Backend tests"
cd "$ROOT/backend"
./mvnw -B test

echo "==> Frontend install + build + unit tests"
cd "$ROOT/frontend"
npm ci
npm run build
npm run test:unit

echo "==> All checks passed"
echo "Smoke tests require MySQL + backend :8081 + frontend :5173:"
echo "  cd frontend && npm run smoke:m1 && npm run smoke:m2 && npm run smoke:m3"
