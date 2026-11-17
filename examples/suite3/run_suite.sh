#!/usr/bin/env bash
# Runs every case in manifest.tsv through the tool and compares the policy verdict with the expectation.
#
#   THESIS_DIR   folder that contains gradlew          (default: ~/Desktop/thesis)
#   POLICY_DIR   folder with the policy JSON files     (default: ~/Desktop/analysis/policies)
#
# Usage:  bash run_suite.sh                      all groups
#         bash run_suite.sh policies loops-guard only these groups
# Groups: policies, loops-following, loops-guard, loops-dataflow, inverse-ops, guard-effect, decorators
# Paths must not contain spaces (Gradle splits --args on spaces).
# Full output of every run goes to results/, one line per case to results/summary.csv.

THESIS_DIR="${THESIS_DIR:-$HOME/Desktop/thesis}"
POLICY_DIR="${POLICY_DIR:-$HOME/Desktop/analysis/policies}"
HERE="$(cd "$(dirname "$0")" && pwd)"
mkdir -p "$HERE/results"
SUMMARY="$HERE/results/summary.csv"
echo "group,case,policy,expected,got,status" > "$SUMMARY"

while IFS=$'\t' read -r group case_name concepts policy expected note <&3; do
  [ "$group" = "group" ] && continue
  if [ $# -gt 0 ] && [[ ! " $* " =~ " $group " ]]; then continue; fi

  out=$(cd "$THESIS_DIR" && ./gradlew run -q --args="$HERE/cases/$case_name --concepts-yaml=$HERE/concepts/$concepts --policy-file=$POLICY_DIR/$policy" 2>&1 < /dev/null)
  printf '%s\n' "$out" > "$HERE/results/${case_name}__${policy%.json}.txt"
  got=$(printf '%s\n' "$out" | grep -o 'POLICY VERDICT: [A-Z_]*' | tail -1 | sed 's/POLICY VERDICT: //')
  [ -z "$got" ] && got="NO_VERDICT"

  if [ "$note" = "KNOWN_GAP" ]; then
    if [ "$got" = "$expected" ]; then status="gap-fixed"; else status="known-gap"; fi
  else
    if [ "$got" = "$expected" ]; then status="ok"; else status="MISMATCH"; fi
  fi
  printf '%-10s %-16s %-34s expected %-10s got %-12s\n' "$status" "$group" "$case_name" "$expected" "$got"
  echo "$group,$case_name,${policy%.json},$expected,$got,$status" >> "$SUMMARY"
done 3< "$HERE/manifest.tsv"

echo
echo "per group (ok / known-gap / gap-fixed / MISMATCH):"
awk -F, 'NR>1 { n[$1]++; s[$1","$6]++ }
  END { for (g in n) printf "  %-16s %3d cases: %d ok, %d known-gap, %d gap-fixed, %d MISMATCH\n", g, n[g], s[g",ok"], s[g",known-gap"], s[g",gap-fixed"], s[g",MISMATCH"] }' "$SUMMARY" | sort
total=$(awk -F, 'NR>1' "$SUMMARY" | wc -l | tr -d ' ')
bad=$(awk -F, 'NR>1 && $6=="MISMATCH"' "$SUMMARY" | wc -l | tr -d ' ')
echo "total: $total cases, $bad mismatches (details in $HERE/results/)"
[ "$bad" -eq 0 ]
