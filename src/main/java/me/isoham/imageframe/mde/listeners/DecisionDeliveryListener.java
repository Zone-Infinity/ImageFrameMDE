// SPDX-FileCopyrightText: 2026 Soham Dokhale (iSoham, Zone-Infinity)
// SPDX-License-Identifier: GPL-3.0-or-later

package me.isoham.imageframe.mde.listeners;

import me.isoham.imageframe.mde.moderation.ModerationManager;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Delivers moderation decisions that were made while the player was offline: the
 * approved/rejected message, and the original command of approved requests.
 */
public class DecisionDeliveryListener implements Listener {
    // Wait until the player has fully loaded in before re-running commands that give them items.
    private static final long DELIVERY_DELAY_TICKS = 40L;

    private final JavaPlugin plugin;
    private final ModerationManager moderationManager;

    public DecisionDeliveryListener(JavaPlugin plugin, ModerationManager moderationManager) {
        this.plugin = plugin;
        this.moderationManager = moderationManager;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> moderationManager.deliverDecisions(player),
                DELIVERY_DELAY_TICKS);
    }
}
