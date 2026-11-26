# passpy (bfrascher/passpy), a Python port of the "pass" password manager, commit c6171e4 (2020-02-22)

Files: store.py (the Store class), gpg.py (read_key / write_key / _reencrypt_key), util.py (gen_password).
Store.set_key and Store.gen_key (store.py) call write_key (gpg.py), which encrypts the entry with
GnuPG and writes it to the key file. _reencrypt_key decrypts a key file and encrypts it again for
new recipients.

original/         passpy/ (the whole package: __init__.py, store.py, gpg.py, util.py, git.py, ...), unmodified
mut_no_encrypt/   same, write_key (passpy/gpg.py line 83) writes the entry without gpg.encrypt (MUTATION; line numbers unchanged)

Policy: pc18-entry-encrypted.json (adapted pc18, artifact_state encrypted) -> preceding_op Encrypt before Store

Labels (concepts_<folder>.yaml):
- Receive (asset store-entry): the parameter key_data of set_key (store.py 246, location label);
  gen_password (a new password); read_key and gpg.decrypt_file (their result is an entry in plain text)
- Encrypt: gpg.encrypt
- Store: key_file.write; also gpg_id_file.write and attributes_file.write (they write the GPG ids and
  .gitattributes, not an entry, so they should not be bound)

What is new compared to Ansible: the sink (gpg.py 85) is in another file than the sources
(store.py 271, 364, 372), so the asset is found through the callers of write_key; three different
sources reach the same sink; the result is read through `.data` of the encrypt result.

## Expected

| Sink | What | original | mutation |
|------|------|----------|----------|
| gpg.py 85  | write_key: entry from set_key / gen_key | SATISFIED | VIOLATED |
| gpg.py 106 | _reencrypt_key: decrypted entry, encrypted again | SATISFIED | SATISFIED |
| store.py 175, 176, 202 | GPG ids, .gitattributes | not bound | not bound |
| policy | | SATISFIED | VIOLATED |

## Result (original, 2026-11-21)

| Sink | Verdict | Expected | Correct? |
|------|---------|----------|----------|
| gpg.py 85 | NOT_APPLICABLE | SATISFIED | no: limit |
| gpg.py 106 | SATISFIED | SATISFIED | yes |
| store.py 175, 176, 202 | NOT_APPLICABLE | not bound | yes |
| policy | SATISFIED | SATISFIED | yes (but only because of 106) |

Limit: data flow from a caller in another file into a parameter. The three calls in store.py
(271, 364, 372) resolve to passpy.gpg.write_key (dump-calls: invokes=[passpy.gpg.write_key]), but
the parameter has no incoming data flow:

    <- Reference 'key_data' @83:32
        <- Assign 'key_data += '\n'' @82:9
        <- Parameter 'key_data' @68:21        (no predecessor)

Comparison (Ansible, one file, method call self._edit_file_helper): the parameter is connected:

    <- Parameter 'existing_data' @820:51
        <- Reference 'plaintext' @944:75

So the edge from the argument to the parameter exists for a call within the file, but not for a
call to a function imported from another file.

Also seen in the Ansible dump: tuple unpacking is not element-precise. `plaintext` (944) gets data
from all three unpacked names (plaintext, vault_id_used, vault_secret_used) of line 928.
This over-approximates (more flows than real), so it can cause false positives, not missed flows.

Mutation: not informative, since 85 is already NOT_APPLICABLE in the original.

## Rebuild (2026-11-21): package layout

The first version copied store.py, gpg.py and util.py flat into one folder. passpy imports its own
modules by package name (`from passpy.gpg import write_key`), so without the passpy/ folder the
call most likely resolved to an inferred function passpy.gpg.write_key and not to the function in
gpg.py, which explains the missing edge into the parameter. The crossfile tests (examples/crossfile)
show that data does flow into functions of other files (all five VIOLATED as expected).
Now the folders contain the package as it is in the repository; the code is unchanged.
The result above (85 NOT_APPLICABLE) is from the flat layout and has to be run again.
