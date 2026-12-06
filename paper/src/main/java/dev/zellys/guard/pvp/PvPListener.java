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
package dev.zellys.guard.pvp;

import dev.zellys.guard.text.Messages;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.link.NexusLink;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public class PvPListener implements Listener {
    private final ZellysGuard plugin;
    private final PvPManager manager;

    public PvPListener(ZellysGuard plugin, PvPManager manager) {
        this.plugin = plugin;
        this.manager = manager;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPvPDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        Player attacker = resolveAttacker(event.getDamager());
        if (attacker == null || attacker.equals(victim)) {
            return;
        }
        if (dev.zellys.guard.link.CitizensLink.isNpc(victim) || dev.zellys.guard.link.CitizensLink.isNpc(attacker)
                || NexusLink.shouldSkipAuth(victim) || NexusLink.shouldSkipAuth(attacker)) {
            return;
        }

        if (plugin != null && plugin.worldProfileService() != null) {
            var profile = plugin.worldProfileService().getProfile(victim.getWorld().getName());
            if (profile.isPresent() && !profile.get().pvp()) {
                event.setCancelled(true);
                Messages.send(attacker, plugin.translator(), TranslationKey.PVP_DISABLED);
                return;
            }
        }

        int newbieMinutes = plugin == null || plugin.guardConfig() == null ? 0 : plugin.guardConfig().pvpNewbieProtectionMinutes();
        if (newbieMinutes > 0) {
            if (manager.newbieMinutesLeft(victim, newbieMinutes) > 0) {
                event.setCancelled(true);
                Messages.send(attacker, plugin.translator(), TranslationKey.PVP_NEWBIE_TARGET);
                return;
            }
            long own = manager.newbieMinutesLeft(attacker, newbieMinutes);
            if (own > 0) {
                event.setCancelled(true);
                Messages.send(attacker, plugin.translator(), TranslationKey.PVP_NEWBIE_SELF, own);
                return;
            }
        }

        if (!manager.isPvPEnabled(victim.getUniqueId()) || !manager.isPvPEnabled(attacker.getUniqueId())) {
            event.setCancelled(true);
            Messages.send(attacker, plugin.translator(), TranslationKey.PVP_DISABLED);
        }
    }

    @EventHandler
    public void onPlayerJoin(org.bukkit.event.player.PlayerJoinEvent event) {
        manager.restore(event.getPlayer());
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        if (event == null || event.getPlayer() == null || manager == null) {
            return;
        }
        int cooldown = plugin != null && plugin.guardConfig() != null
                ? plugin.guardConfig().pvpToggleCooldownSeconds()
                : 30;
        manager.cleanupOnQuit(event.getPlayer().getUniqueId(), cooldown);
    }

    public static Player resolveAttacker(Entity damager) {
        if (damager instanceof Player p) {
            return p;
        }
        if (damager instanceof Projectile proj && proj.getShooter() instanceof Player shooter) {
            return shooter;
        }
        return null;
    }
}
