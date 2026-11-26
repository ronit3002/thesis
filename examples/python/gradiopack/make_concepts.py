"""Writes concepts_<folder>.yaml for gradio/analytics.py. Location labels need the absolute path.

    python3 make_concepts.py original
    python3 make_concepts.py mut_error_no_check
"""
import sys, os
root = os.path.abspath(sys.argv[1]); f = os.path.join(root, "analytics.py"); assert os.path.isfile(f)

def entry(cname, op, desc, where, props="{}"):
    return f'''  - concept:
      name: "de.fraunhofer.aisec.cpg.graph.concepts.GenericLLMConcept"
      constructorArguments:
        - name: "conceptName"
          value: "{cname}"
        - name: "description"
          value: "{desc}"
      properties: {{}}
      operations:
        - name: "de.fraunhofer.aisec.cpg.graph.concepts.GenericLLMOperation"
          constructorArguments:
            - name: "operationName"
              value: "{op}"
            - name: "description"
              value: "{desc}"
          properties: {props}
{where}
'''
loc = lambda r: f'''    location:
      file: "{f}"
      region: "{r}"'''
fqn = lambda n: f'''    signature:
      fqn: "{n}"'''
asset = '\n            asset: "http://example.com/ids/data/usage-data"'

out = "concepts:\n"
# usage data: the data/message parameters (two spellings of the region: name only, name with type)
for r in ["106:25-106:29", "106:25-106:45", "117:47-117:51", "117:47-117:67",
          "242:27-242:31", "242:27-242:47", "253:21-253:28", "253:21-253:33",
          # the dicts built inside vibe_analytics and custom_component_analytics
          "230:12-232:6", "208:12-219:6"]:
    out += entry("UsageData", "Receive", "Usage data collected for analytics", loc(r), asset)
out += entry("Consent", "CheckConsent", "Checks that the user has not opted out of analytics", fqn("analytics_enabled"))
out += entry("Analytics", "Send", "Sends usage data to the analytics server", fqn("_do_analytics_request"))
out += entry("Network", "Send", "HTTP GET request", fqn("httpx.get"))
tag = os.path.basename(root.rstrip("/"))
open(f"concepts_{tag}.yaml", "w").write(out)
print(f"wrote concepts_{tag}.yaml")
