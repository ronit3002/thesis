#!/usr/bin/env bash
# Two small Java programs, policy pc18 (distribute only if encrypted), labels by variable.method name.
#
#   THESIS_DIR   folder with gradlew          (default: ~/Desktop/thesis)
#   POLICY_DIR   folder with the IDS policies (default: ~/Desktop/analysis/policies)
#
# Usage: python3 make_concepts.py && bash run.sh      (no spaces in any path)
# Ground truth, decided from the code before the run:
#   enc    encrypts with Cipher before Uploader.post   -> SATISFIED
#   noenc  posts the bytes without encrypting          -> VIOLATED

THESIS_DIR="${THESIS_DIR:-$HOME/Desktop/thesis}"
POLICY_DIR="${POLICY_DIR:-$HOME/Desktop/analysis/policies}"
HERE="$(cd "$(dirname "$0")" && pwd)"
POLICY="$POLICY_DIR/pc18-odrl-restrict-artifact-state-example.json"
mkdir -p "$HERE/results"

for run in "enc|SATISFIED" "noenc|VIOLATED"; do
  IFS='|' read -r name truth <<< "$run"
  out=$(cd "$THESIS_DIR" && ./gradlew run -q --args="$HERE/examples/$name --concepts-yaml=$HERE/concepts/$name.yaml --policy-file=$POLICY --verbose --trace" 2>&1 < /dev/null)
  printf '%s\n' "$out" > "$HERE/results/$name.txt"
  got=$(printf '%s\n' "$out" | grep -o 'POLICY VERDICT: [A-Z_]*' | tail -1 | sed 's/POLICY VERDICT: //')
  printf '\n== %s\n   ground truth: %s\n   tool:         %s\n' "$name" "$truth" "${got:-NO_VERDICT}"
  printf '%s\n' "$out" | grep -E '^  (SATISFIED|VIOLATED|UNDECIDABLE|UNSUPPORTED|NOT_APPLICABLE) ' | sed 's/^/     /'
done
