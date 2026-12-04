# Security Policy

ImageFrameMDE is a moderation tool, so anything that lets a player get an image into the game **without
moderator approval** counts as a security issue. That includes whitelist bypasses, command parsing tricks,
and ways to change an image after it was approved.

## Supported versions

Only the latest build from `main` (the
[`snapshot` release](https://github.com/Zone-Infinity/ImageFrameMDE/releases/tag/snapshot)) receives fixes.

## Reporting a vulnerability

Open a [GitHub issue](https://github.com/Zone-Infinity/ImageFrameMDE/issues/new/choose) using the bug report form,
and add the `security` label if you can. Please include:

- what a player can do that they shouldn't be able to
- the exact commands or URLs needed to reproduce it
- the plugin build number, and your ImageFrame and server versions

**Exceptions: report these privately** through
[GitHub private vulnerability reporting](https://github.com/Zone-Infinity/ImageFrameMDE/security/advisories/new)
instead of a public issue:

- anything that could leak a server's **Discord bot token** or other credentials
- anything that allows code execution on the server or SQL injection into the database

We'll acknowledge reports as quickly as we can. Please give us a reasonable amount of time to release a fix before
you share exploit details publicly.

## For server owners

- Keep your bot token secret. If it leaks, reset it in the Discord Developer Portal right away.
- Keep the URL whitelist as short as possible.
- Restrict who can see the moderation channel to people you trust as moderators.
