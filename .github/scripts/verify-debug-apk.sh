#!/usr/bin/env bash
# Verify and stage the installable debug APK when release signing is unavailable.
set -euo pipefail
OUT=dist
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
APK=$(find app/build/outputs/apk/debug -maxdepth 1 -type f -name '*.apk' | sort | head -n1 || true)
[ -n "$APK" ] || { echo "::error::No debug APK was produced"; exit 1; }
APKSIGNER=$(find "$SDK/build-tools" -mindepth 2 -maxdepth 2 -type f -name apksigner 2>/dev/null | sort -V | tail -n1 || true)
AAPT2=$(find "$SDK/build-tools" -mindepth 2 -maxdepth 2 -type f -name aapt2 2>/dev/null | sort -V | tail -n1 || true)
[ -x "$APKSIGNER" ] || { echo "::error::apksigner is missing"; exit 1; }
[ -x "$AAPT2" ] || { echo "::error::aapt2 is missing"; exit 1; }
SIGNER=$("$APKSIGNER" verify --verbose --print-certs "$APK" 2>&1) || {
  echo "$SIGNER"
  echo "::error::The debug APK signature is invalid"
  exit 1
}
BADGING=$("$AAPT2" dump badging "$APK")
APP_ID=$(sed -n "/^package:/{s/.* name='\\([^']*\\)'.*/\\1/p;q;}" <<<"$BADGING")
VERSION=$(sed -n "/^package:/{s/.* versionName='\\([^']*\\)'.*/\\1/p;q;}" <<<"$BADGING")
CODE=$(sed -n "/^package:/{s/.* versionCode='\\([^']*\\)'.*/\\1/p;q;}" <<<"$BADGING")
[ "$APP_ID" = com.pdflibrary ] || { echo "::error::Unexpected package ID: $APP_ID"; exit 1; }
[ "$VERSION" = 8.0.0 ] || { echo "::error::Unexpected version: $VERSION"; exit 1; }
[ "$CODE" = 8 ] || { echo "::error::Unexpected versionCode: $CODE"; exit 1; }
mkdir -p "$OUT"
NAME=PDFLibrary-v8.0.0-debug.apk
cp "$APK" "$OUT/$NAME"
SHA256=$(sha256sum "$OUT/$NAME" | cut -d' ' -f1)
SIZE=$(awk -v b="$(stat -c %s "$OUT/$NAME")" 'BEGIN { printf "%.2f MB", b / 1048576 }')
CERT=$(awk -F': ' '/ certificate SHA-256 digest: / { print tolower($NF); exit }' <<<"$SIGNER")
{
  echo "### 📦 PDF Library v8.0.0 — Debug APK"
  echo
  echo "| | |"
  echo "| --- | --- |"
  echo "| Package | \`$APP_ID\` |"
  echo "| Version | $VERSION (versionCode $CODE) |"
  echo "| File | \`$NAME\` · $SIZE |"
  echo "| SHA-256 | \`$SHA256\` |"
  echo "| Debug signer SHA-256 | \`$CERT\` |"
  echo "| Notice | This is debug-signed; it is not the production Release key and will not update a Release-signed install. |"
} >> "${GITHUB_STEP_SUMMARY:-/dev/stdout}"
echo "::notice title=Debug APK ready::$NAME · $SIZE · sha256 $SHA256"
