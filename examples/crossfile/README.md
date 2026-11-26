# Data flow from a caller into a function: same file vs. other file

Question: in passpy the data did not flow from the caller (store.py) into the parameter of
write_key (gpg.py). In Ansible it did (self._edit_file_helper, same file). Two things differ:
the file boundary, and module function vs. method. These five programs separate the two.

Every program reads the asset with store.read_asset() (Receive) and passes it to a function that
sends it with requests.post (Distribute). There is no encryption, so policy pc18 must be VIOLATED
**if the data reaches the sink**. If the edge into the parameter is missing, the sink does not carry
the asset and the result is NOT_APPLICABLE.

| Test | Call | |
|------|------|--|
| t1_function_same_file | module function, same file | control |
| t2_function_other_file_from | module function in helper.py, `from helper import send` | = passpy |
| t3_function_other_file_module | module function in helper.py, `import helper; helper.send(...)` |  |
| t4_method_same_file | method of a class, same file | = Ansible |
| t5_method_other_file | method of a class in helper.py |  |

## Reading the result

| t1 | t2 | t3 | t4 | t5 | Cause |
|----|----|----|----|----|-------|
| V | NA | NA | V | NA | the file boundary |
| V | NA | ?  | V | V  | module functions imported from another file only |
| NA | NA | NA | V | V | module functions in general (not the file) |

V = VIOLATED (edge present), NA = NOT_APPLICABLE (edge missing). If a run gives something else,
send its output. For any NA, `--dump-calls` on main.py shows whether the call resolves (`invokes=`).
