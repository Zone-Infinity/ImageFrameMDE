// SPDX-FileCopyrightText: 2026 Soham Dokhale (iSoham, Zone-Infinity)
// SPDX-License-Identifier: GPL-3.0-or-later

package me.isoham.imageframe.mde.discord;

import me.isoham.imageframe.mde.moderation.ModerationManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.requests.GatewayIntent;
import net.dv8tion.jda.api.requests.restaction.MessageCreateAction;
import net.dv8tion.jda.api.utils.FileUpload;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

public class DiscordService {
    private final JDA jda;
    private final long channelId;

    public DiscordService(String token, long channelId, ModerationManager moderationManager) throws Exception {
        this.channelId = channelId;
        this.jda = JDABuilder.createDefault(token)
                .addEventListeners(new ModerationButtonListener(moderationManager))
                .disableIntents(GatewayIntent.GUILD_PRESENCES)
                .build()
                .awaitReady();
    }

    /**
     * Posts a moderation request. When {@code image} is given, it is attached and shown in the
     * embed, so moderators review the exact bytes that were hashed rather than whatever the URL
     * serves to Discord's preview.
     */
    public void sendModerationMessage(
            String requestId,
            String playerName,
            String command,
            String url,
            byte @Nullable [] image
    ) {
        TextChannel channel = jda.getTextChannelById(channelId);
        if (channel == null) {
            return;
        }

        boolean attach = image != null && image.length <= channel.getGuild().getMaxFileSize();
        String fileName = image != null ? "image." + guessExtension(image) : null;

        EmbedBuilder embed = new EmbedBuilder()
                .setTitle("ImageFrame Moderation Request")
                .addField("Player", playerName, false)
                .addField("URL", url, false)
                .addField("Command", command, false)
                .setImage(attach ? "attachment://" + fileName : url)
                .setTimestamp(Instant.now());

        if (image != null && !attach) {
            embed.addField("Warning",
                    "The image is too large to attach, so this preview was loaded from the URL"
                            + " and may not match the file being approved.", false);
        }

        MessageCreateAction action = channel.sendMessageEmbeds(embed.build())
                .addComponents(
                        ActionRow.of(
                                Button.success("approve:" + requestId, "Approve"),
                                Button.danger("reject:" + requestId, "Reject")
                        )
                );

        if (attach) {
            action = action.addFiles(FileUpload.fromData(image, fileName));
        }

        action.queue();
    }

    private static String guessExtension(byte[] image) {
        if (startsWith(image, 0, (byte) 0x89, (byte) 'P', (byte) 'N', (byte) 'G')) {
            return "png";
        }
        if (startsWith(image, 0, (byte) 0xFF, (byte) 0xD8, (byte) 0xFF)) {
            return "jpg";
        }
        if (startsWith(image, 0, (byte) 'G', (byte) 'I', (byte) 'F', (byte) '8')) {
            return "gif";
        }
        if (startsWith(image, 0, (byte) 'R', (byte) 'I', (byte) 'F', (byte) 'F')
                && startsWith(image, 8, (byte) 'W', (byte) 'E', (byte) 'B', (byte) 'P')) {
            return "webp";
        }
        if (startsWith(image, 0, (byte) 'B', (byte) 'M')) {
            return "bmp";
        }
        return "png";
    }

    private static boolean startsWith(byte[] data, int offset, byte... prefix) {
        if (data.length < offset + prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (data[offset + i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    public void shutdown() {
        jda.shutdown();
    }
}