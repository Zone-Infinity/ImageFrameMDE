// SPDX-FileCopyrightText: 2026 Soham Dokhale (iSoham, Zone-Infinity)
// SPDX-License-Identifier: GPL-3.0-or-later

package me.isoham.imageframe.mde.config;

import org.bukkit.configuration.MemoryConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.logging.Logger;

import static me.isoham.imageframe.mde.config.Config.IMAGE_HOST_WHITELIST;
import static me.isoham.imageframe.mde.config.Config.LEGACY_IMAGE_URL_WHITELIST;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

// Uses MemoryConfiguration because YamlConfiguration needs a newer SnakeYAML than the test classpath has.
class ConfigTest {

    private final Logger logger = mock(Logger.class);
    private final MemoryConfiguration config = new MemoryConfiguration();

    ConfigTest() {
        // Mirrors the bundled config.yml, which Bukkit applies as defaults.
        MemoryConfiguration defaults = new MemoryConfiguration();
        defaults.set(IMAGE_HOST_WHITELIST, List.of("cdn.discordapp.com", "media.discordapp.net", "textures.minecraft.net"));
        config.setDefaults(defaults);
    }

    @Test
    void usesBundledDefaultsWhenNothingIsSet() {
        assertEquals(Set.of("cdn.discordapp.com", "media.discordapp.net", "textures.minecraft.net"), read());
        verify(logger, never()).warning(anyString());
    }

    @Test
    void readsHostList() {
        config.set(IMAGE_HOST_WHITELIST, List.of(" CDN.DiscordApp.com ", "i.imgur.com"));

        assertEquals(Set.of("cdn.discordapp.com", "i.imgur.com"), read());
    }

    @Test
    void emptyHostListAllowsNothing() {
        config.set(IMAGE_HOST_WHITELIST, List.of());

        assertEquals(Set.of(), read());
    }

    @Test
    void fallsBackToLegacyPrefixList() {
        config.set(LEGACY_IMAGE_URL_WHITELIST, List.of(
                "https://cdn.discordapp.com",
                "http://cdn.discordapp.com",
                "https://Media.DiscordApp.net/attachments",
                "not a url"));

        assertEquals(Set.of("cdn.discordapp.com", "media.discordapp.net"), read());
        verify(logger).warning(contains("deprecated"));
        verify(logger).warning(contains("not a url"));
    }

    @Test
    void hostListWinsOverLegacyPrefixList() {
        config.set(IMAGE_HOST_WHITELIST, List.of("textures.minecraft.net"));
        config.set(LEGACY_IMAGE_URL_WHITELIST, List.of("https://cdn.discordapp.com"));

        assertEquals(Set.of("textures.minecraft.net"), read());
    }

    private Set<String> read() {
        return Config.readImageHostWhitelist(config, logger);
    }
}
