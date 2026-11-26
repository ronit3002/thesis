# DVC analytics (iterative/dvc, dvc/analytics.py), commit b59add9 (2026-11-06)

DVC sends a usage report. It includes a hash of the git remote path of the user's repository,
not the path itself: _git_remote_url -> _parse_git_remote_path -> hashlib.md5 -> hexdigest
-> report -> requests.post.

original/     analytics.py, unmodified
mut_no_hash/  same, _git_remote_path_hash returns the path without hashing (MUTATION)

Labels (by name): Receive _git_remote_url (asset git-remote), Hash hashlib.md5, Send requests.post

## Expected (sink: requests.post, line 88)

| Run | Expected | Why |
|-----|----------|-----|
| original    | SATISFIED | the remote path reaches the report only through hashlib.md5; other report fields are ignored (not from the asset) |
| mut_no_hash | VIOLATED  | the path reaches the report unhashed |

Risks (each would be a finding):
- the remote URL goes back through a returned dict, then report.update(...), a library method:
  if the data flow does not go from the argument of update() into report, the sink is
  NOT_APPLICABLE in both runs
- `if remote_url := _git_remote_url(scm):` uses the walrus operator; check the call is in --dump-calls
- the opt-out check (is_enabled) is called by DVC's CLI in another file, and the report is sent by a
  separate process; neither is part of this check
- MD5 is a weak hash; the policy only asks for a hash
