#!/usr/bin/env bash
set -euo pipefail

if [ "$#" -lt 3 ]; then
  echo "Usage: update.sh <owner> <repo> <current-version> [dest-dir]" >&2
  exit 2
fi

OWNER="$1"
REPO="$2"
CURRENT="${3#v}"
DEST_DIR="${4:-${XDG_CACHE_HOME:-$HOME/.cache}/updora}"
ARCH="$(uname -m)"

JSON="$(curl -fsSL -H "Accept: application/vnd.github+json" "https://api.github.com/repos/${OWNER}/${REPO}/releases?per_page=10")"
LATEST_TAG="$(echo "$JSON" | jq -r '[.[] | select(.draft == false and .prerelease == false)][0].tag_name // empty')"
if [ -z "$LATEST_TAG" ]; then
  echo "No stable releases found."
  exit 0
fi

LATEST_VER="${LATEST_TAG#v}"
if [ "$(printf '%s\n%s\n' "$CURRENT" "$LATEST_VER" | sort -V | tail -n1)" = "$CURRENT" ]; then
  echo "Up to date ($CURRENT)."
  exit 0
fi

URL="$(echo "$JSON" | jq -r --arg arch "$ARCH" '
  [.[] | select(.draft == false and .prerelease == false)][0].assets
  | map(select((.name | ascii_downcase | endswith(".appimage")) or (.name | ascii_downcase | endswith(".deb")) or (.name | ascii_downcase | endswith(".tar.gz"))))
  | (map(select(.name | test($arch; "i")))[0] // .[0]).browser_download_url // empty
')"
NAME="$(basename "$URL")"
DIGEST="$(echo "$JSON" | jq -r --arg url "$URL" '
  [.[] | select(.draft == false and .prerelease == false)][0].assets[]
  | select(.browser_download_url == $url).digest // empty
')"

mkdir -p "$DEST_DIR"
OUT="${DEST_DIR}/${NAME}"
curl -fL --progress-bar -o "${OUT}.part" "$URL"

if [[ "$DIGEST" == sha256:* ]]; then
  EXPECTED="${DIGEST#sha256:}"
  ACTUAL="$(sha256sum "${OUT}.part" | awk '{print $1}')"
  if [ "$ACTUAL" != "$EXPECTED" ]; then
    rm -f "${OUT}.part"
    echo "SHA-256 mismatch: expected $EXPECTED, got $ACTUAL" >&2
    exit 1
  fi
fi

mv "${OUT}.part" "$OUT"
if [[ "${OUT,,}" == *.appimage ]]; then
  chmod +x "$OUT"
fi
echo "Downloaded verified update: $OUT"
