#!/bin/bash
# Throwaway dev keys and a signed package. Secrets stay in .nsh-cache and are not committed.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
CACHE="$ROOT/.nsh-cache/v0.8.1"
NSH="$CACHE/nsh/bin/nsh"
KEYS="$CACHE/keys"
mkdir -p "$KEYS"

if [[ ! -f "$KEYS/root.secret" ]]; then
  "$NSH" keygen "$KEYS/root"
fi
if [[ ! -f "$KEYS/release.secret" ]]; then
  "$NSH" keygen "$KEYS/release"
fi
if [[ ! -f "$KEYS/release.cert" ]]; then
  "$NSH" certify \
    --root "$KEYS/root.secret" \
    --key "$KEYS/release.pub" \
    --apps com.yiner.videodownloader \
    --out "$KEYS/release.cert"
fi

"$NSH" publish "$ROOT/ui/App.tsx" \
  --key "$KEYS/release.secret" \
  --cert "$KEYS/release.cert" \
  --source-map none \
  --out "$CACHE/spike.nshpkg"

"$NSH" verify "$CACHE/spike.nshpkg" --root "$KEYS/root.pub"
