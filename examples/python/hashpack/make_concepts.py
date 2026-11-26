"""Writes concepts.yaml for vault.py.

The master password is labelled by its location (line 75), because the same
function getpass() also reads the service passwords (line 138), which are
encrypted on purpose, not hashed.

    python3 make_concepts.py /absolute/path/to/vault.py          # variant A
    python3 make_concepts.py /absolute/path/to/vault.py --kdf    # variant B: kdf.derive also counts as Hash
"""
import sys, os

path = os.path.abspath(sys.argv[1])
kdf = "--kdf" in sys.argv[2:]

def entry(cname, op, desc, target, props="{}"):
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
{target}
'''

loc = f'''    location:
      file: "{path}"
      region: "75:24-75:59"
      type: "de.fraunhofer.aisec.cpg.graph.expressions.Call"'''
fqn = lambda n: f'''    signature:
      fqn: "{n}"'''

out = "concepts:\n"
out += entry("MasterPassword", "Receive", "Reads the new master password", loc,
             '\n            asset: "http://example.com/ids/data/master-password"')
out += entry("Hashing", "Hash", "Hashes a value with SHA-256", fqn("hashlib.sha256"))
if kdf:
    out += entry("Hashing", "Hash", "Derives a key from the password (PBKDF2)", fqn("kdf.derive"))
out += entry("FileStorage", "Store", "Writes to a file", fqn("file.write"))

name = "concepts_B_kdf.yaml" if kdf else "concepts_A.yaml"
open(name, "w").write(out)
print("wrote", name, "for", path)
