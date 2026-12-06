#!/bin/bash
# Download the NSH 0.8.1 CLI and Android embed libraries and check their sha256.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
CACHE="$ROOT/.nsh-cache/v0.8.1"
mkdir -p "$CACHE"

fetch() {
  local url="$1"
  local name="$2"
  local sha="$3"
  local dest="$CACHE/$name"
  if [[ -f "$dest" ]] && echo "$sha  $dest" | sha256sum -c - >/dev/null; then
    return
  fi
  echo "downloading $name"
  curl -fL --retry 3 --retry-delay 2 -o "$dest.partial" "$url"
  echo "$sha  $dest.partial" | sha256sum -c -
  mv "$dest.partial" "$dest"
}

fetch \
  "https://github.com/longbridge/nsh/releases/download/v0.8.1/nsh-linux-x86_64.tar.gz" \
  "nsh-linux-x86_64.tar.gz" \
  "3c75ac3c33a3e1b589a920e7c13899b412e403387e4882f9ebca5d73a144b076"

fetch \
  "https://github.com/longbridge/nsh/releases/download/v0.8.1/nsh-embed-android.zip" \
  "nsh-embed-android.zip" \
  "f507c3695f00cbfbdecf0341a8e6212648d0097722378b37841d59dfcf40e93e"

if [[ ! -x "$CACHE/nsh/bin/nsh" ]]; then
  tar -xzf "$CACHE/nsh-linux-x86_64.tar.gz" -C "$CACHE"
fi
chmod +x "$CACHE/nsh/bin/nsh"

if [[ ! -f "$CACHE/embed/nsh.aar" || ! -f "$CACHE/embed/nsh-dev.aar" ]]; then
  rm -rf "$CACHE/embed-src"
  unzip -q -o "$CACHE/nsh-embed-android.zip" -d "$CACHE/embed-src"
  mkdir -p "$CACHE/embed"
  cp "$CACHE/embed-src/nsh-embed-android/nsh.aar" "$CACHE/embed-src/nsh-embed-android/nsh-dev.aar" "$CACHE/embed/"
fi

"$CACHE/nsh/bin/nsh" --version
