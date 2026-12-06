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
# 每次按当前名单重写证书。NshTrust 核对的是包里的应用编号（nsh.json 的 id），
# 不是 Android 的 applicationId。两个都写上，正式包和 debug 的 .nsh 包都能签。
"$NSH" certify \
  --root "$KEYS/root.secret" \
  --key "$KEYS/release.pub" \
  --apps com.yiner.videodownloader \
  --apps com.yiner.videodownloader.nsh \
  --out "$KEYS/release.cert"

"$NSH" publish "$ROOT/ui/App.tsx" \
  --key "$KEYS/release.secret" \
  --cert "$KEYS/release.cert" \
  --source-map none \
  --out "$CACHE/spike.nshpkg"

"$NSH" verify "$CACHE/spike.nshpkg" --root "$KEYS/root.pub"
