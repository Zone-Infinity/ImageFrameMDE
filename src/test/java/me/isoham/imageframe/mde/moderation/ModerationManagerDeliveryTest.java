// SPDX-FileCopyrightText: 2026 Soham Dokhale (iSoham, Zone-Infinity)
// SPDX-License-Identifier: GPL-3.0-or-later

package me.isoham.imageframe.mde.moderation;

import me.isoham.imageframe.mde.config.Config;
import me.isoham.imageframe.mde.config.MessageConfig;
import me.isoham.imageframe.mde.storage.DatabaseManager;
import me.isoham.imageframe.mde.storage.ModerationRequest;
import me.isoham.imageframe.mde.storage.RequestRepository;
import me.isoham.imageframe.mde.storage.RequestStatus;
import me.isoham.imageframe.mde.storage.URLRepository;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Decisions made while the player is offline must reach them when they join, exactly once.
 * Uses a real SQLite database, so the delivered flag is exercised end to end.
 */
class ModerationManagerDeliveryTest {

    private static final String APPROVED = "APPROVED_MESSAGE";
    private static final String REJECTED = "REJECTED_MESSAGE";

    @TempDir
    Path dataFolder;

    private final JavaPlugin plugin = mock(JavaPlugin.class);
    private final Config config = mock(Config.class);
    private final MessageConfig messages = mock(MessageConfig.class);
    private final BukkitScheduler scheduler = mock(BukkitScheduler.class);
    private final UUID playerId = UUID.randomUUID();
    private final Player player = mock(Player.class);

    private DatabaseManager database;
    private RequestRepository requests;
    private ModerationManager manager;
    private final Queue<Runnable> later = new ArrayDeque<>();
    private boolean imageFrameBusy;
    private MockedStatic<Bukkit> bukkit;
    private boolean online;

    @BeforeEach
    void setUp() throws Exception {
        when(plugin.getDataFolder()).thenReturn(dataFolder.toFile());
        when(plugin.getLogger()).thenReturn(mock(Logger.class));
        when(config.getMaxPendingRequestsPerPlayer()).thenReturn(10);
        when(config.getMessages()).thenReturn(messages);
        when(messages.get(MessageConfig.Message.MODERATION_APPROVED)).thenReturn(APPROVED);
        when(messages.get(MessageConfig.Message.MODERATION_REJECTED)).thenReturn(REJECTED);
        when(player.getUniqueId()).thenReturn(playerId);
        when(player.getName()).thenReturn("TestPlayer");
        when(player.isOnline()).thenAnswer(invocation -> online);

        database = new DatabaseManager(plugin);
        requests = new RequestRepository(database.getConnection());
        manager = new ModerationManager(plugin, new URLRepository(database.getConnection()), requests, config) {
            @Override
            boolean isImageFrameBusy(UUID uuid) {
                return imageFrameBusy;
            }
        };

        // runTask runs immediately, as the main thread would; delayed tasks wait for drain().
        when(scheduler.runTask(eq(plugin), any(Runnable.class))).thenAnswer(invocation -> {
            invocation.getArgument(1, Runnable.class).run();
            return null;
        });
        when(scheduler.runTaskLater(eq(plugin), any(Runnable.class), anyLong())).thenAnswer(invocation -> {
            later.add(invocation.getArgument(1, Runnable.class));
            return null;
        });
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
        bukkit.when(() -> Bukkit.getPlayer(playerId)).thenAnswer(invocation -> online ? player : null);
        bukkit.when(() -> Bukkit.dispatchCommand(any(), anyString())).thenReturn(true);
    }

    @AfterEach
    void tearDown() throws Exception {
        bukkit.close();
        database.close();
    }

    @Test
    void approvalWhileOfflineRunsTheCommandOnJoin() {
        String id = request("/imageframe create art https://example.invalid/a.png 1 1");

        online = false;
        assertTrue(manager.approve(id, "Moderator"));
        verify(player, never()).sendMessage(anyString());
        verifyDispatched(0, "imageframe create art https://example.invalid/a.png 1 1");

        online = true;
        deliver();
        verify(player).sendMessage(APPROVED);
        verifyDispatched(1, "imageframe create art https://example.invalid/a.png 1 1");
    }

    @Test
    void rejectionWhileOfflineIsAnnouncedOnJoinWithoutRunningTheCommand() {
        String id = request("/imageframe create art https://example.invalid/a.png 1 1");

        online = false;
        assertTrue(manager.reject(id, "Moderator"));

        online = true;
        deliver();
        verify(player).sendMessage(REJECTED);
        bukkit.verify(() -> Bukkit.dispatchCommand(any(), anyString()), never());
    }

    @Test
    void decisionsAreDeliveredOnlyOnce() {
        String id = request("/imageframe create art https://example.invalid/a.png 1 1");
        online = false;
        manager.approve(id, "Moderator");

        online = true;
        deliver();
        deliver();

        verify(player, times(1)).sendMessage(APPROVED);
        verifyDispatched(1, "imageframe create art https://example.invalid/a.png 1 1");
    }

