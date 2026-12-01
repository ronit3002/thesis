#!/bin/bash
# Re-runs the six real-world cases (original + mutations) and saves each output to results/.
# Run from the root of the thesis project:  bash run_six.sh
HERE="$(cd "$(dirname "$0")" && pwd)"
E="$HERE/examples"
OUT="$HERE/results/realworld"
cd "$HERE"
mkdir -p "$OUT"

run () {  # run <lang>/<pack> <variant> <concepts file> <policy file>
  local pack=$1 variant=$2 concepts=$3 policy=$4
  local name=$(basename "$pack")_$variant
  echo "== $name"
  ./gradlew run --args="$E/$pack/$variant --concepts-yaml=$E/$pack/$concepts --policy-file=$E/$pack/$policy --verbose --trace" \
    > "$OUT/$name.txt" 2>&1
  grep "POLICY VERDICT" "$OUT/$name.txt"
}

run java/jenkinspack    original              concepts_original.yaml              policy-encrypted-consent.json
run java/jenkinspack    mut_no_encryption     concepts_mut_no_encryption.yaml     policy-encrypted-consent.json
run java/realworldpack  original              concepts.yaml                       pc4-article-author.json
run java/realworldpack  mut_no_delete_check   concepts.yaml                       pc4-article-author.json
run java/jhipsterpack   original              concepts_original.yaml              pc-hash-password.json
run java/jhipsterpack   mut_no_hash_register  concepts_mut_no_hash_register.yaml  pc-hash-password.json
run java/mallpack       original              concepts_original.yaml              policy-hash-and-user-check.json
run java/mallpack       mut_no_authcode_check concepts_mut_no_authcode_check.yaml policy-hash-and-user-check.json
run java/mallpack       mut_no_hash_register  concepts_mut_no_hash_register.yaml  policy-hash-and-user-check.json
run python/ansiblepack  original              concepts_v2.yaml                    pc18-vault-encrypted.json
run python/ansiblepack  mut_no_encrypt_file   concepts_v2.yaml                    pc18-vault-encrypted.json
run python/passpypack   original              concepts_original.yaml              pc18-entry-encrypted.json
run python/passpypack   mut_no_encrypt        concepts_mut_no_encrypt.yaml        pc18-entry-encrypted.json
