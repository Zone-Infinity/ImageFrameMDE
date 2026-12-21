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
        │
        ▼
Image is downloaded (off the main thread) and its bytes are hashed
        │
        ├── Image already rejected ───────► blocked
        ├── Image already approved ───────► command runs normally
        └── Image never seen before
                │
                ▼
        Request posted to Discord (with the downloaded image + Approve / Reject buttons)
                │
                ├── Approve ─► image saved as approved; the URL is checked again and,
                │              if it still serves the same image, the player's command is re-run
                └── Reject ──► image saved as rejected; if it was approved earlier,
                               the created map is deleted
```

Decisions are stored per image **content** (a SHA-256 hash of the downloaded file), not per URL. Replacing the
file behind an approved URL doesn't get the new image past moderation, and an image only needs to be moderated
once for the whole server.

## Features

- Intercepts `/imageframe create`, `overlay` and `refresh` commands that include an image URL
- Discord moderation messages with image preview and one-click **Approve / Reject**
- Reversible decisions: rejecting a previously approved image deletes the map in-game
- Moderation by image content, so swapping the file behind an approved URL doesn't bypass it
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
3. Invite the bot to your server with permission to **View Channel**, **Send Messages**, **Embed Links** and
   **Attach Files** in the moderation channel.
4. Enable Developer Mode in Discord, right-click the channel, **Copy Channel ID**, and paste it into `discord.channel-id`.

## Configuration

```yaml
discord:
  token: TOKEN
  channel-id: 1234567890123456789

moderation:
  max-pending-requests-per-player: 3

  # Only URLs starting with one of these are accepted
  image-url-whitelist:
    - "https://cdn.discordapp.com"
    - "https://media.discordapp.net"
    - "https://textures.minecraft.net"

  content-hash:
    # Hosts (and their subdomains) moderated by URL instead of by image content.
    # Only add hosts whose URLs can never serve a different file.
    skip-hosts: []
    # Images larger than this are refused. Keep it under Discord's 10 MB upload limit
    # so moderators see the exact file that was hashed.
    max-download-size-mb: 8
    download-timeout-seconds: 10

messages:
  request:
    submitted: "&eYour image request was sent for moderation."
    already_pending: "&6This image is already awaiting moderation. Please wait."
    limit_reached: "&cYou have too many pending moderation requests."
    invalid_usage: "&cInvalid Usage"
  url:
    rejected: "&cThis image URL has been rejected by moderators."
  moderation:
    approved: "&aYour image request has been approved by a moderator."
    rejected: "&cYour image request was rejected by a moderator."
    not_whitelisted: "&cYour url type isn't whitelisted. Use a discord url."
  image:
    check_in_progress: "<gold>Your previous image is still being checked. Please wait."
    download_failed: "<red>Your image could not be downloaded for moderation. Check the URL and file size."
    changed: "<gold>The image at this URL is not the one that was approved. Run the command again to resubmit it."
```

## Commands & permissions

| Command      | Permission              | Default | Description                    |
|--------------|-------------------------|---------|--------------------------------|
| `/mdereload` | `imageframemde.reload`  | op      | Reload the configuration file  |

## Data storage

Everything lives in `plugins/ImageFrameMDE/database.db` (SQLite):

- **`urls`**: the final moderation decision for each image, keyed by the SHA-256 hash of the downloaded file
  (or of the URL, for hosts in `content-hash.skip-hosts`). URLs rejected before content hashing was added stay
  rejected; images approved by URL before then are moderated once more.
- **`requests`**: moderation request history. Finished requests older than 30 days are cleaned up on startup.

## Known limitations

These are tracked as issues, and help is welcome:

- ImageFrame downloads the image again itself after ImageFrameMDE has checked it, and has no API to accept
  the checked bytes instead. Swapping the file in the moment between those two downloads isn't caught.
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
