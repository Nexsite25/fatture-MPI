#!/usr/bin/env bash
set -euo pipefail
ROOT="$(CDPATH= cd -- "$(dirname "$0")/.." && pwd)"
export JAVA_HOME="${JAVA_HOME:-$(echo "$ROOT"/.tools/jdk-25*)}"
export PATH="$JAVA_HOME/bin:${PATH:-}"
exec python3 "$ROOT/scripts/build-linux-packages.py"
