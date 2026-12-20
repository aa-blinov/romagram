#!/usr/bin/env bash
# Serve the bilingual landing page locally on http://127.0.0.1:8000.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
PORT="${1:-8000}"
exec python3 -m http.server "$PORT" --bind 127.0.0.1 --directory "$ROOT/site"
