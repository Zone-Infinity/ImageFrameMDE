// SPDX-FileCopyrightText: 2026 Soham Dokhale (iSoham, Zone-Infinity)
// SPDX-License-Identifier: GPL-3.0-or-later

package me.isoham.imageframe.mde.config;

import org.bukkit.plugin.java.JavaPlugin;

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

    public JavaPlugin getPlugin() {
        return plugin;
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

    public List<String> getModeratorRoleIds() {
        return readIdList("discord.moderator-role-ids");
    }

    public List<String> getModeratorUserIds() {
        return readIdList("discord.moderator-user-ids");
    }

    private List<String> readIdList(String path) {
        return plugin.getConfig().getStringList(path).stream()
                .filter(id -> id != null)
                .map(String::trim)
                .filter(id -> !id.isEmpty())
                .toList();
    }
}
