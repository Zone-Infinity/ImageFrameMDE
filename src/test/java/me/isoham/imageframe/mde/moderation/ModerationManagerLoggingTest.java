// SPDX-FileCopyrightText: 2026 Soham Dokhale (iSoham, Zone-Infinity)
// SPDX-License-Identifier: GPL-3.0-or-later

package me.isoham.imageframe.mde.moderation;

import me.isoham.imageframe.mde.config.Config;
import me.isoham.imageframe.mde.config.MessageConfig;
import me.isoham.imageframe.mde.storage.ModerationRequest;
import me.isoham.imageframe.mde.storage.RequestRepository;
import me.isoham.imageframe.mde.storage.RequestStatus;
import me.isoham.imageframe.mde.storage.URLRepository;
import me.isoham.imageframe.mde.storage.URLStatus;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandException;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import net.kyori.adventure.text.Component;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ModerationManagerLoggingTest {

    private final Logger logger = mock(Logger.class);
    private final JavaPlugin plugin = mock(JavaPlugin.class);
    private final URLRepository urls = mock(URLRepository.class);
    private final RequestRepository requests = mock(RequestRepository.class);
    private final Config config = mock(Config.class);
    private final ModerationManager manager = new ModerationManager(plugin, urls, requests, config);
    private final SQLException failure = new SQLException("test database failure");

    @BeforeEach
    void usePluginLogger() {
        when(plugin.getLogger()).thenReturn(logger);
    }

    @Test
    void logsStatusLookupFailureAndReturnsUnknown() throws Exception {
        String hash = "image-hash";
        when(urls.getStatus(hash)).thenThrow(failure);

        assertEquals(URLStatus.UNKNOWN, manager.check(hash));

        verifySevere("Failed to look up image moderation status for hash " + hash, failure);
    }

    @Test
    void logsInsertFailureWithRequestIdAndPlayerName() throws Exception {
        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getName()).thenReturn("TestPlayer");
        when(config.getMaxPendingRequestsPerPlayer()).thenReturn(3);
        doThrow(failure).when(requests).insert(any());

        String id = manager.createRequest(player, "/imageframe create example",
                "https://example.invalid/image", "image-hash");

        assertNotNull(id);
        verifySevere("Failed to save moderation request " + id + " for player TestPlayer", failure);
    }

    @Test
    void logsApprovalFailureWithRequestId() throws Exception {
        when(requests.findById("request-1")).thenThrow(failure);

        assertFalse(manager.approve("request-1", "Moderator"));

        verifySevere("Failed to approve moderation request request-1", failure);
    }

    @Test
    void logsRejectionFailureWithRequestId() throws Exception {
        when(requests.findById("request-1")).thenThrow(failure);

        assertFalse(manager.reject("request-1", "Moderator"));

        verifySevere("Failed to reject moderation request request-1", failure);
    }

    @Test
    void logsStartupCacheFailure() throws Exception {
        doThrow(failure).when(requests).loadPendingCache(any(), any());

        manager.loadStartupCaches();

        verifySevere("Failed to load pending moderation caches at startup", failure);
    }

    @Test
    void logsScheduledDispatchFailureWithRequestIdAndPlayerName() throws Exception {
        UUID playerId = UUID.randomUUID();
        Player player = mock(Player.class);
        BukkitScheduler scheduler = mock(BukkitScheduler.class);
        MessageConfig messages = mock(MessageConfig.class);
        when(config.getMessages()).thenReturn(messages);
        when(messages.get(MessageConfig.Message.MODERATION_APPROVED)).thenReturn(Component.text("Approved"));

        String command = "imageframe create example https://example.invalid/image";
        var request = new ModerationRequest("request-1", playerId.toString(), "TestPlayer",
                "/" + command, "https://example.invalid/image", "image-hash", RequestStatus.PENDING, 0L);
        when(requests.findById("request-1")).thenReturn(Optional.of(request));
        var approved = new ModerationRequest("request-1", playerId.toString(), "TestPlayer",
                "/" + command, "https://example.invalid/image", "image-hash", RequestStatus.APPROVED, 0L);
        when(requests.findUndelivered(playerId)).thenReturn(List.of(approved));
        when(player.isOnline()).thenReturn(true);
        when(player.getUniqueId()).thenReturn(playerId);
        var dispatchFailure = new CommandException("test dispatch failure");

        try (var bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);
            bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
            bukkit.when(() -> Bukkit.dispatchCommand(player, command)).thenThrow(dispatchFailure);

            assertTrue(manager.approve("request-1", "Moderator"));
            var task = ArgumentCaptor.forClass(Runnable.class);
            verify(scheduler).runTask(eq(plugin), task.capture());
            task.getValue().run();

            verifySevere("Failed to dispatch approved image command for request request-1 and player TestPlayer",
                    dispatchFailure);
        }
    }

    private void verifySevere(String message, Throwable thrown) {
        verify(logger).log(eq(Level.SEVERE), eq(message), same(thrown));
    }
}
