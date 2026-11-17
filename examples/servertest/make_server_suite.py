#!/usr/bin/env python3
"""Builds cases/, concepts/ and manifest.tsv for the server.py tests.

   python3 make_server_suite.py

Every case is base/server.py with ONE line replaced (line numbers never shift, so the
source label by location stays valid). The location label needs the absolute path of the
case's server.py exactly as the CPG prints it, so concepts are generated per case.
"""
import pathlib, shutil, sys

HERE = pathlib.Path(__file__).resolve().parent
BASE = (HERE / "base" / "server.py").read_text().split("\n")
ASSET = "http://example.com/ids/data/789"
G = "de.fraunhofer.aisec.cpg.graph.concepts.GenericLLMConcept"
O = "de.fraunhofer.aisec.cpg.graph.concepts.GenericLLMOperation"

POLICIES = """pc1-odrl-restrict-consumer-example.json
pc4-odrl-restrict-user-role-example.json
pc4-odrl-restrict-user-role-example2.json
pc5-odrl-restrict-location-of-usage-example.json
pc9-odrl-restrict-time-interval-example.json
pc10-odrl-restrict-duration-offer-example.json
pc11-odrl-restrict-number-of-usage-example.json
pc12-odrl-delete-data-example.json
pc12-odrl-delete-data-example2.json
pc13-odrl-modify-in-transit-example.json
pc14-odrl-modify-in-rest-example.json
pc15-odrl-log-usage-information-example.json
pc16-odrl-notify-party-example.json
pc18-odrl-restrict-artifact-state-example.json
pc19-odrl-restrict-payment-sale-example.json
pc19-odrl-restrict-payment-sale-example2.json
pc20-odrl-restrict-payment-rent-example.json
pc20-odrl-restrict-payment-rent-example2.json
pc23-odrl-obtain-consent-example.json
pc24-odrl-restrict-data-classification-example.json
pc25-odrl-anonymize-with-mpc-example.json
pc25-odrl-anonymize-with-mpc-example2.json
pc25-odrl-anonymize-with-mpc.json""".split()
PC15 = "pc15-odrl-log-usage-information-example.json"
PC18 = "pc18-odrl-restrict-artifact-state-example.json"

# case name -> (concept set, {line: (expected old text, new text)})
CASES = {
    "base_dl":   ("dl", {}),
    # line 124: the encryption is removed
    "m_noenc":   ("dl", {124: ("conn.send(encrypt_data(data))", "conn.send(data.encode())")}),
    # line 124: the data is encrypted and decrypted again right before the send
    "m_dec":     ("dl", {124: ("conn.send(encrypt_data(data))", "conn.send(decrypt_data(encrypt_data(data)))")}),
    # line 124: encrypted on one path only
    "m_ternary": ("dl", {124: ("conn.send(encrypt_data(data))", "conn.send(encrypt_data(data) if len(data) > 0 else data.encode())")}),
    # line 132: the log call after the transfer is removed
    "m_nolog":   ("dl", {132: ("log_to_csv(log_data)", "pass")}),
    "base_ul":   ("ul", {}),
    # line 99: the log call in the 'hash mismatch' branch is removed
    "m_ul_nolog":("ul", {99: ("log_to_csv(log_data)", "pass")}),
}

def op(name, desc, props=None):
    p = "{}" if not props else "\n" + "".join(f'            {k}: "{v}"\n' for k, v in props.items()).rstrip("\n")
    return (f'      operations:\n        - name: "{O}"\n          constructorArguments:\n'
            f'            - name: "operationName"\n              value: "{name}"\n'
            f'            - name: "description"\n              value: "{desc}"\n          properties: {p}\n')

def label(concept, operation, desc, fqn=None, loc=None, asset=None):
    s = (f'  - concept:\n      name: "{G}"\n      constructorArguments:\n'
         f'        - name: "conceptName"\n          value: "{concept}"\n'
         f'        - name: "description"\n          value: "{desc}"\n      properties: {{}}\n')
    s += op(operation, desc, {"asset": asset} if asset else None)
    if fqn:
        s += f'    signature:\n      fqn: "{fqn}"\n'
    if loc:
        s += f'    location:\n      file: "file:{loc[0]}"\n      region: "{loc[1]}"\n'
    return s

