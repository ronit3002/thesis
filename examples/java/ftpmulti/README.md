# Apache FtpServer, six commands, combined policies (commit 3865deb, core module)

original/  core/src/main/java, unmodified
mutated/   same, with two changes (marked MUTATION):
           DELE.java: permission check isRemovable() removed
           STOR.java: LOG.info("File uploaded ...") removed

Commands checked (command/impl): RETR (download), STOR (upload), DELE (delete file),
RMD (remove directory), MKD (make directory), RNTO (rename). Each looks up the file,
checks the user's permission (early return), does the operation and logs it.

Labels (by name, concepts.yaml):
- Receive (asset ftp-file): session.getFileSystemView().getFile(...)
- CheckUser: file.isReadable / file.isWritable / file.isRemovable / toFile.isWritable
  (isWritable/isRemovable call user.authorize(new WriteRequest(...)); isReadable is the OS file permission)
- sinks: dataConnection.transferToClient (Send), dataConnection.transferFromClient (Store),
  file.delete (Process), file.mkdir (Store), frFile.move (Process)
- Log: LOG.info / this.LOG.info (LOG is an instance field, so the source name has "this.")
- Receive also on openInputStream(...) in RETR (the file object does not reach the stream through it)

Policies (one ODRL policy each, decomposed into several plan parts):
- policyA-user-log.json:          constraint user (dominating_guard CheckUser) + duty log (following_op Log)
- policyB-user-log-interval.json: as A + dateTime interval (two dominating_guard CheckDateTime parts)

## Expected, policy A (sink line: original / mutated)

| Command | Sink | user part | log part (original) | mutated |
|---------|------|-----------|---------------------|---------|
| RETR | transferToClient 169 | SATISFIED | SATISFIED | unchanged |
| STOR | transferFromClient 148 | SATISFIED | SATISFIED | log: VIOLATED |
| DELE | file.delete() 102 / 97 | SATISFIED | VIOLATED (*) | user: VIOLATED |
| RMD  | file.delete() 113 | SATISFIED | VIOLATED (*) | unchanged |
| MKD  | file.mkdir() 102 | SATISFIED | VIOLATED (*) | unchanged |
| RNTO | frFile.move() 131 | SATISFIED | VIOLATED (*) | unchanged |

(*) The operation is the condition of an if: `if (file.delete()) { ... LOG.info ... } else { error reply }`.
On the else path the operation failed, nothing was deleted, and nothing is logged. The check only
sees that the call ran, so it reports a path without a log. Correct by the rule, a false alarm in fact.

Policy A verdict: VIOLATED (from the (*) rows), in both runs.

## Expected, policy B

The interval parts have no CheckDateTime label anywhere: VIOLATED on every sink ("no guard").
Policy B verdict: VIOLATED, although the user part is SATISFIED everywhere. This shows how the
parts are combined: any VIOLATED part makes the policy VIOLATED.