    @Test
    void approvalWhileOnlineIsDeliveredImmediatelyAndNotAgainOnJoin() {
        String id = request("/imageframe create art https://example.invalid/a.png 1 1");

        online = true;
        manager.approve(id, "Moderator");
        drain();
        verify(player).sendMessage(APPROVED);
        verifyDispatched(1, "imageframe create art https://example.invalid/a.png 1 1");

        deliver(); // player rejoins later
        verify(player, times(1)).sendMessage(APPROVED);
        verifyDispatched(1, "imageframe create art https://example.invalid/a.png 1 1");
    }

    @Test
    void aChangedDecisionIsDeliveredAgain() {
        String id = request("/imageframe refresh art https://example.invalid/a.png");

        online = true;
        manager.approve(id, "Moderator");
        drain();

        online = false;
        manager.reject(id, "Moderator");

        online = true;
        deliver();
        verify(player).sendMessage(REJECTED);
    }

    @Test
    void severalDecisionsAreDeliveredOldestFirst() {
        String first = request("/imageframe create one https://example.invalid/1.png 1 1");
        String second = request("/imageframe create two https://example.invalid/2.png 1 1");

        online = false;
        manager.approve(second, "Moderator");
        manager.approve(first, "Moderator");

        online = true;
        deliver();

        InOrder order = inOrder(Bukkit.class);
        order.verify(bukkit, () -> Bukkit.dispatchCommand(player, "imageframe create one https://example.invalid/1.png 1 1"));
        order.verify(bukkit, () -> Bukkit.dispatchCommand(player, "imageframe create two https://example.invalid/2.png 1 1"));
    }

    @Test
    void nothingIsDeliveredToAPlayerWhoLeftBeforeTheDelayedJoinTask() {
        String id = request("/imageframe create art https://example.invalid/a.png 1 1");
        online = false;
        manager.approve(id, "Moderator");

        deliver(); // join task fires after the player already left
        verify(player, never()).sendMessage(anyString());

        online = true;
        deliver(); // still waiting for them next time
        verify(player).sendMessage(APPROVED);
    }

    @Test
    void approvalsWaitForImageFrameToFinishThePreviousMap() {
        String first = request("/imageframe create one https://example.invalid/1.png 1 1");
        String second = request("/imageframe create two https://example.invalid/2.png 1 1");
        String rejected = request("/imageframe create three https://example.invalid/3.png 1 1");
        online = false;
        manager.approve(first, "Moderator");
        manager.approve(second, "Moderator");
        manager.reject(rejected, "Moderator");

        online = true;
        manager.deliverDecisions(player);
        verifyDispatched(1, "imageframe create one https://example.invalid/1.png 1 1");
        verifyDispatched(0, "imageframe create two https://example.invalid/2.png 1 1");

        imageFrameBusy = true; // ImageFrame is still creating map "one"
        runLater();
        runLater();
        verifyDispatched(0, "imageframe create two https://example.invalid/2.png 1 1");

        imageFrameBusy = false;
        drain();
        verifyDispatched(1, "imageframe create two https://example.invalid/2.png 1 1");
        verify(player, times(2)).sendMessage(APPROVED);
        verify(player).sendMessage(REJECTED);
    }

    @Test
    void remainingApprovalsWaitForTheNextJoinIfThePlayerLeaves() {
        String first = request("/imageframe create one https://example.invalid/1.png 1 1");
        String second = request("/imageframe create two https://example.invalid/2.png 1 1");
        online = false;
        manager.approve(first, "Moderator");
        manager.approve(second, "Moderator");

        online = true;
        manager.deliverDecisions(player);
        online = false; // leaves before the second command is dispatched
        drain();
        verifyDispatched(0, "imageframe create two https://example.invalid/2.png 1 1");

        online = true;
        deliver(); // next join
        verifyDispatched(1, "imageframe create one https://example.invalid/1.png 1 1");
        verifyDispatched(1, "imageframe create two https://example.invalid/2.png 1 1");
    }

    private void deliver() {
        manager.deliverDecisions(player);
        drain();
    }

    /** Runs the tasks that are currently scheduled for later, once. */
    private void runLater() {
        List<Runnable> tasks = new ArrayList<>(later);
        later.clear();
        tasks.forEach(Runnable::run);
    }

    /** Lets time pass until no more tasks are scheduled. */
    private void drain() {
        for (int i = 0; i < 100 && !later.isEmpty(); i++) {
            runLater();
        }
        assertTrue(later.isEmpty(), "delivery never finished");
    }

    private long clock = 1;

    private String request(String command) {
        String id = UUID.randomUUID().toString();
        String url = command.split("\\s+")[3];
        try {
            requests.insert(new ModerationRequest(id, playerId.toString(), "TestPlayer", command, url,
                    "hash-" + id, RequestStatus.PENDING, clock++));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        return id;
    }

    private void verifyDispatched(int times, String command) {
        bukkit.verify(() -> Bukkit.dispatchCommand(player, command), times(times));
    }
}
