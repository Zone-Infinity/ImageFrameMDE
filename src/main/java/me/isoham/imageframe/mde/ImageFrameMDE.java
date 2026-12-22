// SPDX-FileCopyrightText: 2026 Soham Dokhale (iSoham, Zone-Infinity)
// SPDX-License-Identifier: GPL-3.0-or-later

package me.isoham.imageframe.mde;

import me.isoham.imageframe.mde.config.Config;
import me.isoham.imageframe.mde.config.StartupValidation;
import me.isoham.imageframe.mde.discord.DiscordService;
import me.isoham.imageframe.mde.listeners.CommandInterceptor;
import me.isoham.imageframe.mde.listeners.ReloadCommand;
import me.isoham.imageframe.mde.moderation.ModerationManager;
import me.isoham.imageframe.mde.storage.DatabaseManager;
import me.isoham.imageframe.mde.storage.RequestRepository;
import me.isoham.imageframe.mde.storage.URLRepository;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.Duration;
import java.util.logging.Level;

public final class ImageFrameMDE extends JavaPlugin {
    private DiscordService discordService;
    private DatabaseManager databaseManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        String rawToken = getConfig().getString("discord.token");
        long channelId = getConfig().getLong("discord.channel-id");

        Config config = new Config(this);

        if (StartupValidation.isWhitelistEmpty(config.getImageURLWhitelist())) {
            getLogger().warning(
                    "moderation.image-url-whitelist is empty; every image will be blocked."
            );
        }

        if (StartupValidation.areModeratorRestrictionsEmpty(
                config.getModeratorRoleIds(),
                config.getModeratorUserIds()
        )) {
            getLogger().warning(
                    "No moderator restrictions configured; anyone who can see the channel can moderate."
            );
        }

        boolean moderationUnavailable = false;

        if (!StartupValidation.isTokenConfigured(rawToken)) {
            getLogger().severe("Set discord.token in config.yml.");
            moderationUnavailable = true;
        }

        if (!moderationUnavailable) {
            String token = rawToken.trim();
            try {
                // Database Service
                databaseManager = new DatabaseManager(this);
                URLRepository urlRepository = new URLRepository(databaseManager.getConnection());
                RequestRepository requestRepository = new RequestRepository(databaseManager.getConnection());
                getLogger().info("Database initialized");

                // Moderation Manager
                ModerationManager moderationManager = new ModerationManager(this, urlRepository, requestRepository, config);
                moderationManager.loadStartupCaches();

                long cutoff = System.currentTimeMillis() - Duration.ofDays(30).toMillis(); // delete pending requests 30 days old
                requestRepository.deleteOldRequests(cutoff);

                // Discord Service
                discordService = new DiscordService(this, token, channelId, moderationManager, config);
                getLogger().info("Discord bot started.");

                // Register event listeners for new/updated images
                // getServer().getPluginManager().registerEvents(new ImageMapListener(), this);
                getServer().getPluginManager().registerEvents(
                        new CommandInterceptor(moderationManager, discordService, config),
                        this
                );
            } catch (Exception e) {
                getLogger().log(Level.SEVERE, "Failed to start moderation.", e);
                moderationUnavailable = true;
            }
        }

        if (moderationUnavailable) {
            getLogger().severe("Moderation is unavailable; ImageFrame commands will be blocked.");
            getServer().getPluginManager().registerEvents(
                    new CommandInterceptor(null, null, config, true),
                    this
            );
        }

        if (getCommand("mdereload") != null) {
            getCommand("mdereload").setExecutor(new ReloadCommand(config));
        }
    }

    @Override
    public void reloadConfig() {
        super.reloadConfig();
    }

    @Override
    public void onDisable() {
        if (discordService != null) {
            discordService.shutdown();
        }

        if (databaseManager != null) {
            try {
                databaseManager.close();
            } catch (Exception e) {
                getLogger().severe("Error while closing database : " + e.getLocalizedMessage());
            }
        }
    }

}
