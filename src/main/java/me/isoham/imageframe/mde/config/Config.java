// SPDX-FileCopyrightText: 2026 Soham Dokhale (iSoham, Zone-Infinity)
// SPDX-License-Identifier: GPL-3.0-or-later

package me.isoham.imageframe.mde.config;

import me.isoham.imageframe.mde.moderation.ImageHostWhitelist;

import org.bukkit.configuration.Configuration;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.logging.Logger;

public class Config {

    static final String IMAGE_HOST_WHITELIST = "moderation.image-host-whitelist";
    static final String LEGACY_IMAGE_URL_WHITELIST = "moderation.image-url-whitelist";

    private final JavaPlugin plugin;
    private final MessageConfig messages;

    private volatile Set<String> imageHostWhitelist = Set.of();

    public Config(JavaPlugin plugin) {
        this.plugin = plugin;
        this.messages = new MessageConfig(plugin);

        load();
    }

    private void load() {
        imageHostWhitelist = readImageHostWhitelist(plugin.getConfig(), plugin.getLogger());
    }

    public void reload() {
        plugin.reloadConfig();
        load();
    }

    public MessageConfig getMessages() {
        return messages;
    }

    /**
     * Lower-cased host names that image URLs may point to.
     */
    public Set<String> getImageHostWhitelist() {
        return imageHostWhitelist;
    }

    public int getMaxPendingRequestsPerPlayer() {
        return plugin.getConfig().getInt("moderation.max-pending-requests-per-player", 3);
    }

    static Set<String> readImageHostWhitelist(Configuration config, Logger logger) {
        // Prefer the host list. Fall back to the old prefix list only when the server's config.yml sets it and
        // doesn't set the host list (the bundled defaults only contain the host list).
        boolean hasHosts = config.contains(IMAGE_HOST_WHITELIST, true);
        boolean hasLegacy = config.contains(LEGACY_IMAGE_URL_WHITELIST, true);

        if (hasHosts || !hasLegacy) {
            return ImageHostWhitelist.normalizeHosts(config.getStringList(IMAGE_HOST_WHITELIST));
        }

        logger.warning(LEGACY_IMAGE_URL_WHITELIST + " is deprecated. Replace it with "
                + IMAGE_HOST_WHITELIST + " and list host names only (for example cdn.discordapp.com). "
                + "Any path in the old prefixes is ignored, so each whole host is allowed.");

        Set<String> hosts = new LinkedHashSet<>();
        for (String prefix : config.getStringList(LEGACY_IMAGE_URL_WHITELIST)) {
            String host = ImageHostWhitelist.hostOf(prefix.trim());
            if (host == null) {
                logger.warning("Ignoring invalid entry in " + LEGACY_IMAGE_URL_WHITELIST + ": " + prefix);
                continue;
            }
            hosts.add(host);
        }
        return Set.copyOf(hosts);
    }
}
