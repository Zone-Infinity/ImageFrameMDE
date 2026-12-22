// SPDX-FileCopyrightText: 2026 Soham Dokhale (iSoham, Zone-Infinity)
// SPDX-License-Identifier: GPL-3.0-or-later

package me.isoham.imageframe.mde.discord;

import me.isoham.imageframe.mde.config.Config;
import me.isoham.imageframe.mde.moderation.ModerationManager;
import net.dv8tion.jda.api.entities.Member;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.Role;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ModerationButtonListenerTest {

    @Test
    void unauthorizedApproveIsDeniedWithoutModerationWork() {
        ModerationManager moderationManager = mock(ModerationManager.class);
        Config config = mock(Config.class);
        when(config.getModeratorRoleIds()).thenReturn(List.of("mod-role"));
        when(config.getModeratorUserIds()).thenReturn(List.of());

        ButtonInteractionEvent event = mock(ButtonInteractionEvent.class, RETURNS_DEEP_STUBS);
        when(event.getComponentId()).thenReturn("approve:request-1");
        when(event.getMember()).thenReturn(null);

        new ModerationButtonListener(moderationManager, config).onButtonInteraction(event);

        verify(moderationManager, never()).approve(any(), any());
        verify(moderationManager, never()).reject(any(), any());
        verify(event).reply("You are not allowed to moderate images.");
    }

    @Test
    void unauthorizedRejectIsDeniedWithoutModerationWork() {
        ModerationManager moderationManager = mock(ModerationManager.class);
        Config config = mock(Config.class);
        when(config.getModeratorRoleIds()).thenReturn(List.of("mod-role"));
        when(config.getModeratorUserIds()).thenReturn(List.of());

        ButtonInteractionEvent event = mock(ButtonInteractionEvent.class, RETURNS_DEEP_STUBS);
        when(event.getComponentId()).thenReturn("reject:request-1");
        Member member = mock(Member.class);
        Role role = mock(Role.class);
        when(role.getId()).thenReturn("other-role");
        when(member.getId()).thenReturn("user-1");
        when(member.getRoles()).thenReturn(List.of(role));
        when(event.getMember()).thenReturn(member);

        new ModerationButtonListener(moderationManager, config).onButtonInteraction(event);

        verify(moderationManager, never()).approve(any(), any());
        verify(moderationManager, never()).reject(any(), any());
        verify(event).reply("You are not allowed to moderate images.");
    }

    @Test
    void authorizedModeratorCanApprove() {
        ModerationManager moderationManager = mock(ModerationManager.class);
        Config config = mock(Config.class);
        JavaPlugin plugin = mock(JavaPlugin.class);
        when(config.getPlugin()).thenReturn(plugin);
        when(config.getModeratorRoleIds()).thenReturn(List.of("mod-role"));
        when(config.getModeratorUserIds()).thenReturn(List.of());

        ButtonInteractionEvent event = mock(ButtonInteractionEvent.class, RETURNS_DEEP_STUBS);
        when(event.getComponentId()).thenReturn("approve:request-1");
        Member member = mock(Member.class);
        Role role = mock(Role.class);
        when(role.getId()).thenReturn("mod-role");
        when(member.getId()).thenReturn("user-1");
        when(member.getRoles()).thenReturn(List.of(role));
        when(event.getMember()).thenReturn(member);
        User user = mock(User.class);
        when(user.getName()).thenReturn("Moderator");
        when(event.getUser()).thenReturn(user);
        when(moderationManager.approve("request-1", "Moderator")).thenReturn(true);

        MessageEmbed embed = new MessageEmbed(null, "title", null, null, null, 0, null, null, null, null, null, null, null);
        when(event.getMessage().getEmbeds()).thenReturn(List.of(embed));

        BukkitScheduler scheduler = mock(BukkitScheduler.class);
        try (var bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
            new ModerationButtonListener(moderationManager, config).onButtonInteraction(event);

            ArgumentCaptor<Runnable> task = ArgumentCaptor.forClass(Runnable.class);
            verify(scheduler).runTask(same(plugin), task.capture());
            task.getValue().run();

            verify(moderationManager).approve("request-1", "Moderator");
            verify(event).reply("Request approved.");
        }
    }
}
