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

[SETUP.md](SETUP.md) walks you through everything: JDK 21, building, creating a test Discord bot, running a local
server with `./gradlew runServer`, and the in-game testing checklist.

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

1. Fork the repo and create a **new branch** from `main` (for example `fix/whitelist-host-check`). Don't open PRs
   from your fork's `main` branch.
2. Make your change and run `./gradlew build` to make sure it compiles and the tests pass.
3. **Test it on a real server.** See below.
4. Update `README.md` and `config.yml` if you added or changed configuration, commands or permissions.
5. Make sure your branch is up to date with `main`. Merging requires a passing build on an up-to-date branch.
6. Open the PR and fill in the template.

Keep each PR to one fix or feature. If an issue has several parts, open a separate PR for each. Only commit
source files: no IDE settings (`.vscode/`, `.idea/`), build output (`bin/`, `build/`) or server files (`run/`).

### Testing is required

Every PR that changes behaviour must be tested **by you, by hand**, before it's reviewed:

- a real Paper server (`./gradlew runServer`),
- a real Minecraft client, where you check that the image actually shows up on the map,
- a real Discord bot on your own test server, where you click Approve and Reject yourself.

Unit tests are welcome, but they don't replace this, and neither do headless clients or mocked Discord calls.
[SETUP.md](SETUP.md#5-test-your-change-in-game) explains how, and has a checklist to run through. PRs that haven't
been tested this way will be sent back before review.

### Writing the description and replies

Keep your PR description and comments **short and in your own words**: what changed, why, and how you tested it.
A few lines is usually enough. Long generated write-ups are harder to review, not easier.

Using AI tools to help write code is fine, but you're responsible for the result: you need to understand every
line you submit and be able to explain it when asked.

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
