/*
 * Copyright (c) 2026 Zar
 *
 * This file is part of Zelly's Guard <https://github.com/Zaynr-Ecosystem/Zelly-s-Guard>.
 *
 * Zelly's Guard is free software: you can redistribute it and/or modify it
 * under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version. It is distributed WITHOUT ANY
 * WARRANTY. See the LICENSE file at the root of this repository.
 */
package dev.zellys.guard.combat;

import dev.zellys.guard.text.Messages;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.link.NexusLink;
import dev.zellys.guard.thread.ThreadRouter;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

public class CombatListener implements Listener {
    private final ZellysGuard plugin;
    private final CombatManager manager;

    public CombatListener(CombatManager manager) {
        this(null, manager);
    }

    public CombatListener(ZellysGuard plugin, CombatManager manager) {
        this.plugin = plugin;
        this.manager = manager;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent e) {
        if (e.getEntity() instanceof Player p && e.getDamager() instanceof Player damager) {
            if (dev.zellys.guard.link.CitizensLink.isNpc(p) || dev.zellys.guard.link.CitizensLink.isNpc(damager)
                    || NexusLink.shouldSkipAuth(p) || NexusLink.shouldSkipAuth(damager)) {
                return;
            }
            int duration = plugin != null && plugin.guardConfig() != null
                    ? plugin.guardConfig().combatTagDurationSeconds()
                    : 15;
            manager.tag(p, duration);
            manager.tag(damager, duration);

            boolean disableElytra = plugin != null && plugin.guardConfig() != null && plugin.guardConfig().combatDisableElytra();
            boolean showActionbar = plugin != null && plugin.guardConfig() != null && plugin.guardConfig().combatActionbarTimer();
            Component tagMsg = showActionbar
                    ? Messages.of(plugin.translator(), Messages.Tone.WARNING, TranslationKey.COMBAT_TAGGED, duration)
                    : null;

            if (disableElytra && p.isGliding()) {
                p.setGliding(false);
            }
            if (tagMsg != null) {
                Messages.deliver(p, TranslationKey.COMBAT_TAGGED, tagMsg);
            }

            if (disableElytra || tagMsg != null) {
                Runnable damagerUpdate = () -> {
                    if (!damager.isOnline()) {
                        return;
                    }
                    if (disableElytra && damager.isGliding()) {
                        damager.setGliding(false);
                    }
                    if (tagMsg != null) {
                        Messages.deliver(damager, TranslationKey.COMBAT_TAGGED, tagMsg);
                    }
                };
                if (plugin != null && plugin.getServer() != null) {
                    ThreadRouter.owner(plugin, damager, damagerUpdate);
                } else {
                    damagerUpdate.run();
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        if (player == null) {
            return;
        }
        if (NexusLink.shouldSkipAuth(player)) {
            manager.untag(player);
            return;
        }
        if (manager.isTagged(player) && !player.isDead() && event.getReason() != PlayerQuitEvent.QuitReason.KICKED
                && plugin != null && plugin.guardConfig() != null && plugin.guardConfig().combatPunishDisconnect()) {
            punish(player, plugin.guardConfig().combatPunishAction());
        }
        manager.untag(player);
    }

    private void punish(Player player, String action) {
        switch (action.toUpperCase(Locale.ROOT)) {
            case "KILL" -> player.setHealth(0.0);
            case "DROP_INVENTORY" -> dropInventory(player);
            case "DROP_ALL" -> {
                dropInventory(player);
                dropExperience(player);
            }
            case "COMMANDS" -> runCommands(player.getName(), plugin.guardConfig().combatPunishCommands());
            case "NONE" -> { }
            default -> announce(player.getName());
        }
    }

    private static void dropInventory(Player player) {
        PlayerInventory inventory = player.getInventory();
        for (ItemStack item : inventory.getContents()) {
            if (item != null && !item.isEmpty()) {
                player.getWorld().dropItemNaturally(player.getLocation(), item);
            }
        }
        inventory.clear();
    }

    private static void dropExperience(Player player) {
        int amount = Math.min(player.getLevel() * 7, 100);
        if (amount > 0) {
            player.getWorld().spawn(player.getLocation(), ExperienceOrb.class, orb -> orb.setExperience(amount));
        }
        player.setLevel(0);
        player.setExp(0f);
        player.setTotalExperience(0);
    }

    private void runCommands(String name, List<String> commands) {
        ThreadRouter.global(plugin, () -> {
            for (String command : commands) {
                String line = command.replace("<player>", name);
                plugin.getServer().dispatchCommand(plugin.getServer().getConsoleSender(),
                        line.startsWith("/") ? line.substring(1) : line);
            }
        });
    }

    private void announce(String name) {
        Component message = Messages.of(plugin.translator(), Messages.Tone.WARNING, TranslationKey.COMBAT_LOGOUT_PENALTY, name);
        plugin.getServer().getOnlinePlayers().forEach(online -> online.sendMessage(message));
        plugin.getLogger().info(plugin.translator().get(TranslationKey.COMBAT_LOGOUT_PENALTY, name));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        if (!manager.isTagged(player) || player.hasPermission(dev.zellys.guard.Permissions.BYPASS.node())) {
            return;
        }
        java.util.List<String> blocked = plugin == null || plugin.guardConfig() == null
                ? dev.zellys.guard.config.GuardConfig.DEFAULT_COMBAT_BLOCKED : plugin.guardConfig().combatBlockedCommands();
        if (matches(event.getMessage(), blocked)) {
            event.setCancelled(true);
            notifyBlocked(player);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        PlayerTeleportEvent.TeleportCause cause = event.getCause();
        if ((cause == PlayerTeleportEvent.TeleportCause.ENDER_PEARL || cause == PlayerTeleportEvent.TeleportCause.CONSUMABLE_EFFECT)
                && manager.isTagged(event.getPlayer()) && !event.getPlayer().hasPermission(dev.zellys.guard.Permissions.BYPASS.node())) {
            event.setCancelled(true);
            notifyBlocked(event.getPlayer());
        }
    }

    private void notifyBlocked(Player player) {
        if (plugin != null && plugin.translator() != null) {
            Messages.send(player, plugin.translator(), TranslationKey.COMBAT_BLOCKED);
        }
    }

    static boolean matches(String message, java.util.Collection<String> labels) {
        return dev.zellys.guard.command.CommandLabels.match(dev.zellys.guard.command.CommandLabels.split(message), labels) >= 0;
    }
}
