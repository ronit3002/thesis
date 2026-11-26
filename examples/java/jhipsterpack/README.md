# JHipster sample app (jhipster/jhipster-sample-app, src/main/java/io/github/jhipster/sample/service/UserService.java), commit 6b000b5 (2026-09-17)

UserService sets user passwords in four places; three of them use a password given by the user:

| Line | Method | Code |
|------|--------|------|
| 74  | completePasswordReset (inside Optional.map lambda) | user.setPassword(passwordEncoder.encode(newPassword)) |
| 111 | registerUser | encryptedPassword = passwordEncoder.encode(password); newUser.setPassword(encryptedPassword) |
| 157 | createUser   | the password is generated (RandomUtil), not given by the user |
| 259 | changePassword (inside Optional.ifPresent lambda) | encryptedPassword = passwordEncoder.encode(newPassword); user.setPassword(encryptedPassword) |

original/               UserService.java, unmodified
mut_no_hash_register/   same, line 108 stores the password without passwordEncoder.encode (MUTATION; line numbers unchanged)

Policy: pc-hash-password.json (the hash policy of hashpack, target user-password) -> preceding_op Hash before Store

Labels (concepts_<folder>.yaml):
- Receive (asset user-password): location labels on the parameters newPassword (68), password (94), newPassword (250)
- Hash:  passwordEncoder.encode
- Store: user.setPassword / newUser.setPassword

If the summary does not list UserPassword three times, a parameter label did not attach
(look for a WARN "Found N nodes for location ...").

## Expected

| Sink | original | mutation | correct |
|------|----------|----------|---------|
| 74  | SATISFIED | SATISFIED | yes |
| 111 | SATISFIED | VIOLATED | yes |
| 157 | not bound (the generated password is not the asset) | not bound | yes |
| 259 | SATISFIED | SATISFIED | yes |
| policy | SATISFIED | VIOLATED | |
