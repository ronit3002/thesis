# JPass (gaborbata/jpass), commit 62b5fd2 (2025-02-24)

java_original/          src/main/java, unmodified
java_always_encrypted/  same, with ONE change in jpass/data/EntriesRepository.java (writeDocument):
                        the unencrypted branch (key == null) is removed (marked "MUTATION")

## 0. Create the concepts files

    python3 make_concepts.py java_original
    python3 make_concepts.py java_always_encrypted

The three getEntries() calls in FileHelper sit inside anonymous Worker classes; the name label
does not attach there, so they are labelled by location (absolute path needed).
Use concepts_java_original.yaml / concepts_java_always_encrypted.yaml below instead of concepts.yaml.

## 1. Check the labels

    java_original --concepts-yaml concepts.yaml --verbose --dump-calls

The summary must list PasswordDatabase, Encryption and FileStorage. Several spellings are listed
for Encrypt and Store; only one of each needs to attach. Calls to look at:
- FileHelper.java 128, 234, 348   parent.getModel().getEntries()          Receive
- EntriesRepository.java 148      new CryptOutputStream(...)              Encrypt
- EntriesRepository.java 150      CONVERTER.write(document, outputStream) Store

## 3. Expectations (one sink: EntriesRepository.java:150 in the original, :147 in the mutation)

The data argument is `document`. The encryption is applied to the STREAM (outputStream),
not to the data, so the backward walk from `document` never meets CryptOutputStream.

| Run                    | Expected  | True answer | Why                                                        |
|------------------------|-----------|-------------|------------------------------------------------------------|
| java_original          | VIOLATED  | VIOLATED    | export (FileHelper:128, no password) writes plain XML       |
| java_always_encrypted  | VIOLATED  | SATISFIED   | false VIOLATED: encryption on the channel is not seen      |

The original run is right, but for the wrong reason; the mutation shows it.
Also: writeDocument is one method for export and save; the analysis cannot tell the
callers apart (key is a field), so even a stream-aware check would see both branches.

## 4. Channel (after the extension of preceding_op)

The Store label on CONVERTER.write has the property `channel: "1"`: argument 1 (outputStream)
is the channel the data is written into. preceding_op now also accepts Encrypt if ALL paths
of the channel reach it.

| Run                    | channel paths                              | Expected  |
|------------------------|--------------------------------------------|-----------|
| java_original          | one through CryptOutputStream (148), one plain (146) | VIOLATED |
| java_always_encrypted  | only through CryptOutputStream             | SATISFIED |

Re-run make_concepts.py for both folders after updating concepts.yaml.
