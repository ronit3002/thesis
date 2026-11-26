# Flask tutorial app "flaskr" (pallets/flask, examples/tutorial), commit 49943b5 (2026-10-30)

`flaskr` = the four Python files of the official Flask tutorial, unmodified
(templates and schema.sql left out, they are not Python).

    python3 make_concepts.py flaskr
    flaskr --concepts-yaml concepts_author_<folder>.yaml --policy-file pc4-user-author.json --verbose --trace
    flaskr --concepts-yaml concepts_login_<folder>.yaml  --policy-file pc4-user-author.json --verbose --trace

Labels
- Receive: the parameter `id` of update(id) (blog.py:88) and delete(id) (blog.py:115), by location
- Store:   every `db.execute(...)` (by name); binding keeps only those that carry the post id
- author run: CheckUser on `get_post(...)` (it aborts with 403 if the user is not the author)
- login run:  CheckUser on `g.user is None` (auth.py:24, a comparison, by location),
              Proceed on `view(**kwargs)` (auth.py:27) inside the login_required decorator

Expected sinks: blog.py:104 (UPDATE) and blog.py:123 (DELETE) bound; all other db.execute NOT_APPLICABLE.

| Run    | 104 UPDATE in update() | 123 DELETE in delete() | Why |
|--------|------------------------|------------------------|-----|
| author | SATISFIED | SATISFIED | get_post(id) runs first. In delete() its result is not used, but get_post calls abort(), so it is not an ignored guard (callee aborts). |
| login  | SATISFIED | SATISFIED | via the decorator check: login_required is defined in auth.py, the comparison runs before view(**kwargs) |

Also interesting
- The views also carry @bp.route(...). Its definition is in Flask, not in the analysed code.
  In the login run this must not hide the result of login_required.
- create() (blog.py:76) has no author check and needs none (new post); it is not bound because
  it does not use an existing post id.

## Negative controls (mutations of delete(), line numbers unchanged)

    python3 make_concepts.py mut_no_author_check
    mut_no_author_check --concepts-yaml concepts_author_<folder>.yaml --policy-file pc4-user-author.json --verbose --trace

    python3 make_concepts.py mut_no_login
    mut_no_login --concepts-yaml concepts_login_<folder>.yaml --policy-file pc4-user-author.json --verbose --trace

(make_concepts.py writes concepts_author_<folder>.yaml and concepts_login_<folder>.yaml; the location labels
only match the folder they were written for.)

| Folder               | Change in delete()          | Run    | Correct  | Expected from the tool |
|----------------------|-----------------------------|--------|----------|------------------------|
| mut_no_author_check  | get_post(id) removed        | author | VIOLATED | UNDECIDABLE (login_required has no Proceed label in this run, route is external) |
| mut_no_login         | @login_required removed     | login  | VIOLATED | UNDECIDABLE (only @bp.route left, which is external) |

update() is unchanged in both and should stay SATISFIED.
If the tool says UNDECIDABLE where VIOLATED is correct, the decorator step is too cautious:
any decorator it cannot check blocks a VIOLATED.
