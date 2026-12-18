// SPDX-FileCopyrightText: 2026 Soham Dokhale (iSoham, Zone-Infinity)
// SPDX-License-Identifier: GPL-3.0-or-later

package me.isoham.imageframe.mde.moderation;

import me.isoham.imageframe.mde.config.Config;
import me.isoham.imageframe.mde.config.MessageConfig;
import me.isoham.imageframe.mde.storage.ModerationRequest;
import me.isoham.imageframe.mde.storage.RequestRepository;
import me.isoham.imageframe.mde.storage.RequestStatus;
import me.isoham.imageframe.mde.storage.URLRepository;

import net.kyori.adventure.text.Component;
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
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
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
    private final AtomicReference<RequestStatus> status = new AtomicReference<>(RequestStatus.PENDING);

    @BeforeEach
    void setUp() throws Exception {
        when(plugin.getLogger()).thenReturn(mock(Logger.class));
        when(config.getMessages()).thenReturn(messages);
        when(messages.get(any())).thenAnswer(invocation -> Component.text(invocation.getArgument(0).toString()));
        when(player.isOnline()).thenReturn(true);
        when(contentHasher.requiresContentHash(URL)).thenReturn(true);

        when(requests.findById("request-1")).thenAnswer(invocation -> Optional.of(new ModerationRequest(
                "request-1", playerId.toString(), "TestPlayer", "/" + COMMAND, URL, APPROVED_HASH, status.get(), 0L)));
        doAnswer(invocation -> {
            status.set(invocation.getArgument(1));
            return null;
        }).when(requests).updateStatus(eq("request-1"), any());
    }

    @Test
    void runsTheCommandWhenTheImageIsUnchanged() {
        serve(CompletableFuture.completedFuture(new ImageContentHasher.DownloadedImage(APPROVED_HASH, new byte[0])));

        try (var bukkit = approve()) {
            bukkit.verify(() -> Bukkit.dispatchCommand(player, COMMAND));
            verify(player, never()).sendMessage(changedMessage());
        }
    }

    @Test
    void doesNotRunTheCommandWhenTheImageWasReplaced() {
        serve(CompletableFuture.completedFuture(new ImageContentHasher.DownloadedImage("other-hash", new byte[0])));

        try (var bukkit = approve()) {
            bukkit.verify(() -> Bukkit.dispatchCommand(any(), any()), never());
            verify(player).sendMessage(changedMessage());
        }
    }

    @Test
    void doesNotRunTheCommandWhenTheImageCannotBeDownloaded() {
        serve(CompletableFuture.failedFuture(new IOException("Image server responded with HTTP 404")));

        try (var bukkit = approve()) {
            bukkit.verify(() -> Bukkit.dispatchCommand(any(), any()), never());
            verify(player).sendMessage(changedMessage());
        }
    }

    @Test
    void doesNotRunTheCommandWhenRejectedWhileTheImageIsCheckedAgain() {
        var download = new CompletableFuture<ImageContentHasher.DownloadedImage>();
        serve(download);

        try (var bukkit = mockBukkit()) {
            assertTrue(manager.approve("request-1", "Moderator"));
            assertTrue(manager.reject("request-1", "Moderator")); // clicked while the image is re-downloaded

            download.complete(new ImageContentHasher.DownloadedImage(APPROVED_HASH, new byte[0]));
            runScheduledTask();

            bukkit.verify(() -> Bukkit.dispatchCommand(any(), any()), never());
        }
    }

    @Test
    void doesNotRunTheCommandWhenRejectedBeforeTheScheduledReplay() {
        when(contentHasher.requiresContentHash(URL)).thenReturn(false); // URL-hash path

        try (var bukkit = mockBukkit()) {
            assertTrue(manager.approve("request-1", "Moderator"));
            assertTrue(manager.reject("request-1", "Moderator"));
            runScheduledTask();

            bukkit.verify(() -> Bukkit.dispatchCommand(any(), any()), never());
        }
    }

    private void serve(CompletableFuture<ImageContentHasher.DownloadedImage> download) {
        when(contentHasher.download(URL)).thenReturn(download);
    }

    private static Component changedMessage() {
        return Component.text(MessageConfig.Message.IMAGE_CHANGED.toString());
    }

    private MockedStatic<Bukkit> mockBukkit() {
        MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class);
        bukkit.when(() -> Bukkit.getPlayer(playerId)).thenReturn(player);
        bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
        bukkit.when(() -> Bukkit.dispatchCommand(player, COMMAND)).thenReturn(true);
        return bukkit;
    }

    private void runScheduledTask() {
        var task = ArgumentCaptor.forClass(Runnable.class);
        verify(scheduler).runTask(eq(plugin), task.capture());
        task.getValue().run();
    }

    private MockedStatic<Bukkit> approve() {
        MockedStatic<Bukkit> bukkit = mockBukkit();
        assertTrue(manager.approve("request-1", "Moderator"));
        runScheduledTask();
        return bukkit;
    }
}
