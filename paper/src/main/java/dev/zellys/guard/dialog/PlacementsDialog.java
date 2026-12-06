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
import dev.zellys.guard.claim.ClaimBlocks;
import dev.zellys.guard.claim.ClaimInfo;
import dev.zellys.guard.claim.ClaimModule;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.region.Cuboid;
import dev.zellys.guard.region.Region;
import dev.zellys.guard.region.RegionManager;
import dev.zellys.guard.region.RegionsModule;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** "Placements": the player's own claims and protection stones with coordinates and dimension, plus the hub stat lines. */
public final class PlacementsDialog {

    private PlacementsDialog() {}

    static RegionManager manager(ZellysGuard plugin) {
        if (plugin.modules() == null) return null;
        return plugin.modules().get("regions").filter(RegionsModule.class::isInstance)
            .map(m -> ((RegionsModule) m).manager()).orElse(null);
    }

    /** Stat lines for the user hub (claim blocks used/total, claim count, stones used/limit). Empty when no module applies. */
    static List<DialogBodyEntry> stats(ZellysGuard plugin, Player player) {
        List<DialogBodyEntry> out = new ArrayList<>();
        RegionManager regions = manager(plugin);
        if (regions == null) return out;
        Translator t = plugin.translator();
        ClaimBlocks blocks = ClaimModule.blocks(plugin);
        if (blocks != null && blocks.enabled()) {
            long claims = ClaimInfo.ownedBy(regions.all(), player.getUniqueId()).size();
            out.add(DialogBodyEntry.text(Component.text(GuardDialogStyles.stripColor(
                t.get(TranslationKey.HUB_STATS_CLAIMS, ClaimBlocks.used(regions, player.getUniqueId()), blocks.total(player.getUniqueId()), claims)), GuardDialogStyles.SOFT_GRAY)));
        }
        dev.zellys.guard.stones.StonesModule stones = plugin.modules().get("stones")
            .filter(dev.zellys.guard.stones.StonesModule.class::isInstance)
            .map(dev.zellys.guard.stones.StonesModule.class::cast).orElse(null);
        if (stones != null && stones.manager() != null) {
            out.add(DialogBodyEntry.text(Component.text(GuardDialogStyles.stripColor(
                t.get(TranslationKey.HUB_STATS_STONES, ownedStones(regions, player).size(), stones.manager().maxPerPlayer())), GuardDialogStyles.SOFT_GRAY)));
        }
        return out;
    }

    static List<Region> ownedStones(RegionManager regions, Player player) {
        List<Region> list = new ArrayList<>();
        for (Region r : regions.all()) {
            if (r.name().startsWith(dev.zellys.guard.stones.StoneManager.PREFIX) && r.owners().contains(player.getUniqueId())) list.add(r);
        }
        list.sort(java.util.Comparator.comparingLong(Region::createdAt).thenComparing(Region::name));
        return list;
    }

    public static void show(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull DialogOrigin backOrigin, int page) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null) {
            DialogUnavailable.notify(plugin, player);
            return;
        }
        Translator t = plugin.translator();
        RegionManager regions = manager(plugin);
        List<Region> claims = regions == null ? List.of() : ClaimInfo.ownedBy(regions.all(), player.getUniqueId());
        List<Region> stones = regions == null ? List.of() : ownedStones(regions, player);
        List<Region> all = new ArrayList<>(claims);
        all.addAll(stones);
        int size = DialogChrome.perPage(DialogChrome.pageSize(plugin), 0);
        int totalPages = Math.max(1, (all.size() + size - 1) / size);
        int safe = Math.max(0, Math.min(page, totalPages - 1));

        List<DialogBodyEntry> body = new ArrayList<>();
        body.add(DialogChrome.breadcrumb(t, TranslationKey.HUB_PLACEMENTS));
        if (all.isEmpty()) {
            body.add(DialogBodyEntry.text(Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.PLACEMENTS_EMPTY)), GuardDialogStyles.SOFT_GRAY)));
        }
        List<DialogButton> actions = new ArrayList<>();
        int from = safe * size;
        for (int i = from; i < Math.min(all.size(), from + size); i++) {
            Region region = all.get(i);
            if (!(region.shape() instanceof Cuboid c)) continue;
            boolean claim = i < claims.size();
            String dim = ClaimInfo.dimension(t, c.world());
            if (claim) {
                String where = t.get(TranslationKey.CLAIM_SELECTOR_ROW, c.minX(), c.minZ(), dim, ClaimBlocks.area(c));
                actions.add(new DialogButton("claim_" + i,
                    Component.text(GuardDialogStyles.stripColor(ClaimInfo.label(t, claims, region)), GuardDialogStyles.GOLD_ACCENT)
                        .append(Component.text(" " + GuardDialogStyles.stripColor(where), GuardDialogStyles.SOFT_GRAY)),
                    Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.PLACEMENTS_CLAIM_TIP)
                        + ClaimMenuDialog.lockCountLine(t, region)), GuardDialogStyles.DARK_GRAY),
                    p -> {
                        ClaimModule module = ClaimModule.of(plugin);
                        if (module != null && module.getCommand() != null) module.getCommand().select(p, region);
                        DialogNavigation.cameFrom(p, "claim", () -> show(plugin, p, backOrigin, page));
                        ClaimMenuDialog.show(plugin, p, region, DialogOrigin.ROOT_MENU);
                    }));
            } else {
                int cx = (c.minX() + c.maxX()) / 2, cy = (c.minY() + c.maxY()) / 2, cz = (c.minZ() + c.maxZ()) / 2;
                String where = t.get(TranslationKey.PLACEMENTS_STONE_ROW, cx, cy, cz, dim);
                actions.add(new DialogButton("stone_" + i,
                    Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_STONES)), GuardDialogStyles.SOFT_BLUE)
                        .append(Component.text(" " + GuardDialogStyles.stripColor(where), GuardDialogStyles.SOFT_GRAY)),
                    Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.PLACEMENTS_STONE_TIP)), GuardDialogStyles.DARK_GRAY),
                    p -> show(plugin, p, backOrigin, safe)));
            }
        }
        if (totalPages > 1) {
            actions.addAll(DialogChrome.paginationRow(plugin, safe, totalPages,
                p -> show(plugin, p, backOrigin, safe - 1), p -> show(plugin, p, backOrigin, safe + 1)));
        }
        DialogButton exit = DialogNavigation.backButton(plugin, backOrigin, p -> UserMenuDialog.show(plugin, p, DialogOrigin.NONE));
        Component title = Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.PLACEMENTS_TITLE)), GuardDialogStyles.PASTEL_GOLD, TextDecoration.BOLD);
        bridge.showMultiAction(player, title, body, actions, exit, 1);
    }
}
