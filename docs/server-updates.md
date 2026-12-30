# Official installation and update boundaries

References checked on 2026-12-30 include the [server manual](https://support.hytale.com/hc/en-us/articles/45326769420827-Hytale-Server-Manual) and [authentication guide](https://support.hytale.com/hc/en-us/articles/45328341414043-Server-Provider-Authentication-Guide).

Run prepareHytaleBootstrap in a generated project. It creates a fresh bootstrap-* folder below the selected development instance and copies only the authorized server JAR. In a private terminal there, run `java -jar HytaleServer.jar --bootstrap` on Java 25. Complete `/auth login device` yourself through the official site. Use `/update download` to populate the disposable directory. Keep all login data private. Launch the resulting distribution with its official start.bat or start.sh. Do not stage inside a game install or an existing server.

Use `/update check` in an authenticated official layout. The ordinary development launch deliberately uses external files and lacks the updater layout. The preview cannot switch to a staged install automatically. Keep backups and test the copy with the matching assets and Java before changing HYTALE_HOME. Never assume a newer world can be safely opened by an older build. No download, rollback, automatic application or authenticated update was verified.
