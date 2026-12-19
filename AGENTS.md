# AGENTS.md

Guidance for AI coding agents (Claude Code, Codex, Copilot, Cursor, and others) working in this repository.
Human contributors should read [CONTRIBUTING.md](CONTRIBUTING.md) first. This file goes deeper on architecture and
pitfalls.

## What this project is

ImageFrameMDE is a Bukkit/Paper plugin (Java 21, Minecraft 1.21.11) that adds Discord-based moderation to the
[ImageFrame](https://github.com/LOOHP/ImageFrame) plugin. It intercepts `/imageframe create|overlay|refresh`
commands, holds back image URLs it hasn't seen before, posts them to a Discord channel with Approve/Reject buttons
(via JDA), and stores decisions in SQLite.

## Commands

```bash
./gradlew build        # compile and produce the shaded jar in build/libs/
./gradlew shadowJar    # same jar, without the rest of the build lifecycle
./gradlew runServer    # start a local Paper 1.21.11 test server in run/ (needs ImageFrame in run/plugins/)
```

There are no automated tests yet. At a minimum, verify that `./gradlew build` succeeds after every change.
Behaviour changes need manual in-game testing. Say so explicitly rather than claiming a change was verified.

## Architecture

```
ImageFrameMDE (JavaPlugin)
 ├─ Config / MessageConfig        reads config.yml; Message enum = config path + default text
 ├─ DatabaseManager               single SQLite Connection (WAL), creates tables
 │   ├─ URLRepository             table `urls`: hash → APPROVED/REJECTED decision
 │   └─ RequestRepository         table `requests`: per-request history and PENDING state
 ├─ ModerationManager             core logic: check(), createRequest(), approve(), reject()
 │                                in-memory caches: decision cache, pendingHashes, per-player pending counts
 ├─ DiscordService                JDA bot; sendModerationMessage() posts embed + buttons
 │   └─ ModerationButtonListener  button IDs are "approve:<requestId>" / "reject:<requestId>"
 └─ CommandInterceptor            PlayerCommandPreprocessEvent → parse URL → whitelist → check → cancel/allow
```

Request flow:

1. `CommandInterceptor` extracts the URL (`getURL`) and checks the whitelist. Unless the host is in
   `moderation.content-hash.skip-hosts`, it cancels the command and `ImageContentHasher` downloads the image off
   the main thread and SHA-256 hashes the **bytes**. The rest runs back on the main thread, and an approved
   command is re-run with `Bukkit.dispatchCommand` (which doesn't fire the preprocess event again). For skipped
   hosts, the **URL string** is hashed and the event is handled synchronously.
2. `ModerationManager.check(hash)` returns APPROVED (let the command through), REJECTED or PENDING (cancel), or
   UNKNOWN (cancel, create a request, and post to Discord).
3. When a moderator approves, the decision is saved and the player's original command is re-dispatched on the
   main thread (only if the player is online). For content-hashed URLs, the image is downloaded again first,
   and the command only runs if the hash still matches.
4. When a moderator rejects, the decision is saved. If the request had been approved before, the created
   ImageFrame map is deleted.

## Rules and pitfalls

- **Threading:** JDA event handlers run off the main server thread. Any Bukkit or ImageFrame API call coming from
  Discord code must go through `Bukkit.getScheduler().runTask(plugin, ...)`. Database calls currently run on
  whichever thread triggered them.
- **Shading:** JDA, OkHttp, Okio and Jackson are relocated under `me.isoham.imageframe.mde.libs.*` in
  `build.gradle`. If you add a runtime dependency, shade and relocate it too. Paper API and ImageFrame are
  `compileOnly`.
- **Database schema:** servers already have `database.db` files. Never edit the existing `CREATE TABLE` statements
  in a way that breaks them. Add migrations (for example `ALTER TABLE` guarded by a schema version) instead.
  Always use `PreparedStatement`.
- **Messages:** player-facing text belongs in `MessageConfig.Message` (path + default) and in
  `src/main/resources/config.yml`. Keep the two in sync.
- **Config keys:** the code reads `discord.token`, `discord.channel-id`,
  `moderation.max-pending-requests-per-player`, `moderation.image-url-whitelist` and
  `moderation.content-hash.{skip-hosts,max-download-size-mb,download-timeout-seconds}`. If you rename or add one,
  update `config.yml` and the README too.
- **Logging:** use `plugin.getLogger()`. Don't add new `printStackTrace()` calls (old ones are being removed).
- **Security-sensitive code:** `CommandInterceptor` and `ModerationManager` are the moderation boundary. Any
  change there must not open a way for a player to load an image without approval. Think about URL
  parsing tricks, command aliases, and the `refresh` subcommand.
- **Secrets:** never commit a Discord bot token. `config.yml` in resources must keep the `TOKEN` placeholder.
- **Scope:** keep changes focused on the task. Don't reformat unrelated files or bump dependency versions unless
  that's what you were asked to do.

## Style

Java 21 with 4-space indentation and same-line braces. Records for plain data, and switch expressions where they
read well. Commit messages are short, imperative and lowercase (`add url whitelisting`).
