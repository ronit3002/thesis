# Bound test suite (every program reads its data from a labelled source)

`base/` holds the programs, concepts files and the manifest of `suite2`. `make_suite.py` rewrites them so that
each program gets its data from `store.read_asset()`, which is labelled `Receive` with the target of the policy of
that case as its `asset`. A policy with a target can therefore be bound; the sinks that carry the asset are checked,
the others are NOT_APPLICABLE.

    python3 make_suite.py /Users/ronitsajnani/Desktop/analysis/policies     # writes cases/, concepts/, manifest.tsv
    THESIS_DIR=... POLICY_DIR=... bash run_suite.sh                        # runs them (same runner as suite2)

Rewritten: the first line `payload|message|data|hours = <literal>` of every program. Everything else is unchanged.
The groups, the expected verdicts and the known-gap marks are those of suite2 (see base/manifest.tsv).

## Group `decorators` (5 cases, pc23)

Guards that are applied by a decorator instead of a call in the function body. `deco_decorator_guard` is correct (the endpoint is protected) but is expected to be reported VIOLATED until decorators are modelled: it is marked KNOWN_GAP. The other four are controls: no decorator, guard in the body, a decorator that checks nothing, and a guard at the call site.
