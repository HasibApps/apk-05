#!/usr/bin/env bash
# Verify the APK built from PDF Library v-08.zip, then stage release assets.
set -euo pipefail

OUT=dist
EXPECTED_APP_ID=com.pdflibrary
EXPECTED_VERSION=8.0.0
EXPECTED_VERSION_CODE=8
EXPECTED_CERT=${EXPECTED_CERT_SHA256:-}
die() { echo "::error title=APK verification failed::$*"; exit 1; }
warn() { echo "::warning title=$1::$2"; }

REL=$(find app/build/outputs/apk/release -maxdepth 1 -type f -name '*.apk' | sort | head -n1 || true)
DBG=$(find app/build/outputs/apk/debug -maxdepth 1 -type f -name '*.apk' | sort | head -n1 || true)
[ -n "$REL" ] || die "release APK was not produced"
[ -n "$DBG" ] || die "debug APK was not produced"
case "$REL" in *-unsigned.apk) die "release APK is unsigned";; esac

SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
APKSIGNER=$(find "$SDK/build-tools" -mindepth 2 -maxdepth 2 -type f -name apksigner 2>/dev/null | sort -V | tail -n1 || true)
AAPT2=$(find "$SDK/build-tools" -mindepth 2 -maxdepth 2 -type f -name aapt2 2>/dev/null | sort -V | tail -n1 || true)
[ -x "$APKSIGNER" ] || die "apksigner is missing from the Android SDK"
[ -x "$AAPT2" ] || die "aapt2 is missing from the Android SDK"

SIGNER=$("$APKSIGNER" verify --verbose --print-certs "$REL" 2>&1) || die "apksigner rejected the release APK: $SIGNER"
printf '%s\n' "$SIGNER"
CERT=$(awk -F': ' '/ certificate SHA-256 digest: / { print tolower($NF); exit }' <<<"$SIGNER")
[[ "$CERT" =~ ^[0-9a-f]{64}$ ]] || die "could not read signing certificate fingerprint"
[ -n "$EXPECTED_CERT" ] || die "expected release certificate fingerprint is not configured"
[ "${CERT,,}" = "${EXPECTED_CERT,,}" ] || die "release certificate does not match the configured PDF Library signing certificate"

BADGING=$("$AAPT2" dump badging "$REL")
attr() { sed -n "/^package:/{s/.*[[:space:]]$1='\\([^']*\\)'.*/\\1/p;q;}" <<<"$BADGING"; }
sdk_attr() { sed -n -E "/^($1):/{s/^[^']*'([^']*)'.*/\\1/p;q;}" <<<"$BADGING"; }
APP_ID=$(attr name)
VERSION_NAME=$(attr versionName)
VERSION_CODE=$(attr versionCode)
MIN_SDK=$(sdk_attr 'sdkVersion|minSdkVersion')
TARGET_SDK=$(sdk_attr targetSdkVersion)
[ "$APP_ID" = "$EXPECTED_APP_ID" ] || die "expected package $EXPECTED_APP_ID but APK contains $APP_ID"
[ "$VERSION_NAME" = "$EXPECTED_VERSION" ] || die "expected version $EXPECTED_VERSION but APK contains $VERSION_NAME"
[ "$VERSION_CODE" = "$EXPECTED_VERSION_CODE" ] || die "expected versionCode $EXPECTED_VERSION_CODE but APK contains $VERSION_CODE"

TAG="v$VERSION_NAME"
REL_NAME="PDFLibrary-$TAG-release.apk"
DBG_NAME="PDFLibrary-$TAG-debug.apk"
mkdir -p "$OUT"
cp "$REL" "$OUT/$REL_NAME"
cp "$DBG" "$OUT/$DBG_NAME"
cp "$REL" "$OUT/PDFLibrary-release.apk"
cp "$DBG" "$OUT/PDFLibrary-debug.apk"
SHA256=$(sha256sum "$OUT/$REL_NAME" | cut -d' ' -f1)
SIZE=$(awk -v b="$(stat -c %s "$OUT/$REL_NAME")" 'BEGIN { printf "%.2f MB", b / 1048576 }')
DBG_SIZE=$(awk -v b="$(stat -c %s "$OUT/$DBG_NAME")" 'BEGIN { printf "%.2f MB", b / 1048576 }')
BYTES=$(stat -c %s "$OUT/$REL_NAME")
UPDATE=key-changed
PREV_CODE=""
[[ "$EXPECTED_CERT" =~ ^[0-9a-fA-F]{64}$ ]] || die "Set repository variable PDF_LIBRARY_CERT_SHA256 to the new PDF Library signing certificate SHA-256"
[ "${CERT,,}" = "${EXPECTED_CERT,,}" ] || die "release certificate does not match PDF_LIBRARY_CERT_SHA256"
UPDATE_TEXT="⚠️ v8.0.0 uses the newly configured PDF Library signing key. A v7.0.0 install signed with its old key cannot be updated in place; uninstall/reinstall may be required."

cat > "$OUT/apk-info.env" <<INFO
TAG=$TAG
VERSION_NAME=$VERSION_NAME
VERSION_CODE=$VERSION_CODE
APP_ID=$APP_ID
MIN_SDK=$MIN_SDK
TARGET_SDK=$TARGET_SDK
REL_NAME=$REL_NAME
DBG_NAME=$DBG_NAME
SIZE=$SIZE
DBG_SIZE=$DBG_SIZE
BYTES=$BYTES
SHA256=$SHA256
CERT=$CERT
UPDATE=$UPDATE
PREV_CODE=$PREV_CODE
INFO
if [ -n "${GITHUB_OUTPUT:-}" ]; then
  {
    echo "tag=$TAG"
    echo "version_name=$VERSION_NAME"
    echo "version_code=$VERSION_CODE"
    echo "sha256=$SHA256"
    echo "update=$UPDATE"
  } >> "$GITHUB_OUTPUT"
fi
{
  echo "### 📦 PDF Library $TAG"
  echo
  echo "| তথ্য | মান |"
  echo "| --- | --- |"
  echo "| Version | $VERSION_NAME (versionCode $VERSION_CODE) |"
  echo "| Package | \`$APP_ID\` |"
  echo "| APK | $REL_NAME · $SIZE ($BYTES bytes) |"
  echo "| SHA-256 | \`$SHA256\` |"
  echo "| Signing cert SHA-256 | \`$CERT\` |"
  echo "| Update compatibility | $UPDATE_TEXT |"
} >> "${GITHUB_STEP_SUMMARY:-/dev/stdout}"
echo "::notice title=PDF Library $TAG::$REL_NAME · $SIZE · sha256 $SHA256 · certificate $CERT · update=$UPDATE"
