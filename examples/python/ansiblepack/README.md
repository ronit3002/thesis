# Ansible Vault (ansible/ansible, lib/ansible/parsing/vault/__init__.py, saved as vault.py), commit f0d3af9 (2026-11-19)

VaultEditor reads files (read_data), encrypts or decrypts them (VaultLib.encrypt / decrypt) and
writes them back (write_data). The policy: vault content may only be stored encrypted.

original/             vault.py, unmodified
mut_no_encrypt_file/  same, encrypt_file (line 886) writes the plaintext (MUTATION; line numbers unchanged)

Policy: pc18-vault-encrypted.json (adapted pc18, artifact_state encrypted) -> preceding_op Encrypt before Store

Labels (concepts.yaml, one file for both folders):
- Receive (asset vault-content): self.read_data
- Encrypt: self.vault.encrypt, new_vault.encrypt
- Store:   self.write_data

## Expected

| Sink | Method | What is written | original | mutation |
|------|--------|-----------------|----------|----------|
| 829 | _edit_file_helper | the decrypted content, into a temp file for the editor | VIOLATED | VIOLATED |
| 854 | _edit_file_helper | the edited content, encrypted | SATISFIED | SATISFIED |
| 887 | encrypt_file | the file, encrypted | SATISFIED | VIOLATED |
| 900 | decrypt_file | the decrypted content (the purpose of `ansible-vault decrypt`) | VIOLATED | VIOLATED |
| 986 | rekey_file | the content re-encrypted with the new secret | SATISFIED | SATISFIED |
| policy | | | VIOLATED | VIOLATED |

829 and 900 are real: the code writes the decrypted content. They are intended features
(decrypt, edit in a temp file), but the policy as written forbids them.
829 depends on the data flow from edit_file (plaintext, line 928) into the parameter existing_data,
and on the tuple unpacking at 928; if that flow is missing, 829 may show NOT_APPLICABLE.

## Run 1 (concepts.yaml): result

| Sink | Verdict | Expected | Why |
|------|---------|----------|-----|
| 829 | NOT_APPLICABLE | VIOLATED | no data flow from read_data to the sink |
| 854 | SATISFIED | SATISFIED | |
| 887 | SATISFIED | SATISFIED | |
| 900 | NOT_APPLICABLE | VIOLATED | no data flow from read_data to the sink |
| 986 | NOT_APPLICABLE | SATISFIED | no data flow from read_data to the sink |

All three NOT_APPLICABLE sinks get their data from VaultLib.decrypt / decrypt_and_get_vault_id
(lines 643/653). These have a body in the file, so the data flow goes through it, and inside it the
content passes several tuple unpackings (parse_vaulttext_envelope, the returned tuple) and a cipher
looked up from a dict (CIPHER_MAPPING[cipher_name]()). The flow most likely breaks there
(not yet confirmed: dump-dfg of line 897 would show it).

## Run 2 (concepts_v2.yaml): decrypt results also labelled Receive

The decrypted result is the vault content in plain text, so the decrypt calls are labelled
Receive (asset vault-content) as well. Same code, labels only.

    ./gradlew run --args="/Users/ronitsajnani/Desktop/thesis/examples/ansiblepack/original --concepts-yaml=/Users/ronitsajnani/Desktop/thesis/examples/ansiblepack/concepts_v2.yaml --policy-file=/Users/ronitsajnani/Desktop/thesis/examples/ansiblepack/pc18-vault-encrypted.json --verbose --trace"
    ./gradlew run --args="/Users/ronitsajnani/Desktop/thesis/examples/ansiblepack/mut_no_encrypt_file --concepts-yaml=/Users/ronitsajnani/Desktop/thesis/examples/ansiblepack/concepts_v2.yaml --policy-file=/Users/ronitsajnani/Desktop/thesis/examples/ansiblepack/pc18-vault-encrypted.json --verbose --trace"

Expected:
- 900: VIOLATED (plaintext = self.vault.decrypt(...) -> write_data, a direct assignment)
- 986, 829: these use tuple unpacking at the call (`plaintext, vault_id_used, _ = self.vault.decrypt_and_get_vault_id(...)`).
  SATISFIED / VIOLATED if the CPG carries data through the unpacking, NOT_APPLICABLE if not.
  If 900 works and these stay NOT_APPLICABLE, tuple unpacking is the limit.
