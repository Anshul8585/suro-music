#!/usr/bin/env bash
set -euo pipefail

echo "Running Suro Static Guard..."
FAIL=0

TMP_DECLS="$(mktemp)"
TMP_FILES="$(mktemp)"
TMP_IMPORTS="$(mktemp)"
TMP_DEL_FILES="$(mktemp)"
TMP_DEL_FQNS="$(mktemp)"
trap 'rm -f "$TMP_DECLS" "$TMP_FILES" "$TMP_IMPORTS" "$TMP_DEL_FILES" "$TMP_DEL_FQNS"' EXIT

extract_fqns() {
  awk '
    /^package[[:space:]]+/ { pkg = $2; gsub(/;/, "", pkg); next }
    /^(public |internal |abstract |open |final |data |sealed |enum |value |annotation )*(class|object|interface)[[:space:]]+[A-Za-z_][A-Za-z0-9_]*/ {
      line = $0
      sub(/^(public |internal |abstract |open |final |data |sealed |enum |value |annotation )*(class|object|interface)[[:space:]]+/, "", line)
      sub(/[^A-Za-z0-9_].*/, "", line)
      if (line != "" && pkg != "") print pkg "." line
    }
  '
}

# --- Check 1: Duplicate Kotlin top-level class/object/interface across main vs flavors ---
if [ -d "androidApp/src" ]; then
  find androidApp/src -type f -name "*.kt" > "$TMP_FILES"
  while IFS= read -r file; do
    [ -z "$file" ] && continue
    srcset="$(echo "$file" | sed -E 's|^androidApp/src/([^/]+)/.*|\1|')"
    case "$srcset" in *Test*|*test*) continue ;; esac
    extract_fqns < "$file" | awk -v ss="$srcset" -v f="$file" '{ print $1 "\t" ss "\t" f }' >> "$TMP_DECLS"
  done < "$TMP_FILES"

  awk -F'\t' '
    {
      fqn=$1; ss=$2; f=$3
      key = fqn SUBSEP ss
      if (key in seen_ss) {
        printf "ERROR [Duplicate in %s]: %s\n  - %s\n  - %s\n", ss, fqn, seen_ss[key], f
        err=1
      } else {
        seen_ss[key] = f
      }
      if (ss == "main") {
        in_main[fqn] = f
      } else {
        in_other[fqn] = (fqn in in_other ? in_other[fqn] ", " ss "(" f ")" : ss "(" f ")")
      }
    }
    END {
      for (fqn in in_main) {
        if (fqn in in_other) {
          printf "ERROR [Main vs Flavor Clash]: %s\n  - main: %s\n  - flavor: %s\n", fqn, in_main[fqn], in_other[fqn]
          err=1
        }
      }
      exit err
    }
  ' "$TMP_DECLS" || FAIL=1
fi

# --- Check 2: Missing collectAsState import ---
grep -rl --include="*.kt" '\.collectAsState(' androidApp/src shared/src > "$TMP_IMPORTS" 2>/dev/null || true
while IFS= read -r file; do
  [ -z "$file" ] && continue
  if ! grep -qE '^import[[:space:]]+androidx\.compose\.runtime\.(collectAsState|\*)' "$file"; then
    echo "ERROR [Missing Import]: '.collectAsState(' used without import in $file"
    FAIL=1
  fi
done < "$TMP_IMPORTS"

# --- Check 3: Dangling Imports from Deleted Kotlin Files ---
BASE_REF="${1:-HEAD~1}"
if git rev-parse --verify "$BASE_REF" >/dev/null 2>&1; then
  git diff --name-only --diff-filter=D "$BASE_REF" HEAD -- '*.kt' > "$TMP_DEL_FILES" 2>/dev/null || true
  while IFS= read -r del_file; do
    [ -z "$del_file" ] && continue
    git show "$BASE_REF:$del_file" 2>/dev/null | extract_fqns > "$TMP_DEL_FQNS" || true
    while IFS= read -r fqn; do
      [ -z "$fqn" ] && continue
      if awk -F'\t' -v t="$fqn" '$1 == t { found=1; exit } END { exit !found }' "$TMP_DECLS"; then
        continue
      fi
      esc_fqn="$(printf '%s' "$fqn" | sed 's/\./\\./g')"
      if grep -rnE "^import[[:space:]]+${esc_fqn}([[:space:]]|$)" androidApp/src shared/src 2>/dev/null; then
        echo "ERROR [Dangling Import]: '$fqn' was deleted in '$del_file' but is still imported above!"
        FAIL=1
      fi
    done < "$TMP_DEL_FQNS"
  done < "$TMP_DEL_FILES"
fi

# --- Check 4: Secret, Token & Hardcoded Phone UPI Leak Scanner ---
if grep -rnE --include="*.kt" --include="*.kts" --include="*.xml" --include="*.json" \
  '(ghp_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,}|-----BEGIN (RSA |EC )?PRIVATE KEY-----|\b[6-9][0-9]{9}@[a-zA-Z]{2,}\b)' \
  androidApp/src shared/src 2>/dev/null; then
  echo "ERROR [Security Leak]: Secret token, private key, or raw phone UPI ID detected above!"
  FAIL=1
fi

# --- Check 5: Android 14/15 Background Media Playback Manifest Guard ---
MANIFEST="androidApp/src/main/AndroidManifest.xml"
if [ -f "$MANIFEST" ]; then
  if ! grep -q "FOREGROUND_SERVICE_MEDIA_PLAYBACK" "$MANIFEST"; then
    echo "ERROR [Manifest Guard]: FOREGROUND_SERVICE_MEDIA_PLAYBACK missing in $MANIFEST!"
    FAIL=1
  fi
fi

if [ "$FAIL" -ne 0 ]; then
  echo "Suro Static Guard FAILED — fix the above before pushing/building."
  exit 1
fi

echo "Suro Static Guard PASSED (stubs, imports, deletions, secrets & manifest all clean)."
