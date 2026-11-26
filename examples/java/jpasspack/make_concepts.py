"""Adds location labels for the three getEntries() calls in FileHelper.java.

Those calls sit inside anonymous Worker classes, and there the name label
"parent.getModel.getEntries" does not attach. Location labels need the absolute path.

    python3 make_concepts.py java_original
    python3 make_concepts.py java_always_encrypted
"""
import sys, os

root = os.path.abspath(sys.argv[1])
helper = os.path.join(root, "jpass", "ui", "helper", "FileHelper.java")
assert os.path.isfile(helper), helper

entry = '''  - concept:
      name: "de.fraunhofer.aisec.cpg.graph.concepts.GenericLLMConcept"
      constructorArguments:
        - name: "conceptName"
          value: "PasswordDatabase"
        - name: "description"
          value: "Hands the password entries to the save routine"
      properties: {{}}
      operations:
        - name: "de.fraunhofer.aisec.cpg.graph.concepts.GenericLLMOperation"
          constructorArguments:
            - name: "operationName"
              value: "Receive"
            - name: "description"
              value: "Hands the password entries to the save routine"
          properties:
            asset: "http://example.com/ids/data/password-database"
    location:
      file: "{file}"
      region: "{region}"

'''
regions = ["128:75-128:105", "234:85-234:115", "348:89-348:119"]

# the encrypting stream: the name label lands on another node, so label this call by location
repo = os.path.join(root, "jpass", "data", "EntriesRepository.java")
crypt_region = {"java_original": "148:53-148:170",
                "java_always_encrypted": "146:49-146:166"}[os.path.basename(root.rstrip("/"))]
crypt = """  - concept:
      name: "de.fraunhofer.aisec.cpg.graph.concepts.GenericLLMConcept"
      constructorArguments:
        - name: "conceptName"
          value: "Encryption"
        - name: "description"
          value: "Wraps the file stream in AES-256 encryption"
      properties: {}
      operations:
        - name: "de.fraunhofer.aisec.cpg.graph.concepts.GenericLLMOperation"
          constructorArguments:
            - name: "operationName"
              value: "Encrypt"
            - name: "description"
              value: "Wraps the file stream in AES-256 encryption"
          properties: {}
    location:
      file: "%s"
      region: "%s"

""" % (repo, crypt_region)
base = open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "concepts.yaml")).read()
extra = "".join(entry.format(file=helper, region=r) for r in regions) + crypt
out = base.replace("concepts:\n", "concepts:\n" + extra, 1)
name = "concepts_" + os.path.basename(root.rstrip("/")) + ".yaml"
open(name, "w").write(out)
print("wrote", name)
