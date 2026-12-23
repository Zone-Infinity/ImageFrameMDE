// SPDX-FileCopyrightText: 2026 Soham Dokhale (iSoham, Zone-Infinity)
// SPDX-License-Identifier: GPL-3.0-or-later

package me.isoham.imageframe.mde.moderation;

import com.loohp.imageframe.ImageFrame;
import com.loohp.imageframe.objectholders.ImageMap;
import me.isoham.imageframe.mde.config.Config;
import me.isoham.imageframe.mde.config.MessageConfig;
import me.isoham.imageframe.mde.storage.*;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandException;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/**
 * Moderation decisions are reversible.
 * <p>
 * If a request is rejected after being approved,
 * the created ImageFrame map will be deleted to
 * ensure rejected images do not remain in-game.
 */

public class ModerationManager {
    // Time between re-running two approved commands for the same player.
    private static final long APPROVAL_SPACING_TICKS = 20L;

    private final JavaPlugin plugin;
    private final URLRepository urlRepository;
    private final RequestRepository requestRepository;
    private final Config config;

    private final Map<String, URLStatus> cache = new ConcurrentHashMap<>();
    private final Set<String> pendingHashes = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Integer> pendingRequests = new ConcurrentHashMap<>();
    // Players whose decisions are being delivered right now.
    private final Set<UUID> delivering = ConcurrentHashMap.newKeySet();

    public ModerationManager(JavaPlugin plugin, URLRepository urlRepository, RequestRepository requestRepository, Config config) {
        this.plugin = plugin;
        this.urlRepository = urlRepository;
        this.requestRepository = requestRepository;
        this.config = config;
    }

    public URLStatus check(String hash) {
        URLStatus cached = cache.get(hash);
        if (cached != null) {
            return cached;
        }

        if (pendingHashes.contains(hash)) {
            return URLStatus.PENDING;
        }

        try {
            URLStatus status = urlRepository.getStatus(hash);

            if (status != URLStatus.UNKNOWN) {
                cache.put(hash, status);
            }

            return status;
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to look up image moderation status for hash " + hash, e);
            return URLStatus.UNKNOWN;
        }
    }

    public String createRequest(Player player, String command, String url, String hash) {
        if (isRateLimited(player)) {
            return null;
        }

        UUID uuid = player.getUniqueId();
        String id = UUID.randomUUID().toString();
        ModerationRequest request = new ModerationRequest(
                id,
                uuid.toString(),
                player.getName(),
                command,
                url,
                hash,
                RequestStatus.PENDING,
                System.currentTimeMillis()
        );

        pendingRequests.merge(uuid, 1, Integer::sum);
        pendingHashes.add(hash);
        try {
            requestRepository.insert(request);
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE,
                    "Failed to save moderation request " + id + " for player " + request.playerName(), e);
        }

