# Contributing to ImageFrameMDE

Thanks for wanting to help! This guide covers everything from setting up the project to getting your pull request merged.

## Ways to contribute

- **Report a bug** with the [bug report form](https://github.com/Zone-Infinity/ImageFrameMDE/issues/new/choose).
- **Suggest a feature** with the feature request form.
- **Fix something**: issues labelled [`good first issue`](https://github.com/Zone-Infinity/ImageFrameMDE/labels/good%20first%20issue)
  are a good place to start, and [`help wanted`](https://github.com/Zone-Infinity/ImageFrameMDE/labels/help%20wanted)
  issues are ones we'd especially like help with.
- **Improve the docs**: typo fixes and clearer explanations are always welcome.

Before you start on a larger change, comment on the issue (or open one) so we can agree on the approach.
That saves you from writing code that ends up not being merged.

## Development setup

### Prerequisites

- **JDK 21** for running Gradle. The project uses Gradle 8.8, which can't run on newer JDKs such as 25 (you'll
  get `Unsupported class file major version`). If several JDKs are installed, point `JAVA_HOME` at 21, for
  example `export JAVA_HOME=$(/usr/libexec/java_home -v 21)` on macOS, or pick JDK 21 as the Gradle JVM in your IDE.
- Git
- An IDE with Gradle support (IntelliJ IDEA is recommended)
- For testing in-game: a Minecraft **1.21.11** client, the ImageFrame plugin jar, and a Discord bot on a test server

### Build

```bash
git clone https://github.com/<your-username>/ImageFrameMDE.git
cd ImageFrameMDE
./gradlew build
```

The plugin jar is written to `build/libs/ImageFrameMDE-<version>.jar`. Dependencies (JDA, SQLite) are shaded and
relocated into it by the Shadow plugin.

### Run a local test server

The project uses [run-paper](https://github.com/jpenilla/run-task), which downloads and starts a Paper server for you:

```bash
./gradlew runServer
```

The first run creates a `run/` directory (it's git-ignored). Then:

1. Accept the EULA in `run/eula.txt` and restart.
2. Download [ImageFrame](https://www.spigotmc.org/resources/imageframe-load-images-on-maps-item-frames-support-gifs-map-markers-survival-friendly.106031/)
   and put it in `run/plugins/`.
3. Fill in `run/plugins/ImageFrameMDE/config.yml` with a **test** bot token and channel ID.
4. Run `./gradlew runServer` again and connect to `localhost`.

> ⚠️ Never commit a real bot token. If you leak one, reset it immediately in the Discord Developer Portal.

## Project layout

```
src/main/java/me/isoham/imageframe/mde/
├── ImageFrameMDE.java          Plugin entry point: wires everything together
├── config/                     config.yml access and player-facing messages
├── discord/                    JDA bot, moderation embeds and button handling
├── listeners/                  Bukkit listeners and commands (command interception, /mdereload)
├── moderation/                 ModerationManager: core approve/reject logic and caches
└── storage/                    SQLite connection, repositories, records and enums
src/main/resources/
├── config.yml                  Default configuration
└── plugin.yml                  Bukkit plugin descriptor
```

[AGENTS.md](AGENTS.md) explains the architecture and the threading rules in more detail. It's written for AI
coding agents, but it's a useful read for people too.

## Coding guidelines

- **Java 21**: records, switch expressions, text blocks and `var` are all fine.
- **4-space indentation**, braces on the same line, and a space after control-flow keywords (`if (`, not `if(`).
- **Stay on the main thread for Bukkit API calls.** JDA callbacks run on JDA's own threads, so wrap any Bukkit or
  ImageFrame calls in `Bukkit.getScheduler().runTask(plugin, ...)`.
- **Use the plugin logger** (`plugin.getLogger()`) instead of `printStackTrace()` or `System.out`.
- **Put player-facing text in config.** Add a new entry to `MessageConfig.Message` and to `config.yml` rather than
  hard-coding strings.
- **Always use `PreparedStatement`** for SQL. Never build a query by concatenating strings.
- **Don't change the database schema without a migration.** Existing servers already have `database.db`
  files, so a schema change needs a migration path.
- Keep pull requests focused: one fix or feature per PR.

## Commit messages

Write short, imperative, lowercase summaries, matching the existing history:

```
add url whitelisting
fix getURL function
intercept only for create, overlay and refresh commands
```

If it helps, add a body explaining *why*. Reference issues with `Fixes #12` so they close automatically.

## Pull request process

1. Fork the repo and create a branch from `main` (for example `fix/whitelist-host-check`).
2. Make your change and run `./gradlew build` to make sure it compiles.
3. **Test it in-game** with `./gradlew runServer` if it touches behaviour, and describe what you tested in the PR.
4. Update `README.md` and `config.yml` if you added or changed configuration, commands or permissions.
5. Open the PR and fill in the template.

Every PR is built automatically by the **Build** workflow. If the build fails, the check goes red. If it passes,
the plugin jar is attached to the workflow run as an artifact (open the **Checks** tab, then **Build**, then
**Artifacts**), so reviewers and testers can try your change without building it themselves.

A maintainer will review it. Please be patient, since this is a volunteer project. Once your PR is merged into
`main`, a snapshot build is published automatically to the
[`snapshot` release](https://github.com/Zone-Infinity/ImageFrameMDE/releases/tag/snapshot).

## Releasing (maintainers)

Everything is handled by `.github/workflows/build.yml`:

- **Merging to `main`** updates the `Latest Snapshot` pre-release.
- **Pushing a tag** publishes a versioned release with the jar attached and auto-generated release notes:

  ```bash
  git tag v1.1
  git push origin v1.1
  ```

  A tag with a hyphen (for example `v1.1-beta.1`) is published as a pre-release.

The version number is taken from the tag (`v1.1` becomes `1.1` in the jar name and in `plugin.yml`), so there's
nothing to edit before tagging. Snapshot and PR builds use `version` from `gradle.properties` plus the build
number (for example `1.0+build42`). After a release, bump that value to the next version you're working towards.

## Security issues

See [SECURITY.md](SECURITY.md).

## License

By contributing, you agree that your contributions will be licensed under the
[GNU General Public License v3.0](LICENSE) or later (`GPL-3.0-or-later`).

Start new Java files with the same SPDX header as the existing ones.
