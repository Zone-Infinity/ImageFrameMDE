// SPDX-FileCopyrightText: 2026 Soham Dokhale (iSoham, Zone-Infinity)
// SPDX-License-Identifier: GPL-3.0-or-later

package me.isoham.imageframe.mde.moderation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ImageHostWhitelistTest {

    private static final Set<String> HOSTS =
            Set.of("cdn.discordapp.com", "media.discordapp.net", "textures.minecraft.net");

    @ParameterizedTest
    @ValueSource(strings = {
            "https://cdn.discordapp.com/attachments/1/2/image.png",
            "http://cdn.discordapp.com/attachments/1/2/image.png",
            "https://media.discordapp.net/attachments/1/2/image.png?width=100&height=100",
            "https://textures.minecraft.net/texture/abc",
            "https://CDN.DiscordApp.COM/image.png",
            "HTTPS://cdn.discordapp.com/image.png",
            "https://cdn.discordapp.com",
            "https://cdn.discordapp.com:443/image.png",
    })
    void allowsWhitelistedHosts(String url) {
        assertTrue(ImageHostWhitelist.isAllowed(url, HOSTS), url);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            // Bypasses from the issue
            "https://cdn.discordapp.com.evil.example/image.png",
            "https://cdn.discordapp.com@evil.example/image.png",
            // Userinfo pointing at an allowed host is rejected too
            "https://user@cdn.discordapp.com/image.png",
            "https://user:pass@cdn.discordapp.com/image.png",
            // Other hosts, including look-alikes and subdomains
            "https://evil.example/cdn.discordapp.com/image.png",
            "https://evil.example/?u=https://cdn.discordapp.com/image.png",
            "https://notcdn.discordapp.com/image.png",
            "https://sub.cdn.discordapp.com/image.png",
            "https://discordapp.com/image.png",
            // Other schemes
            "ftp://cdn.discordapp.com/image.png",
            "file://cdn.discordapp.com/image.png",
            "javascript:alert(1)",
            // Malformed or hostless
            "cdn.discordapp.com/image.png",
            "//cdn.discordapp.com/image.png",
            "https://",
            "https:///image.png",
            "https:cdn.discordapp.com/image.png",
            "https://cdn.discordapp.com\\@evil.example/image.png",
            "https://cdn%2Ediscordapp.com/image.png",
            "https://cdn.discordapp.com/ image.png",
            "not a url",
    })
    void rejectsOtherUrls(String url) {
        assertFalse(ImageHostWhitelist.isAllowed(url, HOSTS), url);
    }

    @ParameterizedTest
    @NullAndEmptySource
    void rejectsNullAndEmpty(String url) {
        assertFalse(ImageHostWhitelist.isAllowed(url, HOSTS));
    }

    @Test
    void rejectsEverythingWithEmptyWhitelist() {
        assertFalse(ImageHostWhitelist.isAllowed("https://cdn.discordapp.com/image.png", Set.of()));
    }

    @Test
    void hostOfReturnsLowerCasedHost() {
        assertEquals("cdn.discordapp.com", ImageHostWhitelist.hostOf("https://CDN.discordapp.com/x.png"));
        assertNull(ImageHostWhitelist.hostOf("https://a@cdn.discordapp.com/x.png"));
    }

    @Test
    void normalizeHostsTrimsLowerCasesAndDropsBlanks() {
        assertEquals(Set.of("cdn.discordapp.com", "media.discordapp.net"),
                ImageHostWhitelist.normalizeHosts(List.of(" CDN.discordapp.com ", "", "   ", "media.discordapp.net")));
    }
}
