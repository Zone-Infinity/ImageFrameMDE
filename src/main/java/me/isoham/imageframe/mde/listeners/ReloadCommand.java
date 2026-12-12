// SPDX-FileCopyrightText: 2026 Soham Dokhale (iSoham, Zone-Infinity)
// SPDX-License-Identifier: GPL-3.0-or-later


package me.isoham.imageframe.mde.listeners;

import me.isoham.imageframe.mde.config.Config;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.jspecify.annotations.NonNull;

public class ReloadCommand implements CommandExecutor {

    private final Config config;

    public ReloadCommand(Config config) {
        this.config = config;
    }

    @Override
    public boolean onCommand(
            @NonNull CommandSender sender,
            @NonNull Command command,
            @NonNull String label,
            @NonNull String[] args
    ) {

        if (!sender.hasPermission("imageframemde.reload")) {
            sender.sendMessage(Component.text("You do not have permission to run this command.",NamedTextColor.RED));

            return true;
        }

        config.reload();

        sender.sendMessage(
                Component.text("ImageFrameMDE configuration reloaded.",NamedTextColor.GREEN));

        return true;
    }
}
