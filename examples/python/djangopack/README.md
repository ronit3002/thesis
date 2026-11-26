# Django admin (django/django, django/contrib/admin/options.py), commit c67d872 (2026-11-19)

original/                  options.py, unmodified (the ModelAdmin class: add/change/delete views)
mut_no_delete_permission/  same, _delete_view without the has_delete_permission check (MUTATION)

Labels (by name, all methods called on self):
- Receive (asset .../789): self.save_form, self.get_object
- Store: self.save_model     Process: self.delete_model
- CheckUser: self.has_add_permission, self.has_change_permission,
             self.has_view_or_change_permission, self.has_delete_permission
- Log: self.log_addition, self.log_change, self.log_deletions

## Expected

| Sink | View | 1 permission | 2 log | 3 mutation |
|------|------|--------------|-------|------------|
| 2152 save_model | add/change form (_changeform_view) | SATISFIED (add: has_add_permission, change: has_change_permission) | SATISFIED (log_addition / log_change after) | SATISFIED |
| 2305 save_model | list_editable (_save_formset, inside a loop, guard with continue) | SATISFIED | SATISFIED | SATISFIED |
| 2545 delete_model (2544 in mutation) | _delete_view | SATISFIED (has_delete_permission) | VIOLATED: log_deletions runs BEFORE delete_model | VIOLATED |

The VIOLATED in run 2 is correct by the rule "log after use", but the deletion is logged,
just before it happens (afterwards the object would be gone). Whether that satisfies the
policy is a question of how "after" is read.
