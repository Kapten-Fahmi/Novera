#!/usr/bin/env bash
# Rakit `app/src/main/res/raw/novera_splash.mp4` untuk build.
#
# Urutan sumber — yang pertama lolos verifikasi sha256 dipakai:
#   1. Part base64 di repo: tools/splash_video/part_*.b64 (bila sudah di-push agen lain)
#   2. URL di tools/splash_video/SOURCE_URLS (diurutkan dari atas):
#      - Aset release GitHub (permanen setelah v0.9.5 terbit)
#      - Host sementara (tmpfiles.org, berlaku +-60 menit) — link direct-nya
#        memuat token waktu, jadi di-resolve otomatis dari halaman /dl/ dulu.
#
# Integritas: sha256 wajib cocok. Build gagal keras bila tidak, agar APK tidak
# pernah berisi video splash yang rusak.
set -euo pipefail
cd "$(dirname "$0")/.."

EXPECTED_SHA256="711c2be5e56a05a95d5d6e34b7f6d74339efaaf2f5f014348af6141e21bd09bb"
OUT="app/src/main/res/raw/novera_splash.mp4"
URLS="tools/splash_video/SOURCE_URLS"

verify() {
  local f="$1"
  local actual
  actual=$(sha256sum "$f" | awk '{print $1}')
  if [ "$actual" = "$EXPECTED_SHA256" ]; then
    echo "OK: $f ($(wc -c < "$f") byte, sha256 cocok)"
    return 0
  fi
  echo "::warning::sha256 tidak cocok untuk $f: $actual (harusnya $EXPECTED_SHA256)" >&2
  return 1
}

mkdir -p "$(dirname "$OUT")"

# --- Sumber 1: part base64 di repo ---
if compgen -G "tools/splash_video/part_*.b64" > /dev/null; then
  echo "Merakit dari part base64 di repo..."
  if cat tools/splash_video/part_*.b64 | base64 -d > "$OUT" && verify "$OUT"; then
    echo "Video splash siap (dari part repo)."
    exit 0
  fi
  echo "Part repo tidak valid — lanjut ke daftar URL." >&2
fi

# --- Sumber 2: daftar URL ---
if [ ! -f "$URLS" ]; then
  echo "::error::Tidak ada part base64 dan $URLS tidak ada." >&2
  exit 1
fi

while IFS= read -r url; do
  [ -z "$url" ] && continue
  case "$url" in \#*) continue ;; esac
  echo "Mencoba URL: $url"
  if [[ "$url" == *"tmpfiles.org/dl/"* ]]; then
    # tmpfiles: halaman /dl/ memuat link direct bertoken — resolve dulu.
    page=$(curl -fsSL --max-time 30 "$url" 2>/dev/null || true)
    direct=$(printf '%s' "$page" | grep -oE 'https://tmpfiles\.org/dl/[0-9a-zA-Z.]+/[A-Za-z0-9]+/[^"< ]+' | head -1 || true)
    if [ -z "$direct" ]; then
      echo "  Link direct tmpfiles tidak ditemukan (file expired?) — lewati." >&2
      continue
    fi
    echo "  Direct: $direct"
    curl -fsSL --max-time 120 -o "$OUT" "$direct" || { echo "  Gagal unduh." >&2; continue; }
  else
    curl -fsSL --max-time 120 -o "$OUT" "$url" || { echo "  Gagal unduh." >&2; continue; }
  fi
  if verify "$OUT"; then
    echo "Video splash siap (dari URL)."
    exit 0
  fi
done < "$URLS"

echo "::error::Semua sumber video splash gagal! Tidak ada yang menghasilkan sha256 $EXPECTED_SHA256" >&2
exit 1
