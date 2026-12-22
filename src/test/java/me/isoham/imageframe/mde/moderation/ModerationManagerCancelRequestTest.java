// SPDX-FileCopyrightText: 2026 Soham Dokhale (iSoham, Zone-Infinity)
// SPDX-License-Identifier: GPL-3.0-or-later

package me.isoham.imageframe.mde.moderation;

import me.isoham.imageframe.mde.config.Config;
import me.isoham.imageframe.mde.storage.ModerationRequest;
import me.isoham.imageframe.mde.storage.RequestRepository;
import me.isoham.imageframe.mde.storage.URLRepository;
import me.isoham.imageframe.mde.storage.URLStatus;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ModerationManagerCancelRequestTest {

    private final JavaPlugin plugin = mock(JavaPlugin.class);
    private final URLRepository urls = mock(URLRepository.class);
    private final RequestRepository requests = mock(RequestRepository.class);
    private final Config config = mock(Config.class);
    private final ModerationManager manager = new ModerationManager(plugin, urls, requests, config);

    @Test
    void cancelRequestDeletesPendingRowAndCleansCaches() throws Exception {
        when(plugin.getLogger()).thenReturn(mock(Logger.class));
        when(config.getMaxPendingRequestsPerPlayer()).thenReturn(1);
        when(urls.getStatus("image-hash")).thenReturn(URLStatus.UNKNOWN);

        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getName()).thenReturn("TestPlayer");

        String id = manager.createRequest(player, "/imageframe create example", "https://example.invalid/image", "image-hash");
        assertTrue(manager.isRateLimited(player));

        ArgumentCaptor<ModerationRequest> captor = ArgumentCaptor.forClass(ModerationRequest.class);
        verify(requests).insert(captor.capture());
        ModerationRequest saved = captor.getValue();
        when(requests.findById(id)).thenReturn(Optional.of(saved));
        when(requests.deletePendingById(id)).thenReturn(true);

        assertTrue(manager.cancelRequest(id));

        verify(requests).deletePendingById(id);
        assertFalse(manager.isRateLimited(player));
        assertEquals(URLStatus.UNKNOWN, manager.check("image-hash"));
    }

    @Test
    void cancelRequestDoesNothingForMissingRequest() throws Exception {
        when(requests.findById("missing")).thenReturn(Optional.empty());
        assertFalse(manager.cancelRequest("missing"));
    }

    @Test
    void failedInsertDoesNotLeaveRequestInPendingCaches() throws Exception {
        when(plugin.getLogger()).thenReturn(mock(Logger.class));
        when(config.getMaxPendingRequestsPerPlayer()).thenReturn(1);
        when(urls.getStatus("image-hash")).thenReturn(URLStatus.UNKNOWN);
        doThrow(new Exception("database unavailable")).when(requests).insert(any());

        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getName()).thenReturn("TestPlayer");

        assertThrows(IllegalStateException.class, () -> manager.createRequest(
                player,
                "/imageframe create example",
                "https://example.invalid/image",
                "image-hash"
        ));

        assertFalse(manager.isRateLimited(player));
        assertEquals(URLStatus.UNKNOWN, manager.check("image-hash"));
    }

    @Test
    void failedDeleteKeepsRequestInPendingCaches() throws Exception {
        when(plugin.getLogger()).thenReturn(mock(Logger.class));
        when(config.getMaxPendingRequestsPerPlayer()).thenReturn(1);
        when(urls.getStatus("image-hash")).thenReturn(URLStatus.UNKNOWN);

        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getName()).thenReturn("TestPlayer");

        String id = manager.createRequest(player, "/imageframe create example", "https://example.invalid/image", "image-hash");
        ArgumentCaptor<ModerationRequest> captor = ArgumentCaptor.forClass(ModerationRequest.class);
        verify(requests).insert(captor.capture());
        when(requests.findById(id)).thenReturn(Optional.of(captor.getValue()));
        when(requests.deletePendingById(id)).thenReturn(false);

        assertFalse(manager.cancelRequest(id));
        assertTrue(manager.isRateLimited(player));
        assertEquals(URLStatus.PENDING, manager.check("image-hash"));
    }
}
