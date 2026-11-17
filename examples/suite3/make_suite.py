#!/usr/bin/env python3
"""Builds the bound test suite from base/: every program reads its data from a labelled source, and
every concepts file gets a Receive label whose asset is the target of the policy of that case.

    python3 make_suite.py <policy dir>

Writes cases/, concepts/ and manifest.tsv next to this script. The policies are read to get their target,
so the suite always matches the policy files you run it with.
"""
import json, os, re, shutil, sys

HERE = os.path.dirname(os.path.abspath(__file__))
BASE = os.path.join(HERE, "base")
SOURCE_CALL = "store.read_asset"          # label: Receive, property asset = target of the policy
DATA_LINE = re.compile(r'^(?P<name>payload|message|data|hours) = (?:"[^"]*"|\[[^\]]*\])\s*$', re.M)

RECEIVE = '''
  - concept:
      name: "de.fraunhofer.aisec.cpg.graph.concepts.GenericLLMConcept"
      constructorArguments:
        - name: "conceptName"
          value: "ProtectedData"
        - name: "description"
          value: "Reads the data that the policy protects"
      properties: {}
      operations:
        - name: "de.fraunhofer.aisec.cpg.graph.concepts.GenericLLMOperation"
          constructorArguments:
            - name: "operationName"
              value: "Receive"
            - name: "description"
              value: "Reads the protected asset"
          properties:
            asset: "%s"
    signature:
      fqn: "%s"
'''


def find_target(node):
    """First 'target' in a JSON-LD policy: a string, or an object with @id / uid / source (AssetCollection)."""
    if isinstance(node, dict):
        if "target" in node:
            t = node["target"]
            if isinstance(t, list) and t:
                t = t[0]
            if isinstance(t, dict):
                t = t.get("@id") or t.get("uid") or t.get("source") or t.get("@value")
            if isinstance(t, str):
                return t
        for v in node.values():
            r = find_target(v)
            if r:
                return r
    elif isinstance(node, list):
        for v in node:
            r = find_target(v)
            if r:
                return r
    return None


def rewrite(src):
    """Replace the first data literal by a call to the labelled source. None if the pattern is missing."""
    m = DATA_LINE.search(src)
    if not m:
        return None
    new = src[: m.start()] + f'{m.group("name")} = {SOURCE_CALL}()' + src[m.end():]
    return "import store\n" + new


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    pol_dir = sys.argv[1]
    for d in ("cases", "concepts"):
        shutil.rmtree(os.path.join(HERE, d), ignore_errors=True)
        os.makedirs(os.path.join(HERE, d))

    rows = [l.rstrip("\n").split("\t") for l in open(os.path.join(BASE, "manifest.tsv"))]
    header, rows = rows[0], rows[1:]
    out = ["\t".join(header)]
    rewritten, kept = [], []
    made = set()
    for group, case, concepts, policy, expected, note in rows:
        src_path = os.path.join(BASE, "cases", case, "main.py")
        src = open(src_path).read()
        new = rewrite(src)
        dst = os.path.join(HERE, "cases", case)
        if not os.path.isdir(dst):
            os.makedirs(dst)
            open(os.path.join(dst, "main.py"), "w").write(new if new else src)
            (rewritten if new else kept).append(case)

        with open(os.path.join(pol_dir, policy)) as f:
            target = find_target(json.load(f))
        base_yaml = open(os.path.join(BASE, "concepts", concepts)).read().rstrip("\n") + "\n"
        name = f"{os.path.splitext(concepts)[0]}__{os.path.splitext(policy)[0]}.yaml"
        if name not in made:
            text = base_yaml + (RECEIVE % (target, SOURCE_CALL) if target and new else "")
            open(os.path.join(HERE, "concepts", name), "w").write(text)
            made.add(name)
        out.append("\t".join([group, case, name, policy, expected, note]))
    open(os.path.join(HERE, "manifest.tsv"), "w").write("\n".join(out) + "\n")
    print(f"{len(rewritten)} programs read from the labelled source")
    if kept:
        print(f"{len(kept)} programs have no 'payload/message/data = \"...\"' line and were kept as they are "
              f"(edit by hand, or their asset cannot be bound):")
        for c in kept:
            print("  ", c)


main()