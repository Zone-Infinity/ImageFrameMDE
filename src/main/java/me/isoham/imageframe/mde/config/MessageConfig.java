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

        URL_NOT_WHITELISTED(
                "messages.moderation.not_whitelisted",
                "&cYour url type isn't whitelisted. Use a discord url."
        ),

        INVALID_USAGE(
                "messages.request.invalid_usage",
                "&cInvalid Usage"
        ),

        IMAGE_CHECK_IN_PROGRESS(
                "messages.image.check_in_progress",
                "<gold>Your previous image is still being checked. Please wait."
        ),

        IMAGE_DOWNLOAD_FAILED(
                "messages.image.download_failed",
                "<red>Your image could not be downloaded for moderation. Check the URL and file size."
        ),

        IMAGE_CHANGED(
                "messages.image.changed",
                "<gold>The image at this URL is not the one that was approved. Run the command again to resubmit it."
        );

        public final String path;
        public final String defaultMessage;

        Message(String path, String defaultMessage) {
            this.path = path;
            this.defaultMessage = defaultMessage;
        }
    }
}
