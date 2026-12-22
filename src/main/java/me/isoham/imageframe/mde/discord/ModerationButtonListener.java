// SPDX-FileCopyrightText: 2026 Soham Dokhale (iSoham, Zone-Infinity)
// SPDX-License-Identifier: GPL-3.0-or-later

package me.isoham.imageframe.mde.discord;

import me.isoham.imageframe.mde.config.Config;
import me.isoham.imageframe.mde.moderation.ModerationManager;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import org.bukkit.Bukkit;

import java.awt.*;
import java.util.List;

public class ModerationButtonListener extends ListenerAdapter {
    private final ModerationManager moderationManager;
    private final Config config;

    public ModerationButtonListener(ModerationManager moderationManager, Config config) {
        this.moderationManager = moderationManager;
        this.config = config;
    }

    @Override
    public void onButtonInteraction(ButtonInteractionEvent event) {
        String componentId = event.getComponentId();

        boolean approve = componentId.startsWith("approve:");
        boolean reject = componentId.startsWith("reject:");
        if (!approve && !reject) {
            return;
        }

        if (!isModerator(event)) {
            event.reply("You are not allowed to moderate images.")
                    .setEphemeral(true)
                    .queue();
            return;
        }

        String moderator = event.getUser().getName();
        String requestId = componentId.substring(approve ? 8 : 7);
        Bukkit.getScheduler().runTask(config.getPlugin(), () ->
                handleModeration(event, approve, requestId, moderator)
        );
    }

    private void handleModeration(
            ButtonInteractionEvent event,
            boolean approve,
            String requestId,
            String moderator
    ) {
        boolean updated = approve
                ? moderationManager.approve(requestId, moderator)
                : moderationManager.reject(requestId, moderator);

        if (!updated) {
            event.reply("⚠️ This moderation request is no longer valid.")
                    .setEphemeral(true)
                    .queue();
            return;
        }

        String title = (approve ? "✅ Approved by " : "❌ Rejected by ") + moderator;
        updateMessage(event, title, approve ? Color.GREEN : Color.RED);
        event.reply(approve ? "Request approved." : "Request rejected.")
                .setEphemeral(true)
                .queue();
    }

    private boolean isModerator(ButtonInteractionEvent event) {
        List<String> moderatorRoles = config.getModeratorRoleIds();
        List<String> moderatorUsers = config.getModeratorUserIds();

        Member member = event.getMember();
        String memberId = member == null ? null : member.getId();
        List<String> memberRoles = member == null
                ? List.of()
                : member.getRoles().stream().map(role -> role.getId()).toList();

        return ModeratorAuthorization.isModerator(moderatorRoles, moderatorUsers, memberId, memberRoles);
    }

    private void updateMessage(ButtonInteractionEvent event, String title, Color color) {
        var embed = event.getMessage().getEmbeds().get(0);
        var builder = new EmbedBuilder(embed);

        builder.setTitle(title);
        builder.setColor(color);

        event.getMessage()
                .editMessageEmbeds(builder.build())
                .queue();
    }
}
