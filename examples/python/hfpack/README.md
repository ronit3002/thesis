# huggingface_hub, token storage, commit 71caaa2 (2026-11-19)

Two files, unmodified: src/huggingface_hub/_login.py and src/huggingface_hub/utils/_auth.py.
huggingface_hub stores the access token in plain text files, protected only by file
permissions (0600): `_write_secret(path, content)` -> `f.write(content)`.

Labels (by name; imported functions are matched with their module path,
so several spellings are listed and only one of each needs to attach)
- Receive: `_get_token_by_name(...)` (reads a stored token), `getpass(...)` (token typed in interpreter_login)
- Store:   every `_write_secret(...)` call

| Sink | Where | Data | Expected | True |
|------|-------|------|----------|------|
| _login.py:509 | _set_active_token | token = _get_token_by_name(...) | VIOLATED | VIOLATED (plain text) |
| _auth.py:403  | _save_stored_tokens_full | token from getpass -> dict -> configparser -> StringIO | probably NOT_APPLICABLE (flow breaks at config.write(buf), a library call writing into its argument) | VIOLATED -> missed |
| _auth.py:312  | token refresh | new token from the server, not labelled | NOT_APPLICABLE | (not covered by the labels) |

Not checked: `set_git_credential(token)` (_login.py:501) hands the token to the git credential
helper; whether that encrypts depends on the user's git configuration, not on the code.
