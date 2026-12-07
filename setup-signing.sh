#!/usr/bin/env bash
# Jalankan SEKALI (Termux, gh sudah login ke akun pemilik repo):
#   bash setup-signing.sh nama-user/nama-repo
# Membuat keystore baru di folder rumah (BUKAN di repo), lalu mengisi GitHub Secrets.
# SIMPAN file ~/rpgm-player-release.jks baik-baik: kalau hilang, update APK harus uninstall dulu.
set -euo pipefail
REPO="${1:?pakai: bash setup-signing.sh nama-user/nama-repo}"
KS="$HOME/rpgm-player-release.jks"
ALIAS="rpgmplayer"
PASS="$(head -c 24 /dev/urandom | base64 | tr -dc 'A-Za-z0-9' | head -c 20)"

if [ -f "$KS" ]; then
  echo "Keystore sudah ada di $KS. Hapus dulu kalau mau bikin baru." >&2
  exit 1
fi
keytool -genkeypair -keystore "$KS" -storetype JKS -storepass "$PASS" -keypass "$PASS" \
  -alias "$ALIAS" -keyalg RSA -keysize 2048 -validity 36500 -dname "CN=RPGM Player"

base64 -w0 "$KS" | gh secret set KEYSTORE_B64 --repo "$REPO"
printf '%s' "$PASS"  | gh secret set KEYSTORE_PASSWORD --repo "$REPO"
printf '%s' "$PASS"  | gh secret set KEY_PASSWORD --repo "$REPO"
printf '%s' "$ALIAS" | gh secret set KEY_ALIAS --repo "$REPO"

echo "Selesai. Secrets terisi di $REPO."
echo "CADANGKAN: $KS  dan password: $PASS"
