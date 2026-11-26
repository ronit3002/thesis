# Gradio analytics (gradio-app/gradio, gradio/analytics.py), commit c9a6433 (2026-11-19)

The module that sends Gradio's usage analytics. Every function that sends data first checks
`analytics_enabled()` (the user can opt out with GRADIO_ANALYTICS_ENABLED=False) and returns
if it is off. Only this one file is analysed (the rest of Gradio is not needed for the checks).

original/            analytics.py, unmodified
mut_error_no_check/  same, error_analytics() without the opt-out check (marked MUTATION)

    python3 make_concepts.py original
    original --concepts-yaml concepts_original.yaml --policy-file pc23-consent-usage-data.json --verbose --trace
    python3 make_concepts.py mut_error_no_check
    mut_error_no_check --concepts-yaml concepts_mut_error_no_check.yaml --policy-file pc23-consent-usage-data.json --verbose --trace

Labels
- Receive (asset usage-data): the `data` / `message` parameters (by location, two region spellings each,
  only one needs to attach) and the dicts built in vibe_analytics / custom_component_analytics
- CheckConsent: analytics_enabled()
- Send: _do_analytics_request(...) (6 calls) and httpx.get(...) in version_check()

Expected (original)
| Sink | Function | Expected |
|------|----------|----------|
| 111 | initiated_analytics | SATISFIED |
| 193 | launched_analytics | SATISFIED |
| 223 | custom_component_analytics | SATISFIED |
| 236 | vibe_analytics | SATISFIED |
| 247 | integration_analytics | SATISFIED |
| 264 | error_analytics | SATISFIED |
| 89  | httpx.get in version_check (no check, but sends no usage data) | NOT_APPLICABLE |

Expected (mutation): error_analytics sink (now line 262) VIOLATED, all others unchanged.

Note: _do_analytics_request starts a thread that does the real sending. The label is on the
call that hands the data over, so the thread does not matter for these checks.
