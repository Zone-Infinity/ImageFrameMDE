# Development setup and testing

This guide takes you from a fresh clone to testing your change on a real Minecraft server with a real Discord
bot. Read [CONTRIBUTING.md](CONTRIBUTING.md) for the rules about pull requests.

## 1. Prerequisites

- **JDK 21.** The build compiles with a Java 21 toolchain. If several JDKs are installed, point `JAVA_HOME` at 21
  (on macOS: `export JAVA_HOME=$(/usr/libexec/java_home -v 21)`), or choose JDK 21 as the Gradle JVM in your IDE.
- **Git**
- **An IDE with Gradle support.** IntelliJ IDEA is recommended. VS Code with the Java extensions works too.
- **Minecraft Java Edition 1.21.11**, with an account you can log in with
- **A Discord account** and a Discord server where you can add bots (create an empty one for testing)

You don't need to install Paper yourself: Gradle downloads it.

## 2. Build

Fork the repository on GitHub, then:

```bash
git clone https://github.com/<your-username>/ImageFrameMDE.git
cd ImageFrameMDE
./gradlew build
```

`build` compiles the plugin, runs the unit tests, and writes the plugin jar to `build/libs/ImageFrameMDE-<version>.jar`.
JDA and SQLite are shaded into the jar, so it needs nothing else at runtime besides ImageFrame.

### IntelliJ IDEA (recommended)

1. **File → Open** the project folder and let it import the Gradle project.
2. If the import fails with a Java version error, set **Settings → Build Tools → Gradle → Gradle JVM** to JDK 21.
3. Install the **Minecraft Development** plugin (**Settings → Plugins → Marketplace**). It adds Bukkit/Paper
   support, such as `plugin.yml` completion and inspections for event listeners. It's optional, but helpful.
4. Gradle tasks are in the **Gradle** tool window (the elephant icon on the right):
   - **Tasks → build → build** builds the jar and runs the tests.
   - **Tasks → run paper → runServer** starts the test server (see step 4 below). Right-click it and choose
     **Debug** to stop at breakpoints in the plugin's code.

### VS Code

Install the **Extension Pack for Java** and the **Gradle for Java** extensions, then open the folder. The Java
extension writes `bin/` and `.vscode/` folders. Both are ignored by git, so never commit them.

## 3. Create a test Discord bot

Use a test bot and a test Discord server, never a real community's.

1. Go to the [Discord Developer Portal](https://discord.com/developers/applications), click **New Application**,
   and open the **Bot** page.
2. Click **Reset Token** and copy the token. You'll paste it into the config in step 4. No privileged intents are
   needed.
3. Open **OAuth2 → URL Generator**, tick the `bot` scope, then the **View Channel**, **Send Messages** and
   **Embed Links** permissions. Open the generated URL and add the bot to your test server.
4. In Discord, enable **Settings → Advanced → Developer Mode**. Right-click the channel the bot should post in and
   click **Copy Channel ID**.

> ⚠️ Never commit a bot token, and never paste one into an issue or PR. If one leaks, reset it right away in the
> Developer Portal.

## 4. Run a local test server

ImageFrameMDE is a plugin for [Paper](https://papermc.io/), a Minecraft server. You don't need to download Paper
yourself. The [run-paper](https://github.com/jpenilla/run-task) Gradle plugin does it for you:

```bash
./gradlew runServer
```

This builds the plugin and starts a Paper 1.21.11 server in `run/` (ignored by git) with the plugin installed.
On the first run:

1. The server stops right away. Set `eula=true` in `run/eula.txt`.
2. Download [ImageFrame](https://www.spigotmc.org/resources/imageframe-load-images-on-maps-item-frames-support-gifs-map-markers-survival-friendly.106031/)
   and put the jar in `run/plugins/`.
3. Run `./gradlew runServer` again. ImageFrameMDE creates `run/plugins/ImageFrameMDE/config.yml`. It logs an error
   because the token is still the `TOKEN` placeholder. That's expected.
4. Stop the server (`stop` in the console). Fill in `discord.token` and `discord.channel-id` in that config.
5. Run `./gradlew runServer` again. The log should show the plugin enabling without errors.
6. Start Minecraft 1.21.11, connect to `localhost`, and give yourself operator from the server console:
   `op <your-name>`.

Every time you change code, stop the server and run `./gradlew runServer` again to load the new jar. Don't use
`/reload`: it doesn't reload Paper plugins reliably.

### Using your own Paper server instead

If you'd rather run a separate server folder:

1. Download Paper **1.21.11** from [papermc.io/downloads/paper](https://papermc.io/downloads/paper) into an empty
   folder.
2. Start it once with `java -jar paper-1.21.11-<build>.jar --nogui`, accept the EULA in `eula.txt`, and start it
   again.
3. Put the ImageFrame jar and `build/libs/ImageFrameMDE-<version>.jar` (from `./gradlew build`) in its `plugins/`
   folder.
4. Continue from step 3 of the list above, using that folder's `plugins/ImageFrameMDE/config.yml`.

After each code change, run `./gradlew build` again, copy the new jar over the old one, and restart the server.

### Getting test image URLs

The default whitelist accepts Discord CDN URLs. Upload an image to any channel in your test Discord server,
open it, and use **Copy Link**. You get a `https://cdn.discordapp.com/...` URL you can use in-game.

## 5. Test your change in-game

**Every PR that changes behaviour must be tested this way before review:** a real server, a real Minecraft
client, and the real Discord bot, with the buttons clicked by hand. Unit tests are welcome, but they don't replace
this. Headless or scripted clients don't count either: they can't show whether the image actually appears on the
map.

First, test what your PR changes, including the edge cases. Then run through this checklist, so you know nothing
else broke:

| # | Do this | Expect this |
|---|---------|-------------|
| 1 | `/imageframe create test1 <new url> 1 1` | Chat says the request was sent. A message with the image preview and **Approve** / **Reject** buttons appears in Discord. No map yet. |
| 2 | Click **Approve** | Chat says it was approved, the command runs, and the map shows the image. |
| 3 | `/imageframe create test2 <same url> 1 1` | The command runs right away, with no new Discord message. |
| 4 | Submit a different URL, then click **Reject** | Chat says it was rejected. Running the command again is blocked, with no new Discord message. |
| 5 | Click **Reject** on the request you approved in step 2 | The map from step 2 is deleted. |
| 6 | Use a URL from a host that isn't whitelisted, for example `https://example.com/a.png` | Blocked with the "not whitelisted" message. |
| 7 | Submit the same new URL twice before deciding | The second time, chat says it's already awaiting moderation. |
| 8 | Submit 4 different new URLs without deciding | The 4th is refused (the default limit is 3). |
| 9 | Change a message in the config, then run `/mdereload` | The new text is used. |
| 10 | Restart the server, then repeat step 3 | Decisions survive the restart. |

If your change touches `/imageframe overlay` or `/imageframe refresh`, test those commands too.

### Writing it up

In the PR's **How was it tested?** section, list what you tested and what happened. A few lines are enough:

```
- Approved and rejected a new Discord CDN image: map created / command blocked as expected
- https://cdn.discordapp.com.evil.example/a.png is now blocked as not whitelisted
- Checklist 1–10 passed
```

If you couldn't test something, say exactly what and why, so a maintainer can test it before merging.

## Testing someone else's PR

Check out the PR and run the server as usual. With the [GitHub CLI](https://cli.github.com/):

```bash
gh pr checkout <number>
./gradlew runServer
```

Your `run/` folder (world, ImageFrame jar and config) is kept between branches, so there's nothing to set up again.
