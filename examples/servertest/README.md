# server.py test pack

    unzip servertest.zip && cd servertest
    python3 make_server_suite.py          # writes cases/, concepts/, manifest.tsv (uses this folder's absolute path)
    THESIS_DIR=~/Desktop/thesis POLICY_DIR=~/Desktop/analysis/policies bash run_suite.sh server-mutants
    THESIS_DIR=~/Desktop/thesis POLICY_DIR=~/Desktop/analysis/policies bash run_suite.sh server-policies

Keep this folder at a path without spaces. Re-run make_server_suite.py if you move it.

- server-mutants: 9 runs with an expected verdict that follows from the code. Each mutant is server.py with one line replaced.
- server-policies: all 23 policy files on the unmodified download path. Expected is "?" (recorded, judged by hand).
- Output of every run: results/<case>__<policy>.txt, one line each in results/summary.csv.
