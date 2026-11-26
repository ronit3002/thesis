# spring-security-registration (Baeldung), commit ddfba58 (2025-01-16)

`java` is the repository's `src/main/java`, unmodified.

## 1. Check the labels first

    java --concepts-yaml concepts_pc10.yaml --dump-calls

Labels match on the name as written in the source (variable + method, e.g. `cal.getTime`),
not on the resolved type. Fields are listed twice (with and without `this.`), because I am
not sure which spelling the Java frontend produces; only one of each pair will attach.
Check that these calls show a label:
- `findByToken` in UserService.java:190 and UserSecurityService.java:20   (Receive)
- `cal.getTime()` in UserService.java:198                              (time guard)
- `userRepository.save(user)` in UserService.java:206 and 180          (Store)

## 3. What to expect

Case 1, UserService.validateVerificationToken, sink at line 206:
- binding: needs `user` to flow from findByToken (190) through `verificationToken.getUser()` (a field read).
  If not, NOT_APPLICABLE.
- guard: the time check with early return (197-202) dominates the sink -> presence part should pass.
- value (pc10): the code compares `expiry - now <= 0`. The 24 h limit is set when the token is
  created (VerificationToken.calculateExpiryDate) and stored. The check only sees the constant 0,
  the sink is in the branch where the comparison is FALSE, and `expiry - now` is the remaining
  time, not the elapsed time. Whatever verdict comes out, compare it with these three points.
- value (pc9): the policy has absolute dates, the code none -> expect UNDECIDABLE.

Case 2, password reset, sink at line 180 (UserService.changeUserPassword):
- the expiry check is in UserSecurityService.isTokenExpired (helper), its result goes back as a
  String to RegistrationRestController.savePassword, which then calls changeUserPassword.
- if bound: VIOLATED (guard is in the caller) -> real-code example of the guard-in-caller limit.
- if NOT_APPLICABLE: the data flow from findByToken breaks at Optional.ofNullable / Optional.get
  (library calls without a body).

Other `userRepository.save` sinks in UserService will also appear; most should be NOT_APPLICABLE.
