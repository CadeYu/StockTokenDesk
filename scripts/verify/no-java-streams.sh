#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
PATTERN='\.stream\(\)|\.parallelStream\(\)|java\.util\.stream|Collectors\.|IntStream|Stream<'
TARGETS=("$ROOT/backend/src/main/java" "$ROOT/backend/src/test/java")

if rg -n "$PATTERN" "${TARGETS[@]}"; then
    echo "Java stream syntax is not allowed in backend sources or tests." >&2
    exit 1
fi

echo "No Java stream syntax found in backend sources or tests."
