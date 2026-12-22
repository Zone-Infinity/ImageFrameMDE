// SPDX-FileCopyrightText: 2026 Soham Dokhale (iSoham, Zone-Infinity)
// SPDX-License-Identifier: GPL-3.0-or-later

package me.isoham.imageframe.mde.discord;

import me.isoham.imageframe.mde.config.Config;
import me.isoham.imageframe.mde.moderation.ModerationManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel;
import net.dv8tion.jda.api.requests.GatewayIntent;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

public class DiscordService {
    private final JavaPlugin plugin;
    private final JDA jda;
    private final long channelId;
    private final ModerationManager moderationManager;

    public DiscordService(
            JavaPlugin plugin,
            String token,
            long channelId,
            ModerationManager moderationManager,
            Config config
    ) throws Exception {
        this.plugin = plugin;
        this.channelId = channelId;
        this.moderationManager = moderationManager;

        JDA created = JDABuilder.createDefault(token)
                .addEventListeners(new ModerationButtonListener(moderationManager, config))
                .disableIntents(GatewayIntent.GUILD_PRESENCES)
                .build()
                .awaitReady();

        this.jda = created;

        try {
            validateSetup();
        } catch (Exception e) {
            created.shutdown();
            throw e;
        }
    }

    private void validateSetup() {
        TextChannel channel = validateChannel();
        validatePermissions(channel);
    }

    private TextChannel validateChannel() {
        TextChannel channel = jda.getTextChannelById(channelId);
        if (channel == null) {
            throw new IllegalStateException(
                    "Discord moderation channel " + channelId + " was not found or is not visible to the bot."
            );
        }
        return channel;
    }

    private void validatePermissions(TextChannel channel) {
        Member self = channel.getGuild().getSelfMember();
        List<Permission> required = List.of(
                Permission.VIEW_CHANNEL,
                Permission.MESSAGE_SEND,
                Permission.MESSAGE_EMBED_LINKS
        );
        List<String> missing = new ArrayList<>();
        for (Permission permission : required) {
            if (!self.hasPermission(channel, permission)) {
                missing.add(permission.getName());
                plugin.getLogger().severe(
                        "Discord bot is missing the " + permission.getName()
                                + " permission in moderation channel " + channelId + "."
                );
            }
        }
        if (!missing.isEmpty()) {
            throw new IllegalStateException(
                    "Discord bot is missing permissions in moderation channel " + channelId
                            + ": " + String.join(", ", missing)
            );
        }
    }

    public void sendModerationMessage(
            String requestId,
            String playerName,
            String command,
            String url,
            Runnable onSuccess,
            Runnable onFailure
    ) {
        TextChannel channel = jda.getTextChannelById(channelId);
        if (channel == null) {
            handleSendFailure(
                    requestId,
                    new IllegalStateException("Discord moderation channel " + channelId + " was not found."),
                    onFailure
            );
            return;
        }

        MessageEmbed embed = new EmbedBuilder()
                .setTitle("ImageFrame Moderation Request")
                .addField("Player", playerName, false)
                .addField("URL", url, false)
                .addField("Command", command, false)
                .setImage(url)
                .setTimestamp(Instant.now())
                .build();

        try {
            channel.sendMessageEmbeds(embed)
                    .addComponents(
                            ActionRow.of(
                                    Button.success("approve:" + requestId, "Approve"),
                                    Button.danger("reject:" + requestId, "Reject")
                            )
                    )
                    .queue(
                            message -> onSuccess.run(),
                            error -> handleSendFailure(requestId, error, onFailure)
                    );
        } catch (RuntimeException e) {
            handleSendFailure(requestId, e, onFailure);
        }
    }

    private void handleSendFailure(String requestId, Throwable error, Runnable onFailure) {
        plugin.getLogger().log(Level.SEVERE, "Failed to send moderation message for request " + requestId, error);
        moderationManager.cancelRequest(requestId);
        onFailure.run();
    }

    public void shutdown() {
        jda.shutdown();
    }
}
