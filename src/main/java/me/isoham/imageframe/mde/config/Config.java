// SPDX-FileCopyrightText: 2026 Soham Dokhale (iSoham, Zone-Infinity)
// SPDX-License-Identifier: GPL-3.0-or-later

package me.isoham.imageframe.mde.config;

import org.bukkit.plugin.java.JavaPlugin;

import java.time.Duration;
import java.util.List;

public class Config {

    private final JavaPlugin plugin;
    private final MessageConfig messages;

    public Config(JavaPlugin plugin) {
        this.plugin = plugin;
        this.messages = new MessageConfig(plugin);

        load();
    }

    private void load() {
        // FileConfiguration config = plugin.getConfig();

        // Nothing right now :)
    }

    public void reload() {
        plugin.reloadConfig();
        load();
    }

    public MessageConfig getMessages() {
        return messages;
    }

    public List<String> getImageURLWhitelist() {
        return plugin.getConfig().getStringList("moderation.image-url-whitelist");
    }

    public int getMaxPendingRequestsPerPlayer() {
        return plugin.getConfig().getInt("moderation.max-pending-requests-per-player", 3);
    }

    public List<String> getContentHashSkipHosts() {
        return plugin.getConfig().getStringList("moderation.content-hash.skip-hosts");
    }

    public long getMaxImageDownloadBytes() {
        int megabytes = plugin.getConfig().getInt("moderation.content-hash.max-download-size-mb", 8);
        return Math.max(1, megabytes) * 1024L * 1024L;
    }

    public Duration getImageDownloadTimeout() {
        int seconds = plugin.getConfig().getInt("moderation.content-hash.download-timeout-seconds", 10);
        return Duration.ofSeconds(Math.max(1, seconds));
    }
}