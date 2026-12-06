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
package dev.zellys.guard.dialog;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.graves.GraveManager;
import dev.zellys.guard.graves.GravesModule;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class GravesMenuDialog {
    private GravesMenuDialog() {
    }

    public static void show(@NotNull ZellysGuard plugin, @NotNull Player player) {
        show(plugin, player, DialogOrigin.NONE);
    }

    public static void show(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull DialogOrigin backOrigin) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null) {
            DialogUnavailable.notify(plugin, player);
            return;
        }

        Translator t = plugin.translator();
        Component title = Component.text(
                GuardDialogStyles.stripColor(t.get(TranslationKey.GRAVE_MENU_TITLE)),
                GuardDialogStyles.PASTEL_GOLD,
                TextDecoration.BOLD
        );

        GraveManager manager = null;
        if (plugin.modules() != null && plugin.modules().get("graves").orElse(null) instanceof GravesModule gm) {
            manager = gm.manager();
        }
        List<Location> graves = manager != null ? manager.getGraves(player.getUniqueId()) : List.of();

        List<DialogBodyEntry> body = List.of(
                DialogChrome.breadcrumb(t, TranslationKey.HUB_GRAVES),
                DialogBodyEntry.icon(Material.SKELETON_SKULL, Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.GRAVE_MENU_HEADER)), GuardDialogStyles.SOFT_GRAY)),
                DialogBodyEntry.text(Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.GRAVE_MENU_ACTIVE_COUNT, Integer.toString(graves.size()))), GuardDialogStyles.GOLD_ACCENT))
        );

        List<DialogButton> actions = new ArrayList<>();
        int row = 1;
        for (GraveManager.Grave grave : manager != null ? manager.of(player.getUniqueId()) : List.<GraveManager.Grave>of()) {
            Location at = grave.location();
            String dimension = at.getWorld() == null ? "?" : dev.zellys.guard.claim.ClaimInfo.dimension(t, at.getWorld());
            actions.add(new DialogButton("grave_" + row++,
                    Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.GRAVE_ROW, at.getBlockX(), at.getBlockY(), at.getBlockZ())), GuardDialogStyles.GOLD_ACCENT),
                    Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.GRAVE_ROW_TIP, dimension)), GuardDialogStyles.DARK_GRAY),
                    p -> showGrave(plugin, p, grave, backOrigin)));
        }
        actions.add(new DialogButton(
                "list",
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.GRAVE_MENU_LIST)), GuardDialogStyles.GOLD_ACCENT),
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.GRAVE_MENU_LIST_TIP)), GuardDialogStyles.DARK_GRAY),
                p -> {
                    bridge.closeDialog(p);
                    p.performCommand("zg graves list");
                }
        ));

        actions.add(new DialogButton(
                "locate",
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.GRAVE_MENU_LOCATE)), GuardDialogStyles.GOLD_ACCENT),
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.GRAVE_MENU_LOCATE_TIP)), GuardDialogStyles.DARK_GRAY),
                p -> {
                    bridge.closeDialog(p);
                    p.performCommand("zg graves locate");
                }
        ));

        actions.add(new DialogButton(
                "info",
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.GRAVE_MENU_INFO)), GuardDialogStyles.GOLD_ACCENT),
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.GRAVE_MENU_INFO_TIP)), GuardDialogStyles.DARK_GRAY),
                p -> {
                    bridge.closeDialog(p);
                    dev.zellys.guard.thread.ThreadRouter.owner(plugin, p, () -> p.performCommand("zg graves info"));
                }
        ));

        if (dev.zellys.guard.Permissions.ADMIN.has(player, plugin)) {
            actions.add(DialogChrome.settingsButton(plugin, "graves", DialogOrigin.GRAVES, () -> show(plugin, player, backOrigin)));
        }

        DialogButton exit = DialogNavigation.backButton(plugin, backOrigin, null);

        bridge.showMultiAction(player, title, body, DialogChrome.grouped(actions, t,
                DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_OVERVIEW, "grave_*", "list", "info"),
                DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_USE, "locate")), exit, 2);
    }

    public static void showGrave(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull GraveManager.Grave grave, @NotNull DialogOrigin backOrigin) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null) {
            DialogUnavailable.notify(plugin, player);
            return;
        }
        Translator t = plugin.translator();
        var cfg = plugin.guardConfig();
        Component title = Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.GRAVE_MENU_TITLE)), GuardDialogStyles.PASTEL_GOLD, TextDecoration.BOLD);
        Location at = grave.location();
        int minutes = cfg == null ? 60 : cfg.graveExpirationMinutes();
        long left = GraveManager.remainingMillis(grave, System.currentTimeMillis(), minutes);
        String time = left < 0 ? t.get(TranslationKey.GRAVE_TIME_UNLIMITED) : t.get(TranslationKey.GRAVE_TIME_LEFT, (left + 59_999) / 60_000);
        String dimension = at.getWorld() == null ? "?" : dev.zellys.guard.claim.ClaimInfo.dimension(t, at.getWorld());
        List<DialogBodyEntry> body = List.of(
                DialogChrome.breadcrumb(t, TranslationKey.HUB_GRAVES, TranslationKey.GRAVE_MENU_DETAIL),
                DialogBodyEntry.icon(Material.SKELETON_SKULL, Component.text(GuardDialogStyles.stripColor(
                        t.get(TranslationKey.GRAVE_MENU_DETAIL_INFO, at.getBlockX(), at.getBlockY(), at.getBlockZ(), dimension, time)), GuardDialogStyles.SOFT_GRAY)));
        List<DialogButton> actions = new ArrayList<>();
        if (cfg == null || cfg.gravesBool("path.enabled", true)) {
            int seconds = cfg == null ? 10 : cfg.gravesInt("path.duration_seconds", 10);
            actions.add(new DialogButton("grave_path",
                    Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.GRAVE_MENU_PATH)), GuardDialogStyles.GOLD_ACCENT),
                    Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.GRAVE_MENU_PATH_TIP, seconds)), GuardDialogStyles.DARK_GRAY),
                    p -> {
                        bridge.closeDialog(p);
                        showPath(plugin, p, grave);
                    }));
        }
        boolean teleport = cfg != null && cfg.gravesBool("teleport.enabled", false);
        if (teleport && (player.hasPermission(GRAVE_TELEPORT_PERMISSION) || player.hasPermission(dev.zellys.guard.Permissions.BYPASS.node()))) {
            int cost = cfg.gravesInt("teleport.cost_levels", 0);
            actions.add(new DialogButton("grave_teleport",
                    Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.GRAVE_MENU_TELEPORT)), GuardDialogStyles.GOLD_ACCENT),
                    Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.GRAVE_MENU_TELEPORT_TIP, cost,
                            cfg.gravesInt("teleport.cooldown_seconds", 300))), GuardDialogStyles.DARK_GRAY),
                    p -> {
                        bridge.closeDialog(p);
                        teleport(plugin, p, grave);
                    }));
        }
        DialogButton back = DialogNavigation.backButton(plugin, DialogOrigin.GRAVES, p -> show(plugin, p, backOrigin));
        bridge.showMultiAction(player, title, body, actions, back, 1);
    }

    public static final String GRAVE_TELEPORT_PERMISSION = dev.zellys.guard.Permissions.GRAVES_TELEPORT.node();

    public static void showPath(ZellysGuard plugin, Player player, GraveManager.Grave grave) {
        var cfg = plugin.guardConfig();
        Translator t = plugin.translator();
        Location target = grave.location().clone().add(0.5, 1, 0.5);
        if (target.getWorld() == null || !target.getWorld().equals(player.getWorld())) {
            String dimension = target.getWorld() == null ? "?" : dev.zellys.guard.claim.ClaimInfo.dimension(t, target.getWorld());
            dev.zellys.guard.text.Messages.send(player, t, TranslationKey.GRAVE_PATH_OTHER_WORLD, dimension,
                    target.getBlockX(), target.getBlockY(), target.getBlockZ());
            return;
        }
        int seconds = Math.max(1, cfg == null ? 10 : cfg.gravesInt("path.duration_seconds", 10));
        int length = Math.max(4, cfg == null ? 48 : cfg.gravesInt("path.length_blocks", 48));
        org.bukkit.Particle particle = dev.zellys.guard.region.RegionOutline.particle(
                cfg == null ? "END_ROD" : cfg.gravesString("path.particle", "END_ROD"), org.bukkit.Particle.END_ROD);
        long until = System.currentTimeMillis() + seconds * 1000L;
        player.getScheduler().runAtFixedRate(plugin, task -> {
            if (!player.isOnline() || System.currentTimeMillis() > until || !player.getWorld().equals(target.getWorld())) {
                task.cancel();
                return;
            }
            for (Location point : pathPoints(player.getLocation().add(0, 1, 0), target, length)) {
                player.spawnParticle(particle, point, 1, 0, 0, 0, 0);
            }
        }, null, 1L, 10L);
        dev.zellys.guard.text.Messages.send(player, t, TranslationKey.GRAVE_PATH_SHOWN, seconds);
    }

    public static List<Location> pathPoints(Location from, Location to, int maxBlocks) {
        List<Location> points = new ArrayList<>();
        org.bukkit.util.Vector delta = to.toVector().subtract(from.toVector());
        double distance = delta.length();
        if (distance < 0.5) {
            return points;
        }
        org.bukkit.util.Vector step = delta.normalize();
        double limit = Math.min(distance, maxBlocks);
        for (double d = 1; d <= limit; d += 1) {
            points.add(from.clone().add(step.clone().multiply(d)));
        }
        return points;
    }

    public static void teleport(ZellysGuard plugin, Player player, GraveManager.Grave grave) {
        var cfg = plugin.guardConfig();
        Translator t = plugin.translator();
        GraveManager manager = plugin.modules() != null && plugin.modules().get("graves").orElse(null) instanceof GravesModule gm ? gm.manager() : null;
        if (cfg == null || manager == null || !cfg.gravesBool("teleport.enabled", false)) {
            return;
        }
        boolean bypass = player.hasPermission(dev.zellys.guard.Permissions.BYPASS.node());
        if (!bypass && !player.hasPermission(GRAVE_TELEPORT_PERMISSION)) {
            dev.zellys.guard.text.Messages.send(player, t, TranslationKey.CMD_NO_PERMISSION);
            return;
        }
        long now = System.currentTimeMillis();
        long wait = bypass ? 0 : manager.cooldownLeft(player.getUniqueId(), now, cfg.gravesInt("teleport.cooldown_seconds", 300));
        if (wait > 0) {
            dev.zellys.guard.text.Messages.send(player, t, TranslationKey.GRAVE_TELEPORT_COOLDOWN, (wait + 999) / 1000);
            return;
        }
        int cost = bypass ? 0 : Math.max(0, cfg.gravesInt("teleport.cost_levels", 0));
        if (player.getLevel() < cost) {
            dev.zellys.guard.text.Messages.send(player, t, TranslationKey.GRAVE_TELEPORT_COST, cost);
            return;
        }
        player.setLevel(player.getLevel() - cost);
        manager.markTeleport(player.getUniqueId(), now);
        int height = Math.max(1, grave.original().size());
        player.teleportAsync(grave.location().clone().add(0.5, height + 0.1, 0.5));
        dev.zellys.guard.text.Messages.send(player, t, TranslationKey.GRAVE_TELEPORTED);
    }
}
