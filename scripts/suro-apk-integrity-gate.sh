#!/usr/bin/env bash
set -euo pipefail

APK_PATH="${1:-}"
EXPECTED_VER="${2:-}"
MODE="${3:-public}" # public | beta

if [ -z "$APK_PATH" ] || [ ! -f "$APK_PATH" ]; then
  echo "ERROR [APK Gate]: APK file not found at '$APK_PATH'"
  exit 1
fi

echo "Running Suro APK Integrity Gate on $APK_PATH (mode=$MODE, expected=$EXPECTED_VER)..."

# 1. Size Guard (5 MB - 120 MB)
SIZE_BYTES="$(wc -c < "$APK_PATH" | tr -d ' ')"
SIZE_MB="$(awk -v b="$SIZE_BYTES" 'BEGIN { printf "%.2f", b / 1048576 }')"
if [ "$SIZE_BYTES" -lt 5242880 ]; then
  echo "ERROR [APK Gate]: APK too small (${SIZE_MB} MB) — likely corrupt!"
  exit 1
fi
if [ "$SIZE_BYTES" -gt 125829120 ]; then
  echo "ERROR [APK Gate]: APK size spike (${SIZE_MB} MB > 120 MB limit)!"
  exit 1
fi

# Locate Android build-tools (apksigner & aapt2)
BUILD_TOOLS_DIR=""
if [ -n "${ANDROID_HOME:-}" ] && [ -d "$ANDROID_HOME/build-tools" ]; then
  BUILD_TOOLS_DIR="$(ls -d "$ANDROID_HOME/build-tools/"* 2>/dev/null | sort -V | tail -n 1 || true)"
fi

# 2. Signature Verification
APKSIGNER="${BUILD_TOOLS_DIR:+$BUILD_TOOLS_DIR/apksigner}"
if [ -n "$APKSIGNER" ] && [ -x "$APKSIGNER" ]; then
  "$APKSIGNER" verify --verbose "$APK_PATH" >/dev/null
  echo "Signature OK (apksigner verified)."
else
  echo "WARN: apksigner not found on runner — skipping signature check."
fi

# 3. Package ID Isolation & Version Match via aapt2
AAPT2="${BUILD_TOOLS_DIR:+$BUILD_TOOLS_DIR/aapt2}"
PKG_NAME="unknown"
VER_NAME="unknown"
VER_CODE="unknown"

if [ -n "$AAPT2" ] && [ -x "$AAPT2" ]; then
  BADGING="$("$AAPT2" dump badging "$APK_PATH" | head -n 5)"
  PKG_NAME="$(echo "$BADGING" | sed -n "s/.*package: name='\([^']*\)'.*/\1/p" | head -n 1)"
  VER_CODE="$(echo "$BADGING" | sed -n "s/.*versionCode='\([^']*\)'.*/\1/p" | head -n 1)"
  VER_NAME="$(echo "$BADGING" | sed -n "s/.*versionName='\([^']*\)'.*/\1/p" | head -n 1)"

  if [ "$MODE" = "public" ] && echo "$PKG_NAME" | grep -qi "beta"; then
    echo "ERROR [Package Isolation]: Public APK has beta package ID '$PKG_NAME'!"
    exit 1
  fi
  if [ "$MODE" = "beta" ] && ! echo "$PKG_NAME" | grep -qi "beta"; then
    echo "ERROR [Package Isolation]: Beta APK missing beta package ID ('$PKG_NAME')!"
    exit 1
  fi

  CLEAN_EXP="${EXPECTED_VER#v}"
  if [ -n "$CLEAN_EXP" ] && [ -n "$VER_NAME" ] && [ "$VER_NAME" != "$CLEAN_EXP" ]; then
    echo "ERROR [Version Mismatch]: Tag='$CLEAN_EXP' but APK versionName='$VER_NAME'!"
    exit 1
  fi
  echo "Metadata OK: pkg=$PKG_NAME, versionName=$VER_NAME, versionCode=$VER_CODE"
fi

# 4. SHA-256 Checksum & GitHub Summary
SHA256="$(sha256sum "$APK_PATH" | awk '{print $1}')"
echo "SHA-256: $SHA256"

if [ -n "${GITHUB_STEP_SUMMARY:-}" ]; then
  {
    echo "### Suro APK Integrity Gate PASSED (${MODE})"
    echo "- **File:** \`$(basename "$APK_PATH")\` (${SIZE_MB} MB)"
    echo "- **Package:** \`${PKG_NAME}\`"
    echo "- **Version:** \`${VER_NAME}\` (code \`${VER_CODE}\`)"
    echo "- **SHA-256:** \`${SHA256}\`"
  } >> "$GITHUB_STEP_SUMMARY"
fi
