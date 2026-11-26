# Hash policy on vault.py (own code, written before the tool)

1. Create the concepts files (the location label needs the absolute path of vault.py):

       python3 make_concepts.py "$(pwd)/vault.py"
       python3 make_concepts.py "$(pwd)/vault.py" --kdf

2. Run each:

       <this folder> --concepts-yaml concepts_A.yaml     --policy-file pc-hash-master.json --verbose --trace
       <this folder> --concepts-yaml concepts_B_kdf.yaml --policy-file pc-hash-master.json --verbose --trace

   First check that the summary lists MasterPassword (if not: the location label did not attach;
   look for a WARN "Found N nodes for location ...").

Sinks (file.write): line 26 (salt), 59 (vault), 80 (master hash).

| Sink | Expected (A) | Expected (B, kdf counts as hash) |
|------|--------------|----------------------------------|
| 80  master password -> hash_password -> hashlib.sha256 -> write | SATISFIED (hash inside a helper) | SATISFIED |
| 26  salt | NOT_APPLICABLE | NOT_APPLICABLE |
| 59  vault: key derived from the master password encrypts the vault | NOT_APPLICABLE if the data flow does not go from `fernet` (the object) into `fernet.encrypt(...)`; otherwise VIOLATED | SATISFIED if it flows, else NOT_APPLICABLE |

Not checkable: line 67 uses plain SHA-256 without salt. The policy only asks for a hash;
how good the hash is is not part of the check.
