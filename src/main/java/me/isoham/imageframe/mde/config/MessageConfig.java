// SPDX-FileCopyrightText: 2026 Soham Dokhale (iSoham, Zone-Infinity)
// SPDX-License-Identifier: GPL-3.0-or-later
package me.isoham.imageframe.mde.config;

import net.kyori.adventure.text.Component;
import org.bukkit.plugin.java.JavaPlugin;

public class MessageConfig {

    private final JavaPlugin plugin;
    private final MessageParser parser;

    public MessageConfig(JavaPlugin plugin) {
        this.plugin = plugin;
        this.parser = new MessageParser();
    }

    public Component get(Message message) {
        String raw = plugin.getConfig().getString(message.path, message.defaultMessage);
        return parser.parse(raw);
    }

    public enum Message {

        REQUEST_SUBMITTED(
                "messages.request.submitted",
                "&eYour image request was sent for moderation."
        ),

        REQUEST_SEND_FAILED(
                "messages.request.send_failed",
                "&cYour image request could not be sent for moderation. Moderation may be unavailable."
        ),

        REQUEST_ALREADY_PENDING(
                "messages.request.already_pending",
                "&6This image is already awaiting moderation. Please wait."
        ),

        REQUEST_LIMIT_REACHED(
                "messages.request.limit_reached",
                "&cYou have too many pending moderation requests."
        ),

        URL_REJECTED(
                "messages.url.rejected",
                "&cThis image URL has been rejected by moderators."
        ),

        MODERATION_APPROVED(
                "messages.moderation.approved",
                "&aYour image request has been approved by a moderator."
        ),

        MODERATION_REJECTED(
                "messages.moderation.rejected",
                "&cYour image request was rejected by a moderator."
        ),

        MODERATION_UNAVAILABLE(
                "messages.moderation.unavailable",
                "&cImage moderation is currently unavailable. Please try again later."
        ),

        URL_NOT_WHITELISTED(
                "messages.moderation.not_whitelisted",
                "&cYour url type isn't whitelisted. Use a discord url."
        ),

        INVALID_USAGE(
                "messages.request.invalid_usage",
                "&cInvalid Usage"
        );

        public final String path;
        public final String defaultMessage;

        Message(String path, String defaultMessage) {
            this.path = path;
            this.defaultMessage = defaultMessage;
        }
    }
}