        return id;
    }

    public boolean approve(String requestId, String moderator) {
        try {
            Optional<ModerationRequest> optional = requestRepository.findById(requestId);
            if (optional.isEmpty()) {
                return false;
            }

            ModerationRequest req = optional.get();
            if (req.status() == RequestStatus.APPROVED) {
                plugin.getLogger().warning("Request " + requestId + " already approved: " + req.url());
                return false;
            }

            urlRepository.insertOrUpdate(
                    req.hash(),
                    req.url(),
                    URLStatus.APPROVED,
                    moderator
            );

            cache.put(req.hash(), URLStatus.APPROVED);
            requestRepository.updateStatus(requestId, RequestStatus.APPROVED);

            UUID uuid = UUID.fromString(req.playerUUID());
            scheduleDelivery(uuid);

            pendingRequests.computeIfPresent(uuid, (k, v) -> Math.max(0, v - 1));
            pendingHashes.remove(req.hash());

            return true;
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to approve moderation request " + requestId, e);
            return false;
        }
    }

    public boolean reject(String requestId, String moderator) {
        try {
            Optional<ModerationRequest> optional = requestRepository.findById(requestId);
            if (optional.isEmpty()) {
                return false;
            }

            ModerationRequest req = optional.get();
            if (req.status() == RequestStatus.REJECTED) {
                plugin.getLogger().warning("Request " + requestId + " already rejected: " + req.url());
                return false;
            }

            // If request was previously accepted, delete the image
            if (req.status() == RequestStatus.APPROVED) {
                String[] args = req.command().split("\\s+");
                if (args.length >= 3) {
                    String sub = args[1];
                    if (sub.equalsIgnoreCase("create") || sub.equalsIgnoreCase("overlay")) {
                        String name = args[2];
                        UUID creator = UUID.fromString(req.playerUUID());

                        try {
                            ImageMap map = ImageFrame.imageMapManager.getFromCreator(creator, name);
                            if (map != null) {
                                Bukkit.getScheduler().runTask(plugin, () ->
                                        ImageFrame.imageMapManager.deleteMap(map.getImageIndex())
                                );
                            }
                        } catch (Exception ignored) {
                            // map might not exist yet or was already deleted
                        }
                    }
                }
            }

            urlRepository.insertOrUpdate(
                    req.hash(),
                    req.url(),
                    URLStatus.REJECTED,
                    moderator
            );

            cache.put(req.hash(), URLStatus.REJECTED);
            requestRepository.updateStatus(requestId, RequestStatus.REJECTED);
            UUID uuid = UUID.fromString(req.playerUUID());
            scheduleDelivery(uuid);

            pendingRequests.computeIfPresent(uuid, (k, v) -> Math.max(0, v - 1));
            pendingHashes.remove(req.hash());

            return true;
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to reject moderation request " + requestId, e);
            return false;
        }
    }

    /**
     * Delivers new decisions right away if the player is online. Otherwise they stay undelivered
     * in the database until {@link #deliverDecisions(Player)} runs when the player joins.
     */
    private void scheduleDelivery(UUID uuid) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                deliverDecisions(player);
            }
        });
    }

    /**
     * Tells the player about every decision they haven't been told about yet, oldest first, and
     * re-runs the command of each approved request. Must run on the main thread: both callers
     * (a new decision and the player joining) go through here, so a decision is never delivered
     * twice.
     * <p>
     * ImageFrame creates one map per player at a time and refuses a second command while one is
     * queued, so approvals are dispatched one by one, waiting for ImageFrame between them. If the
     * player leaves partway through, the rest is delivered when they next join.
     */
    public void deliverDecisions(Player player) {
        if (!player.isOnline() || !delivering.add(player.getUniqueId())) {
            return;
        }
        deliverNext(player);
    }

    private void deliverNext(Player player) {
        UUID uuid = player.getUniqueId();
        if (!player.isOnline()) {
            delivering.remove(uuid);
            return;
        }

        List<ModerationRequest> decisions;
        try {
            decisions = requestRepository.findUndelivered(uuid);
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE,
                    "Failed to load undelivered moderation decisions for player " + player.getName(), e);
            delivering.remove(uuid);
            return;
        }

        for (ModerationRequest req : decisions) {
            if (req.status() == RequestStatus.APPROVED && isImageFrameBusy(uuid)) {
                break; // try again once ImageFrame has finished the previous map
            }

            try {
                // Mark first, so a command that fails isn't re-run on every join.
                requestRepository.markDelivered(req.id());
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE,
                        "Failed to mark moderation request " + req.id() + " as delivered", e);
                delivering.remove(uuid); // retried on the player's next join
                return;
            }

            if (req.status() == RequestStatus.REJECTED) {
                player.sendMessage(config.getMessages().get(MessageConfig.Message.MODERATION_REJECTED));
                continue;
            }

            if (req.status() == RequestStatus.APPROVED) {
                player.sendMessage(config.getMessages().get(MessageConfig.Message.MODERATION_APPROVED));
                replayApprovedCommand(player, req);
                break; // give ImageFrame time to queue this map before dispatching the next one
            }
        }

        if (decisions.stream().anyMatch(req -> req.status() == RequestStatus.APPROVED)) {
            // Re-reads the database next time, so only what is still undelivered is handled.
            Bukkit.getScheduler().runTaskLater(plugin, () -> deliverNext(player), APPROVAL_SPACING_TICKS);
        } else {
            delivering.remove(uuid);
        }
    }

    /** Whether ImageFrame is still creating a map for this player and would refuse another one. */
    boolean isImageFrameBusy(UUID uuid) {
        try {
            return ImageFrame.imageMapCreationTaskManager != null
                    && ImageFrame.imageMapCreationTaskManager.isCreatorInQueue(uuid);
        } catch (Exception | LinkageError e) {
            return false;
        }
    }

    private void replayApprovedCommand(Player player, ModerationRequest req) {
        try {
            if (!Bukkit.dispatchCommand(player, req.command().substring(1))) {
                plugin.getLogger().warning("No target found while dispatching command: " + player.getName());
            }
        } catch (CommandException e) {
            plugin.getLogger().log(Level.SEVERE,
                    "Failed to dispatch approved image command for request " + req.id()
                            + " and player " + req.playerName(), e);
        }
    }

    public void loadStartupCaches() {
        try {
            requestRepository.loadPendingCache(pendingRequests, pendingHashes);

            plugin.getLogger().info("Moderation caches loaded! Pending players: "
                    + pendingRequests.size()
                    + ", pending URLs: "
                    + pendingHashes.size());

        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to load pending moderation caches at startup", e);
        }
    }

    public boolean isRateLimited(Player player) {
        UUID uuid = player.getUniqueId();
        int pending = pendingRequests.getOrDefault(uuid, 0);
        return pending >= config.getMaxPendingRequestsPerPlayer();
    }
}
