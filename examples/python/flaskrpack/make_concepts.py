"""Writes two concepts files for the Flask tutorial app (flaskr). Location labels need absolute paths.

    python3 make_concepts.py flaskr

concepts_author.yaml : the guard is get_post(id), which aborts with 403 if the user is not the author
concepts_login.yaml  : the guard is the login_required decorator (g.user is None -> redirect)
"""
import sys, os
root = os.path.abspath(sys.argv[1])
blog, auth = os.path.join(root, "blog.py"), os.path.join(root, "auth.py")
assert os.path.isfile(blog) and os.path.isfile(auth)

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
loc = lambda f, r: f'''    location:
      file: "{f}"
      region: "{r}"'''
fqn = lambda n: f'''    signature:
      fqn: "{n}"'''
asset = '\n            asset: "http://example.com/ids/data/blog-post"'

common = ""
# the post that is changed: the id parameter of update(id) and delete(id)
common += entry("BlogPost", "Receive", "Id of the post that is changed", loc(blog, "88:12-88:14"), asset)
common += entry("BlogPost", "Receive", "Id of the post that is changed", loc(blog, "115:12-115:14"), asset)
# every db.execute(...) is a possible sink; binding keeps only those that carry the post id
common += entry("Database", "Store", "Writes to the database", fqn("db.execute"))

author = common + entry("AuthorCheck", "CheckUser", "Aborts with 403 if the user is not the author",
                        fqn("get_post"))
login = common
login += entry("LoginCheck", "CheckUser", "Checks that a user is logged in", loc(auth, "24:12-24:26"))
login += entry("Decorator", "Proceed", "Calls the decorated view", fqn("view"))

tag = os.path.basename(root.rstrip("/"))
open(f"concepts_author_{tag}.yaml", "w").write("concepts:\n" + author)
open(f"concepts_login_{tag}.yaml", "w").write("concepts:\n" + login)
print(f"wrote concepts_author_{tag}.yaml, concepts_login_{tag}.yaml")
