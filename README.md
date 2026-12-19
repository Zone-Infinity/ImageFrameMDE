# ImageFrameMDE

**ImageFrame Moderation on Discord Extension**: let Discord moderators approve player images before they show up in your Minecraft world.

[![Ask DeepWiki](https://deepwiki.com/badge.svg)](https://deepwiki.com/Zone-Infinity/ImageFrameMDE)
[![License: GPL v3 or later](https://img.shields.io/badge/License-GPLv3%2B-blue.svg)](LICENSE)

> This is an unofficial addon for ImageFrame.

[ImageFrame](https://www.spigotmc.org/resources/imageframe-load-images-on-maps-item-frames-support-gifs-map-markers-survival-friendly.106031/)
lets players load any image from a URL onto maps and item frames. On a public server, that means anyone can put
anything on your walls. ImageFrameMDE closes that gap: every new image URL is held back and sent to a Discord
channel, where moderators approve or reject it with one click. Only approved images ever load in-game.

## How it works

```
Player runs /imageframe create art <url> 2 2
        │
        ▼
ImageFrameMDE intercepts the command
        │
        ├── URL host not whitelisted ─────► blocked
        ├── URL already rejected ─────────► blocked
        ├── URL already approved ─────────► command runs normally
        └── URL never seen before
                │
                ▼
        Request posted to Discord (with image preview + Approve / Reject buttons)
                │
                ├── Approve ─► URL saved as approved, player's command is re-run
                └── Reject ──► URL saved as rejected; if it was approved earlier,
                               the created map is deleted
```

Decisions are stored per URL, so an image only needs to be moderated once for the whole server.

## Features

- Intercepts `/imageframe create`, `overlay` and `refresh` commands that include an image URL
- Discord moderation messages with image preview and one-click **Approve / Reject**
- Reversible decisions: rejecting a previously approved image deletes the map in-game
- URL host whitelist (Discord CDN and Minecraft textures by default)
- Per-player limit on pending requests
- Customisable player messages with `&` colour codes
- SQLite storage, so no external database is needed

## Requirements

| Requirement | Version                 |
|-------------|-------------------------|
| Server      | Paper 1.21.11           |
| Java        | 21                      |
| ImageFrame  | 1.8.7.4 or newer        |
| Discord     | A bot token and a text channel the bot can post in |

## Installation

1. Download the latest jar from [Releases](https://github.com/Zone-Infinity/ImageFrameMDE/releases).
   Pick the newest versioned release (for example `v1.1`). If you want the very latest changes, the
   `Latest Snapshot` pre-release is rebuilt on every commit to `main`, but it may be less stable.
2. Put it in your server's `plugins/` folder, next to ImageFrame.
3. Start the server once to generate `plugins/ImageFrameMDE/config.yml`.
4. Fill in your Discord bot token and moderation channel ID.
5. Restart the server.

### Setting up the Discord bot

1. Create an application at the [Discord Developer Portal](https://discord.com/developers/applications) and add a bot.
2. Copy the bot token into `discord.token`.
3. Invite the bot to your server with permission to **View Channel**, **Send Messages** and **Embed Links** in the
   moderation channel.
4. Enable Developer Mode in Discord, right-click the channel, **Copy Channel ID**, and paste it into `discord.channel-id`.
5. Optionally set `discord.moderator-role-ids` (and/or `discord.moderator-user-ids`) to restrict who can use the Approve and Reject buttons. If both lists are empty, anyone who can see the channel can moderate.

When the bot token, database, channel or bot permissions are invalid, the plugin stays enabled but blocks all ImageFrame `create`, `overlay` and `refresh` commands with a "moderation is unavailable" message.

## Configuration

```yaml
discord:
  token: TOKEN
  channel-id: 1234567890123456789
  # Role IDs allowed to approve/reject. Empty = anyone who can see the channel
  moderator-role-ids: []
  # Optional user IDs allowed to approve/reject
  moderator-user-ids: []

moderation:
  max-pending-requests-per-player: 3

  # Only URLs starting with one of these are accepted
  image-url-whitelist:
    - "https://cdn.discordapp.com"
    - "https://media.discordapp.net"
    - "https://textures.minecraft.net"

messages:
  request:
    submitted: "&eYour image request was sent for moderation."
    send_failed: "&cYour image request could not be sent for moderation. Moderation may be unavailable."
    already_pending: "&6This image is already awaiting moderation. Please wait."
    limit_reached: "&cYou have too many pending moderation requests."
    invalid_usage: "&cInvalid Usage"
  url:
    rejected: "&cThis image URL has been rejected by moderators."
  moderation:
    approved: "&aYour image request has been approved by a moderator."
    rejected: "&cYour image request was rejected by a moderator."
    unavailable: "&cImage moderation is currently unavailable. Please try again later."
    not_whitelisted: "&cYour url type isn't whitelisted. Use a discord url."
```

## Commands & permissions

| Command      | Permission              | Default | Description                    |
|--------------|-------------------------|---------|--------------------------------|
| `/mdereload` | `imageframemde.reload`  | op      | Reload the configuration file  |

## Data storage

Everything lives in `plugins/ImageFrameMDE/database.db` (SQLite):

- **`urls`**: the final moderation decision for each image URL (keyed by its SHA-256 hash).
- **`requests`**: moderation request history. Finished requests older than 30 days are cleaned up on startup.

## Known limitations

These are tracked as issues, and help is welcome:

- Some CDNs let the file behind a URL change, so a previously approved URL can later serve a different image.
- If a request is approved while the player is offline, their command isn't re-run and they aren't notified.

See the [open issues](https://github.com/Zone-Infinity/ImageFrameMDE/issues) for the full list.

## Contributing

Contributions are very welcome! Start with [CONTRIBUTING.md](CONTRIBUTING.md) and [SETUP.md](SETUP.md), and look for issues labelled
[`good first issue`](https://github.com/Zone-Infinity/ImageFrameMDE/labels/good%20first%20issue).
See [SECURITY.md](SECURITY.md) for reporting security problems.

## Built with

- [ImageFrame](https://github.com/LOOHP/ImageFrame) by LOOHP
- [JDA (Java Discord API)](https://github.com/discord-jda/JDA)
- [SQLite JDBC](https://github.com/xerial/sqlite-jdbc)

## License

Copyright © 2026 Soham Dokhale (iSoham, Zone-Infinity)

ImageFrameMDE is free software, licensed under the [GNU General Public License v3.0](LICENSE) or (at your option)
any later version (`GPL-3.0-or-later`). It comes with no warranty.
