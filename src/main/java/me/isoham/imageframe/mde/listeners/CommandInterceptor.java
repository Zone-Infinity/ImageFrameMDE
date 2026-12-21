// SPDX-FileCopyrightText: 2026 Soham Dokhale (iSoham, Zone-Infinity)
// SPDX-License-Identifier: GPL-3.0-or-later

package me.isoham.imageframe.mde.listeners;

import me.isoham.imageframe.mde.config.Config;
import me.isoham.imageframe.mde.config.MessageConfig;
import me.isoham.imageframe.mde.discord.DiscordService;
import me.isoham.imageframe.mde.moderation.ImageContentHasher;
import me.isoham.imageframe.mde.moderation.ModerationManager;
import me.isoham.imageframe.mde.storage.URLStatus;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandException;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.jspecify.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;


/**
 * Intercepts the following commands:
 * /imageframe create <name> <url> <width> <height> - Create a new image map
 * /imageframe create <name> <url> selection - Create a new image map and put it directly in your selected item frames
 * /imageframe create <name> <url> <width> <height> combined - Create a new image map and get its Combined ImageMap item
 * /imageframe overlay <name> <url> - Create a new image map that adds an overlay on a Minecraft Vanilla map you are holding
 * /imageframe overlay <name> <url> selection - Create a new image map that adds an overlay on a Minecraft Vanilla map in your selected item frames
 * <p>
 * If url present then sure:
 * /imageframe refresh [optional:image_name] [optional:new_url] - Refresh a map you've created from source url
 */

public class CommandInterceptor implements Listener {
    private final JavaPlugin plugin;
    private final ModerationManager moderationManager;
    private final DiscordService discordService;
    private final ImageContentHasher contentHasher;
    private final Config config;

    // Players whose image is currently being downloaded, to stop one player starting many downloads.
    private final Set<UUID> checksInProgress = ConcurrentHashMap.newKeySet();

    public CommandInterceptor(JavaPlugin plugin, ModerationManager moderationManager, DiscordService discordService,
                              ImageContentHasher contentHasher, Config config) {
        this.plugin = plugin;
        this.moderationManager = moderationManager;
        this.discordService = discordService;
        this.contentHasher = contentHasher;
        this.config = config;
    }

    @EventHandler
    public void onCommand(PlayerCommandPreprocessEvent event) {
        String message = event.getMessage().trim();
        Player player = event.getPlayer();

        if (!message.regionMatches(true, 0, "/imageframe", 0, 11)) {
            return;
        }

        String[] args = message.split("\\s+");

        if (args.length < 2) {
            return;
        }

        if(!List.of("create","overlay", "refresh").contains(args[1].toLowerCase())) {
            return;
        }

        String url = getURL(args);
        if (url == null) {
            event.setCancelled(true);
            player.sendMessage(config.getMessages().get(MessageConfig.Message.INVALID_USAGE));
            return;
        }

        if (!isWhitelisted(url)) {
            event.setCancelled(true);
            player.sendMessage(config.getMessages().get(MessageConfig.Message.URL_NOT_WHITELISTED));
            return;
        }

        String urlHash = ImageContentHasher.sha256(url.getBytes(StandardCharsets.UTF_8));

        if (!contentHasher.requiresContentHash(url)) {
            // Host is trusted to never change the content behind a URL: moderate by URL.
            if (!moderate(player, message, url, urlHash, null)) {
                event.setCancelled(true);
            }
            return;
        }

        // The file behind a URL can change after approval, so the decision is made on the
        // downloaded bytes. The command is held back and re-run once the image is checked.
        event.setCancelled(true);

        // Decisions made before content hashing were stored by URL. Keep honouring rejections.
        if (moderationManager.check(urlHash) == URLStatus.REJECTED) {
            player.sendMessage(config.getMessages().get(MessageConfig.Message.URL_REJECTED));
            return;
        }

        UUID uuid = player.getUniqueId();
        if (!checksInProgress.add(uuid)) {
            player.sendMessage(config.getMessages().get(MessageConfig.Message.IMAGE_CHECK_IN_PROGRESS));
            return;
        }

        contentHasher.download(url).whenComplete((image, error) ->
                Bukkit.getScheduler().runTask(plugin, () -> {
                    checksInProgress.remove(uuid);

                    if (!player.isOnline()) {
                        return;
                    }

                    if (error != null) {
                        plugin.getLogger().warning("Could not download image " + url + " for " + player.getName()
                                + ": " + ImageContentHasher.unwrap(error).getMessage());
                        player.sendMessage(config.getMessages().get(MessageConfig.Message.IMAGE_DOWNLOAD_FAILED));
                        return;
                    }

                    if (moderate(player, message, url, image.hash(), image.bytes())) {
                        // dispatchCommand doesn't fire PlayerCommandPreprocessEvent, so this isn't intercepted again.
                        try {
                            Bukkit.dispatchCommand(player, message.substring(1));
                        } catch (CommandException e) {
                            plugin.getLogger().log(Level.SEVERE,
                                    "Failed to dispatch approved image command for player " + player.getName(), e);
                        }
                    }
                })
        );
    }

    /**
     * Applies the moderation decision for {@code hash}. Returns true if the command may run.
     * Otherwise the player is told why, and a new moderation request is created if needed.
     *
     * @param image the downloaded image to show moderators, or null to let Discord preview the URL
     */
    private boolean moderate(Player player, String message, String url, String hash, byte @Nullable [] image) {
        URLStatus status = moderationManager.check(hash);

        switch (status) {
            case APPROVED -> {
                return true;
            }

            case REJECTED -> player.sendMessage(config.getMessages().get(MessageConfig.Message.URL_REJECTED));

            case PENDING -> player.sendMessage(config.getMessages().get(MessageConfig.Message.REQUEST_ALREADY_PENDING));

            case UNKNOWN -> {
                String requestId = moderationManager.createRequest(
                        player,
                        message,
                        url,
                        hash
                );

                if (requestId == null) {
                    player.sendMessage(config.getMessages().get(MessageConfig.Message.REQUEST_LIMIT_REACHED));
                    return false;
                }

                discordService.sendModerationMessage(
                        requestId,
                        player.getName(),
                        message,
                        url,
                        image
                );

                player.sendMessage(config.getMessages().get(MessageConfig.Message.REQUEST_SUBMITTED));
            }
        }

        return false;
    }

    // Gets the url and also validates command partially
    private static @Nullable String getURL(String[] args) {
        if (args.length < 4) {
            return null;
        }

        String sub = args[1].toLowerCase();

        return switch (sub) {
            case "create" -> {
                // /imageframe create <name> <url> selection
                if (args.length == 5 && args[4].equalsIgnoreCase("selection")) {
                    yield args[3];
                }

                // /imageframe create <name> <url> <width> <height> [options]
                if (args.length >= 6) {
                    yield args[3];
                }

                yield null;
            }

            case "overlay", "refresh" -> args[3];
            default -> null;
        };
    }

    public boolean isWhitelisted(String url) {
        for (String prefix : config.getImageURLWhitelist()) {
            if (url.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }
}