# Jenkins usage statistics (jenkinsci/jenkins, core/.../hudson/model/UsageStatistics.java), commit e8ba485 (2026-11-19)

Jenkins collects usage statistics into a JSON object and writes it through
OutputStreamWriter -> GZIPOutputStream -> CombinedCipherOutputStream (RSA+AES) -> ByteArrayOutputStream.
The consent (opt-out) check isEnabled() is in isDue(); isDue() is called from a Jelly page
(footer.jelly), not from Java, before getStatData() runs.

original/            UsageStatistics.java, unmodified
mut_no_encryption/   same, the CombinedCipherOutputStream is removed (MUTATION; line numbers unchanged)

Policy (one ODRL policy, two plan parts): policy-encrypted-consent.json
- target refinement artifact_state = encrypted -> preceding_op Encrypt
- duty obtainConsent                           -> dominating_guard CheckConsent

Labels (concepts_<folder>.yaml, location labels with absolute paths):
- Receive: new JSONObject() (152), the statistics object
- Encrypt: new CombinedCipherOutputStream(...) (208)
- Store:   o.write(w) (211), with channel "0" (w is the stream the data is written into)
- CheckConsent: isEnabled()

NEEDS A TOOL CHANGE (Binding_base_change.kt): in o.write(w) the data is the object o
the method is called on, not an argument. Without the change, the sink is NOT_APPLICABLE.

## Expected (sink o.write(w), line 211)

| Part | original | mutation | true |
|------|----------|----------|------|
| encrypt (preceding_op) | SATISFIED via the channel w | VIOLATED | yes / yes |
| consent (dominating_guard) | VIOLATED | VIOLATED | false alarm: the check is in footer.jelly, a template the analysis does not see |

Policy verdict: VIOLATED in both (because of the consent part).
