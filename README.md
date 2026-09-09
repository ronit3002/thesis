# uc-odrl

A CLI tool that builds a Code Property Graph (CPG) from a source code folder.
This is the minimal first milestone: parse a folder, build the CPG, print a
summary. More goals will follow.

Modeled after the [DUST](https://gitlab.cc-asp.fraunhofer.de/google-dust/dev/feature-matcher)
project and built on the [CPG](https://github.com/Fraunhofer-AISEC/cpg)
library.

## Getting started

### Build

```bash
GRADLE_USER_HOME=/tmp/gradle-home-uc-odrl ./gradlew installDist
```

This produces a runnable distribution at `app/build/install/app/`:

```
app/build/install/app/
├── bin/app          ← the executable
└── lib/             (all the jars)
```

> **Note:** Set `GRADLE_USER_HOME` to a writable directory before running any
> `./gradlew` command. The default `~/.gradle` may be owned by a different user,
> which makes Gradle fail with `Could not create parent directory for lock file
> ...`.

### Usage

```bash
app/build/install/app/bin/app <folder-to-scan>
```

The single positional argument is the path to a folder (or file) containing the
source code to analyze. The app builds a CPG over it and prints a summary:
components, languages detected, translation units, functions, records,
namespaces, and the build time.

### Language frontends

The CPG is built in **auto-mode**: the `cpg` library registers every default
language frontend that is present on the classpath. This project depends on
`cpg-core` plus the language frontends currently published to the local Maven
repository:

- `cpg-language-cxx` (C / C++)
- `cpg-language-python` (Python)
- `cpg-language-ini` (INI/config files)

> **Python caveat:** the CPG Python frontend uses [Jep](https://github.com/ninia/jep),
> a JNI bridge to CPython. Parsing `.py` files requires a native `libjep` on
> `java.library.path` and a configured Python virtual environment — see the
> [cpg README](https://github.com/Fraunhofer-AISEC/cpg/?tab=readme-ov-file#virtual-env).
> Scanning a folder that contains `.py` files without Jep set up will fail the
> whole analysis with an `UnsatisfiedLinkError: no jep in java.library.path`.
> Scanning a folder with no `.py` files is unaffected (the frontend only
> activates for matching file extensions). If you don't need Python support,
> drop `cpg-language-python` from the `cpg` bundle in `gradle/libs.versions.toml`.

To add another frontend (e.g. Rust), add its `cpg-language-<x>` module to the
`cpg` bundle in `gradle/libs.versions.toml`. Rust in particular is *not* a
default language, so it also needs to be registered explicitly:

```kotlin
// in Main.kt's setupProject
languages {
    use<RustLanguage>()
}
```

See DUST's `Main.kt` for the full explicit-configuration pattern.

## Neo4j persistence

Pass `--neo4j` to persist the built CPG to a Neo4j database after analysis.
The connection defaults match the `cpg` library's defaults (host `localhost`,
port `7687`, user `neo4j`, password `password`) and can be overridden with
`--neo4j-host`, `--neo4j-port`, `--neo4j-user`, `--neo4j-password`.

```bash
app/build/install/app/bin/app --neo4j <folder-to-scan>
```

The `--neo4j` flag registers the `PrepareSerialization` pass alongside the
default passes so the graph can be serialized. If Neo4j is not running or
the credentials are wrong, the app exits with code 4.

## Example: C AES library

`examples/c-aes/` contains a small mock AES-128-CBC implementation in C
(`aes.h` + `aes.c`) and a `main.c` caller that encrypts and decrypts a
32-byte plaintext. It is a realistic target for CPG analysis: structs,
function pointers, static helpers, CBC mode chaining, key expansion, and
mix-column GF(2^8) multiplication.

```bash
app/build/install/app/bin/app examples/c-aes
```

Expected summary: 1 component, 1 language (C), 3 translation units, 47
functions, 4 records, 1 namespace.

## Loading LLM concepts from YAML

Pass `--concepts-yaml <path>` to load persisted LLM concepts (and their
operations) into the CPG after analysis. The file must follow the YAML schema
understood by the CPG `LoadPersistedConcepts` pass: each entry specifies a
concept (e.g. `GenericLLMConcept`) with constructor arguments, optional
properties, and nested operations, plus a node-matching key (`signature`,
`location`, or `astId`) that identifies which CPG node the concept attaches to.

```bash
app/build/install/app/bin/app examples/c-aes --concepts-yaml examples/c-aes/concepts.yaml
```

The `examples/c-aes/concepts.yaml` file tags `aes_encrypt_cbc` and
`aes_decrypt_cbc` call expressions with `Encryption` and `Decryption`
concepts (each with one operation), matched by function-qualified name
(`signature`). The summary prints a `--- LLM concepts ---` section listing
all loaded concepts and operations.

`--concepts-yaml` can be combined with `--neo4j`: concepts are loaded into
the graph and then persisted alongside the rest of the CPG.

See the CPG `cpg-concepts` module and its `LoadPersistedConcepts` pass for
the full YAML schema, supported matchers, and the `persistLLMConcepts` /
`loadLLMConceptsFromFile` API.

## Building against local `cpg` changes

uc-odrl depends on a **published** `cpg`/`cpg-*-language` Maven artifact (the
`cpg` version in `gradle/libs.versions.toml`), not a local project dependency.
To build uc-odrl against not-yet-released `cpg` changes:

1. In the `cpg` repo, publish the full module graph to `mavenLocal` under a
   fresh, unique version string:
   ```bash
   ORG_GRADLE_PROJECT_version=pr2913-local-SNAPSHOT GRADLE_USER_HOME=/tmp/gradle-home-uc-odrl \
     ./gradlew publishToMavenLocal
   ```
2. Update the `cpg` version in `gradle/libs.versions.toml` here to match (e.g.
   `cpg = "pr2913-local-SNAPSHOT"`).
3. Build/run as normal, then revert the version bump once done (don't commit a
   local-only version pin).