def concepts(kind, server_path):
    out = "concepts:\n"
    if kind == "dl":
        out += label("ProtectedData", "Receive", "Reads the file the policy protects", loc=(server_path, "123:20-123:28"), asset=ASSET)
        out += label("Encryption", "Encrypt", "Fernet encryption", fqn="fernet.encrypt")
        out += label("EncryptionHelper", "Encrypt", "Helper that encrypts with Fernet", fqn="encrypt_data")
        out += label("Decryption", "Decrypt", "Fernet decryption", fqn="fernet.decrypt")
        out += label("DecryptionHelper", "Decrypt", "Helper that decrypts with Fernet", fqn="decrypt_data")
        out += label("Distribution", "Distribute", "Sends bytes to the client", fqn="conn.send")
        out += label("Logging", "Log", "Appends a log entry", fqn="log_to_csv")
    else:  # upload path: the asset arrives over the socket and is stored
        out += label("ProtectedData", "Receive", "Receives the protected file from the client", loc=(server_path, "77:16-77:31"), asset=ASSET)
        out += label("Decryption", "Decrypt", "Fernet decryption", fqn="fernet.decrypt")
        out += label("DecryptionHelper", "Decrypt", "Helper that decrypts with Fernet", fqn="decrypt_data")
        out += label("FileWrite", "Store", "Writes the received data to a file", fqn="f.write")
        out += label("Logging", "Log", "Appends a log entry", fqn="log_to_csv")
    return out

def main():
    for d in ("cases", "concepts"):
        shutil.rmtree(HERE / d, ignore_errors=True)
        (HERE / d).mkdir()
    rows = []
    for name, (kind, edits) in CASES.items():
        lines = list(BASE)
        for ln, (old, new) in edits.items():
            assert old in lines[ln - 1], f"{name}: line {ln} is {lines[ln-1]!r}, expected to contain {old!r}"
            lines[ln - 1] = lines[ln - 1].replace(old, new)
        assert len(lines) == len(BASE)
        d = HERE / "cases" / name
        d.mkdir()
        (d / "server.py").write_text("\n".join(lines))
        (HERE / "concepts" / f"{name}.yaml").write_text(concepts(kind, str(d / "server.py")))

    def row(group, case, policy, exp, note=""):
        rows.append("\t".join([group, case, f"{case}.yaml", policy, exp, note]))

    # mutants: the expected verdict follows from the code (and the label meaning), not from the tool
    row("server-mutants", "base_dl", PC18, "SATISFIED", "encrypt_data on the only path to the send of the file")
    row("server-mutants", "m_noenc", PC18, "VIOLATED", "no encryption before the send")
    row("server-mutants", "m_dec", PC18, "VIOLATED", "encrypted, then decrypted before the send")
    row("server-mutants", "m_ternary", PC18, "VIOLATED", "encrypted on one branch only")
    row("server-mutants", "base_dl", PC15, "SATISFIED", "log_to_csv follows the send")
    row("server-mutants", "m_nolog", PC15, "VIOLATED", "log call removed")
    row("server-mutants", "m_noenc", PC15, "SATISFIED", "logging untouched by the encryption mutant")
    row("server-mutants", "base_ul", PC15, "SATISFIED", "both branches log after the store")
    row("server-mutants", "m_ul_nolog", PC15, "VIOLATED", "mismatch branch no longer logs")
    # every policy on the unmodified download path: recorded, then judged by hand
    for pol in POLICIES:
        row("server-policies", "base_dl", pol, "?", "record only")
    (HERE / "manifest.tsv").write_text("group\tcase\tconcepts\tpolicy\texpected\tnote\n" + "\n".join(rows) + "\n")
    print(f"{len(CASES)} cases, {len(rows)} runs -> manifest.tsv")

main()
