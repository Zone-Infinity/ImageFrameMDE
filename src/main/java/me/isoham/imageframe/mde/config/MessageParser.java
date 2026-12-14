// SPDX-FileCopyrightText: 2026 Soham Dokhale (iSoham, Zone-Infinity)
// SPDX-License-Identifier: GPL-3.0-or-later

package me.isoham.imageframe.mde.config;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import java.util.regex.Pattern;

public class MessageParser {

    private static final MiniMessage MINI_MESSAGE =
            MiniMessage.miniMessage();

    private static final LegacyComponentSerializer LEGACY_SERIALIZER =
            LegacyComponentSerializer.legacyAmpersand();

    private static final Pattern LEGACY_FORMATTING =
            Pattern.compile("(?i)&[0-9a-fk-or]");

    public Component parse(String message) {

        if (message == null || message.isEmpty()) {
            return Component.empty();
        }

		// MiniMessage throws on '§', so treat it like '&'.
        message = message.replace('§', '&');

        // Preserve existing Bukkit-style colour codes.
        if (LEGACY_FORMATTING.matcher(message).find()) {
            return LEGACY_SERIALIZER.deserialize(message);
        }

        // Parse modern MiniMessage formatting.
        return MINI_MESSAGE.deserialize(message);
    }
}
