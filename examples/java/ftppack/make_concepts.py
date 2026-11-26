"""Writes concepts_ftp.yaml with location labels in RETR.java (the absolute path is needed).

    python3 make_concepts.py java
"""
import sys, os
root = os.path.abspath(sys.argv[1])
retr = os.path.join(root, "org", "apache", "ftpserver", "command", "impl", "RETR.java")
assert os.path.isfile(retr), retr

def entry(cname, op, desc, region, props="{}"):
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
    location:
      file: "{retr}"
      region: "{region}"

'''
out = "concepts:\n"
# the file content that is sent; asset = target of pc15 so pc15 can be used unchanged
out += entry("FileData", "Receive", "Opens the requested file for reading", "166:22-166:61",
             '\n            asset: "http://example.com/ids/data/789"')
out += entry("Transfer", "Send", "Sends the file to the FTP client", "169:27-169:90")
out += entry("Logging", "Log", "Logs the download", "176:17-176:57")
# the location above did not attach; label LOG.info by its source name as well.
# This marks every LOG.info in the project, which is harmless here: following_op only
# looks at what comes after the sink in the same method.
for n in ["LOG.info", "this.LOG.info"]:
    out += entry("Logging", "Log", "Logs the download", None).replace(
        f"""    location:
      file: "{retr}"
      region: "None"
""", f"""    signature:
      fqn: "{n}"
""")
# permission check before the download (for the role/user policy later)
for op in ["CheckRole", "CheckUser"]:
    out += entry("Permission", op, "Checks read permission for the file", "119:18-119:35")
open("concepts_ftp.yaml", "w").write(out)
print("wrote concepts_ftp.yaml")
