# Function summaries (Max's suggestion)

A call without a body (a library call) only passes data from its arguments into its result. A method
that writes into its object, such as `report.update(x)`, therefore loses the data: it never reaches
`report`. This is why DVC was missed. A DFG function summary tells the CPG library that, for
`update`, `append` and `extend`, data flows from the first argument into the object (`base`).
This is a configuration of the library, not a change to it.

Files:
- function-summaries.yaml  the summaries (update, append, extend: param0 -> base)
- Main_function_summaries.kt  the tool change: a new option --function-summaries
- tiny_pass/pass_update.py  hashed value goes into the report via update
- tiny_fail/fail_update.py  plain value goes into the report via update
- concepts.yaml, pc-hash-git-remote.json  labels and policy (the DVC policy, hash before use)

## Step 1: without summaries (reproduces the DVC problem)

    ./gradlew run --args="/Users/ronitsajnani/Desktop/thesis/examples/summarypack/tiny_pass/pass_update.py --concepts-yaml=/Users/ronitsajnani/Desktop/thesis/examples/summarypack/concepts.yaml --policy-file=/Users/ronitsajnani/Desktop/thesis/examples/summarypack/pc-hash-git-remote.json --verbose --trace"
    ./gradlew run --args="/Users/ronitsajnani/Desktop/thesis/examples/summarypack/tiny_fail/fail_update.py --concepts-yaml=/Users/ronitsajnani/Desktop/thesis/examples/summarypack/concepts.yaml --policy-file=/Users/ronitsajnani/Desktop/thesis/examples/summarypack/pc-hash-git-remote.json --verbose --trace"

Expected: NOT_APPLICABLE for both (the sink is not bound, as in DVC).

## Step 2: with summaries (after adding the option)

    ./gradlew run --args="/Users/ronitsajnani/Desktop/thesis/examples/summarypack/tiny_pass/pass_update.py --concepts-yaml=/Users/ronitsajnani/Desktop/thesis/examples/summarypack/concepts.yaml --policy-file=/Users/ronitsajnani/Desktop/thesis/examples/summarypack/pc-hash-git-remote.json --verbose --trace --function-summaries=/Users/ronitsajnani/Desktop/thesis/examples/summarypack/function-summaries.yaml"
    ./gradlew run --args="/Users/ronitsajnani/Desktop/thesis/examples/summarypack/tiny_fail/fail_update.py --concepts-yaml=/Users/ronitsajnani/Desktop/thesis/examples/summarypack/concepts.yaml --policy-file=/Users/ronitsajnani/Desktop/thesis/examples/summarypack/pc-hash-git-remote.json --verbose --trace --function-summaries=/Users/ronitsajnani/Desktop/thesis/examples/summarypack/function-summaries.yaml"

Expected: pass_update SATISFIED, fail_update VIOLATED.

If both are still NOT_APPLICABLE, add --dump-dfg (or --dump-calls) and send the output for line 10
(pass) / line 9 (fail). The question is then whether the later read of `report` in requests.post
receives the flow that the summary adds to `report` in `report.update(...)`.

## Step 3: DVC with summaries (only if step 2 works)

    ./gradlew run --args="/Users/ronitsajnani/Desktop/thesis/examples/dvcpack/original --concepts-yaml=/Users/ronitsajnani/Desktop/thesis/examples/dvcpack/concepts.yaml --policy-file=/Users/ronitsajnani/Desktop/thesis/examples/dvcpack/pc-hash-git-remote.json --verbose --trace --function-summaries=/Users/ronitsajnani/Desktop/thesis/examples/summarypack/function-summaries.yaml"
    ./gradlew run --args="/Users/ronitsajnani/Desktop/thesis/examples/dvcpack/mut_no_hash --concepts-yaml=/Users/ronitsajnani/Desktop/thesis/examples/dvcpack/concepts.yaml --policy-file=/Users/ronitsajnani/Desktop/thesis/examples/dvcpack/pc-hash-git-remote.json --verbose --trace --function-summaries=/Users/ronitsajnani/Desktop/thesis/examples/summarypack/function-summaries.yaml"

Expected: original SATISFIED, mut_no_hash VIOLATED.

## Step 4: check nothing else changed

Run the test suite once with --function-summaries added; it should still be 65 of 66 as expected.
