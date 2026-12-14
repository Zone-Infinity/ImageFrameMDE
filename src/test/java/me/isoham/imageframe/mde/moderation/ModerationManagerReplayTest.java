// SPDX-FileCopyrightText: 2026 Soham Dokhale (iSoham, Zone-Infinity)
// SPDX-License-Identifier: GPL-3.0-or-later

package me.isoham.imageframe.mde.moderation;

import me.isoham.imageframe.mde.config.Config;
import me.isoham.imageframe.mde.config.MessageConfig;
import me.isoham.imageframe.mde.storage.ModerationRequest;
import me.isoham.imageframe.mde.storage.RequestRepository;
import me.isoham.imageframe.mde.storage.RequestStatus;
import me.isoham.imageframe.mde.storage.URLRepository;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.io.IOException;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * An approval can arrive long after the request. Before re-running the player's command, the
 * image must still be the one that was approved, or a swapped file would load unmoderated.
 */
class ModerationManagerReplayTest {

    private static final String URL = "https://cdn.discordapp.com/attachments/1/2/image.png";
    private static final String COMMAND = "imageframe create art " + URL + " 1 1";
    private static final String APPROVED_HASH = "approved-content-hash";

    private final JavaPlugin plugin = mock(JavaPlugin.class);
    private final RequestRepository requests = mock(RequestRepository.class);
    private final Config config = mock(Config.class);
    private final MessageConfig messages = mock(MessageConfig.class);
    private final ImageContentHasher contentHasher = mock(ImageContentHasher.class);
    private final ModerationManager manager =
            new ModerationManager(plugin, mock(URLRepository.class), requests, config, contentHasher);

    private final UUID playerId = UUID.randomUUID();
    private final Player player = mock(Player.class);
    private final BukkitScheduler scheduler = mock(BukkitScheduler.class);

    @BeforeEach
    void setUp() throws Exception {
        when(plugin.getLogger()).thenReturn(mock(Logger.class));
        when(config.getMessages()).thenReturn(messages);
        when(messages.get(any())).thenAnswer(invocation -> invocation.getArgument(0).toString());
        when(player.isOnline()).thenReturn(true);
        when(contentHasher.requiresContentHash(URL)).thenReturn(true);

        var request = new ModerationRequest("request-1", playerId.toString(), "TestPlayer",
                "/" + COMMAND, URL, APPROVED_HASH, RequestStatus.PENDING, 0L);
        when(requests.findById("request-1")).thenReturn(Optional.of(request));
    }

    @Test
    void runsTheCommandWhenTheImageIsUnchanged() {
        serve(CompletableFuture.completedFuture(new ImageContentHasher.DownloadedImage(APPROVED_HASH, new byte[0])));

        try (var bukkit = approve()) {
            bukkit.verify(() -> Bukkit.dispatchCommand(player, COMMAND));
            verify(player, never()).sendMessage(MessageConfig.Message.IMAGE_CHANGED.toString());
        }
    }

    @Test
    void doesNotRunTheCommandWhenTheImageWasReplaced() {
        serve(CompletableFuture.completedFuture(new ImageContentHasher.DownloadedImage("other-hash", new byte[0])));

        try (var bukkit = approve()) {
            bukkit.verify(() -> Bukkit.dispatchCommand(any(), any()), never());
            verify(player).sendMessage(MessageConfig.Message.IMAGE_CHANGED.toString());
        }
    }

    @Test
    void doesNotRunTheCommandWhenTheImageCannotBeDownloaded() {
        serve(CompletableFuture.failedFuture(new IOException("Image server responded with HTTP 404")));

        try (var bukkit = approve()) {
            bukkit.verify(() -> Bukkit.dispatchCommand(any(), any()), never());
            verify(player).sendMessage(MessageConfig.Message.IMAGE_CHANGED.toString());
        }
    }

    private void serve(CompletableFuture<ImageContentHasher.DownloadedImage> download) {
        when(contentHasher.download(URL)).thenReturn(download);
    }

    private MockedStatic<Bukkit> approve() {
        MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class);
        bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);
        bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
        bukkit.when(() -> Bukkit.dispatchCommand(player, COMMAND)).thenReturn(true);

        assertTrue(manager.approve("request-1", "Moderator"));

        var task = ArgumentCaptor.forClass(Runnable.class);
        verify(scheduler).runTask(eq(plugin), task.capture());
        task.getValue().run();
        return bukkit;
    }
}
