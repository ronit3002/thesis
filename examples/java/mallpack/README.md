# mall (macrozheng/mall), mall-portal UmsMemberServiceImpl.java, commit dcaa93b (2026-09-15)

Member registration and password reset. Both check the SMS auth code first
(`if(!verifyAuthCode(authCode,telephone)) Asserts.fail(...)`, Asserts.fail throws an ApiException)
and store the password hashed (`umsMember.setPassword(passwordEncoder.encode(password))`).

original/                UmsMemberServiceImpl.java + Asserts.java, unmodified
mut_no_authcode_check/   updatePassword: the auth code check (lines 130-132) is removed (MUTATION; line numbers unchanged)
mut_no_hash_register/    register: line 95 stores the password without encode (MUTATION; line numbers unchanged)

Policy (one ODRL policy, two plan parts): policy-hash-and-user-check.json
- constraint user (adapted pc4) -> dominating_guard CheckUser
- duty hash                     -> preceding_op Hash

Labels (concepts_<folder>.yaml):
- Receive (asset member-password): location labels on the parameter password of register (78) and updatePassword (122)
- Hash: passwordEncoder.encode
- Store: umsMember.setPassword (95, 106, 134; 106 sets null, so it does not carry the asset)
- CheckUser: verifyAuthCode (80, 130)

Asserts.java is included so that the analysis sees that Asserts.fail throws (the guard's failing
branch ends there). Not labelled: memberMapper.insert / updateByPrimaryKeySelective (they get the
member object; the password is in a field, which the data flow does not follow).

## Expected

| Sink | Part | original | no auth code check | no hash (register) |
|------|------|----------|--------------------|--------------------|
| 95 register | user check | SATISFIED | SATISFIED | SATISFIED |
| 95 register | hash | SATISFIED | SATISFIED | VIOLATED |
| 134 updatePassword | user check | SATISFIED | VIOLATED | SATISFIED |
| 134 updatePassword | hash | SATISFIED | SATISFIED | SATISFIED |
| 106 setPassword(null) | both | not bound | not bound | not bound |
| policy | | SATISFIED | VIOLATED | VIOLATED |
