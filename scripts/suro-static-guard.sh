#!/usr/bin/env bash
set -euo pipefail

echo "Running Suro Static Guard..."
FAIL=0

# --- Check 1: Duplicate Kotlin top-level class/object/interface across main vs flavors ---
TMP_DECLS="$(mktemp)"
trap 'rm -f "$TMP_DECLS"' EXIT

if [ -d "androidApp/src" ]; then
  while IFS= read -r -d '' file; do
    # Extract source set name (e.g., main, fossBeta, release)
    srcset="$(echo "$file" | sed -E 's|^androidApp/src/([^/]+)/.*|\1|')"
    # Skip test source sets
    case "$srcset" in *Test*|*test*) continue ;; esac

    awk -v srcset="$srcset" -v file="$file" '
      /^package[[:space:]]+/ {
        pkg = $2; gsub(/;/, "", pkg); next
      }
      /^(public |internal |abstract |open |final |data |sealed |enum |value |annotation )*(class|object|interface)[[:space:]]+[A-Za-z_][A-Za-z0-9_]*/ {
        line = $0
        sub(/^(public |internal |abstract |open |final |data |sealed |enum |value |annotation )*(class|object|interface)[[:space:]]+/, "", line)
        sub(/[^A-Za-z0-9_].*/, "", line)
        if (line != "") {
          fqn = (pkg != "" ? pkg "." line : line)
          print fqn "\t" srcset "\t" file
        }
      }
    ' "$file" >> "$TMP_DECLS"
  done < <(find androidApp/src -type f -name "*.kt" -print0)

  # Detect: (a) duplicate within same srcset, or (b) same FQN in main AND a flavor/buildType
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
while IFS= read -r file; do
  if ! grep -qE '^import[[:space:]]+androidx\.compose\.runtime\.(collectAsState|\*)' "$file"; then
    echo "ERROR [Missing Import]: '.collectAsState(' used without import in $file"
    FAIL=1
  fi
done < <(grep -rl --include="*.kt" '\.collectAsState(' androidApp/src shared/src 2>/dev/null || true)

if [ "$FAIL" -ne 0 ]; then
  echo "Suro Static Guard FAILED — fix the above before pushing/building."
  exit 1
fi

echo "Suro Static Guard PASSED (0 duplicate stubs, 0 missing collectAsState imports)."
