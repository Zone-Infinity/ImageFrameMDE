// SPDX-FileCopyrightText: 2026 Soham Dokhale (iSoham, Zone-Infinity)
// SPDX-License-Identifier: GPL-3.0-or-later

package me.isoham.imageframe.mde.moderation;

import org.jspecify.annotations.Nullable;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Checks image URLs against a set of allowed hosts.
 * <p>
 * The URL is parsed with {@link URI} and its host is compared exactly (case-insensitively) with the allowed
 * hosts. A plain prefix check is not enough: {@code https://cdn.discordapp.com.evil.example/} and
 * {@code https://cdn.discordapp.com@evil.example/} both start with {@code https://cdn.discordapp.com} but
 * point to a different host.
 */
public final class ImageHostWhitelist {

    private static final Set<String> ALLOWED_SCHEMES = Set.of("http", "https");

    private ImageHostWhitelist() {
    }

    /**
     * @param allowedHosts lower-cased host names, as returned by {@link #normalizeHosts(Collection)}
     * @return true if the URL is a valid http(s) URL without userinfo whose host is in {@code allowedHosts}
     */
    public static boolean isAllowed(@Nullable String url, Set<String> allowedHosts) {
        String host = hostOf(url);
        return host != null && allowedHosts.contains(host);
    }

    /**
     * Returns the lower-cased host of an http or https URL, or {@code null} if the URL can't be parsed, uses
     * another scheme, has no host, or contains userinfo ({@code user@host}).
     */
    public static @Nullable String hostOf(@Nullable String url) {
        if (url == null) {
            return null;
        }

        URI uri;
        try {
            uri = new URI(url);
        } catch (URISyntaxException e) {
            return null;
        }

        String scheme = uri.getScheme();
        if (scheme == null || !ALLOWED_SCHEMES.contains(scheme.toLowerCase(Locale.ROOT))) {
            return null;
        }

        if (uri.getRawUserInfo() != null) {
            return null;
        }

        String host = uri.getHost();
        if (host == null || host.isEmpty()) {
            return null;
        }

        return host.toLowerCase(Locale.ROOT);
    }

    /**
     * Trims and lower-cases host names from the config, dropping blank entries.
     */
    public static Set<String> normalizeHosts(Collection<String> hosts) {
        Set<String> normalized = new LinkedHashSet<>();
        for (String host : hosts) {
            String trimmed = host.trim().toLowerCase(Locale.ROOT);
            if (!trimmed.isEmpty()) {
                normalized.add(trimmed);
            }
        }
        return Set.copyOf(normalized);
    }
}
