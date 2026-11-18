#!/usr/bin/env python3
"""Writes concepts/enc.yaml and concepts/noenc.yaml (labels by variable.method name, no locations)."""
import pathlib, shutil
HERE = pathlib.Path(__file__).resolve().parent
ASSET = "http://example.com/ids/data/789"
G = "de.fraunhofer.aisec.cpg.graph.concepts.GenericLLMConcept"
O = "de.fraunhofer.aisec.cpg.graph.concepts.GenericLLMOperation"

def label(concept, operation, desc, fqn, asset=None):
    props = f'\n            asset: "{asset}"' if asset else " {}"
    return (f'  - concept:\n      name: "{G}"\n      constructorArguments:\n'
            f'        - name: "conceptName"\n          value: "{concept}"\n'
            f'        - name: "description"\n          value: "{desc}"\n      properties: {{}}\n'
            f'      operations:\n        - name: "{O}"\n          constructorArguments:\n'
            f'            - name: "operationName"\n              value: "{operation}"\n'
            f'            - name: "description"\n              value: "{desc}"\n          properties:{props}\n'
            f'    signature:\n      fqn: "{fqn}"\n')

SRC  = label("ProtectedData", "Receive", "The message that the policy protects (as bytes)", "message.getBytes", ASSET)
ENC  = label("Encryption", "Encrypt", "AES encryption with javax.crypto.Cipher", "cipher.doFinal")
POST = label("Distribution", "Distribute", "Uploads data to a remote endpoint", "Uploader.post")

shutil.rmtree(HERE / "concepts", ignore_errors=True)
(HERE / "concepts").mkdir()
(HERE / "concepts" / "enc.yaml").write_text("concepts:\n" + SRC + ENC + POST)
(HERE / "concepts" / "noenc.yaml").write_text("concepts:\n" + SRC + POST)
print("2 concepts files written")
