# Apache FtpServer (apache/mina-ftpserver), core module, commit 3865deb (2024-12-26)

`java` = core/src/main/java, unmodified. Focus: command/impl/RETR.java (download).

    python3 make_concepts.py java

All labels are by location in RETR.java:
- 166  openInputStream(session, file, skipLen)                         Receive (asset .../789 = pc15 target)
- 169  dataConnection.transferToClient(session.getFtpletSession(), is)  Send (sink)
- 176  LOG.info("File downloaded {}", fileName)                         Log
- 119  file.isReadable()  (early return)                                CheckRole / CheckUser (for later)

following_op: after the sink, a Log must follow on all paths.
- success path: transfer -> is.close() -> LOG.info  -> logged
- if transferToClient or is.close() throws: catch block -> LOG.debug only (not labelled)
Expected: VIOLATED ("some paths without log") if the graph has edges from the call into the
catch blocks; SATISFIED if exceptions are not modelled. Either result is informative.
Real code: a failed download is only logged at debug level.

## Run 2 (later): permission check before the download

file.isReadable() returns early before the transfer -> dominating_guard should be SATISFIED.
Note: isReadable() is NativeFtpFile -> file.canRead(), the operating system's permission,
not a user/role check. Write access (STOR) uses user.authorize(new WriteRequest(...)).
