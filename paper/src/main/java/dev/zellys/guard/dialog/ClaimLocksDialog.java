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

import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.claim.ClaimCommand;
import dev.zellys.guard.claim.ClaimInfo;
import dev.zellys.guard.claim.ClaimModule;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.link.ClaimLockBridge;
import dev.zellys.guard.region.Region;
import dev.zellys.guard.region.TrustLevel;
import dev.zellys.guard.text.Messages;
import dev.zellys.guard.thread.ThreadRouter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class ClaimLocksDialog {
    private record Row(Location location, String blockKey, String lockName, UUID owner, String icon) {
    }

    private ClaimLocksDialog() {
    }

    public static void show(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull Region claim, int page,
                            @NotNull DialogOrigin backOrigin) {
        ClaimLockBridge locks = ClaimLockBridge.active();
        if (locks == null) {
            Messages.send(player, plugin.translator(), TranslationKey.CLAIM_LOCKS_UNAVAILABLE);
            return;
        }
        if (!mayManage(plugin, player, claim)) {
            Messages.send(player, plugin.translator(), TranslationKey.CMD_NO_PERMISSION);
            return;
        }
        after(plugin, player, locks.load(claim), inside -> list(plugin, player, locks, claim, inside, page, backOrigin));
    }

    private static void list(ZellysGuard plugin, Player player, ClaimLockBridge locks, Region claim,
                             List<ClaimLockBridge.Entry> inside, int page, DialogOrigin backOrigin) {
        List<ClaimLockBridge.Entry> own = locks.ownerLocks(claim, inside);
        List<ClaimLockBridge.Entry> members = locks.memberLocks(claim, inside);
        List<ClaimLockBridge.Entry> all = Stream.concat(own.stream(), members.stream()).toList();
        int strays = locks.strayLocks(claim, inside).size();
        int perPage = plugin.guardConfig() == null ? 8
            : Math.max(1, plugin.guardConfig().claimsInt("block_locks.locks_per_page", 8));
        int size = DialogChrome.perPage(perPage, strays > 0 ? 1 : 0);
        int pages = Math.max(1, (all.size() + size - 1) / size);
        int shown = Math.max(0, Math.min(page, pages - 1));
        List<CompletableFuture<Row>> reads = all.subList(shown * size, Math.min(all.size(), (shown + 1) * size)).stream()
            .map(entry -> entry.location().getWorld().getChunkAtAsync(entry.location())
                .thenApply(chunk -> read(locks, entry)))
            .toList();
        after(plugin, player, CompletableFuture.allOf(reads.toArray(CompletableFuture[]::new)), done -> render(plugin, player,
            claim, backOrigin, reads.stream().map(CompletableFuture::join).filter(Objects::nonNull).toList(),
            own.size(), members.size(), strays, shown, pages));
    }

    private static <T> void after(ZellysGuard plugin, Player player, CompletableFuture<T> work, Consumer<T> then) {
        work.thenAccept(result -> ThreadRouter.owner(plugin, player, () -> then.accept(result))).exceptionally(failed -> {
            plugin.getLogger().log(java.util.logging.Level.WARNING,
                plugin.translator().get(TranslationKey.CLAIM_LOCKS_OPEN_FAILED), failed);
            return null;
        });
    }

    private static Row read(ClaimLockBridge locks, ClaimLockBridge.Entry entry) {
        Block block = entry.location().getBlock();
        if (!entry.owner().equals(locks.locks().owner(block))) {
            return null;
        }
        return new Row(entry.location(), block.translationKey(), locks.locks().name(block), entry.owner(),
            block.getType().getKey().toString());
    }

    private static void render(ZellysGuard plugin, Player player, Region claim, DialogOrigin backOrigin, List<Row> rows,
                               int own, int members, int strays, int page, int pages) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null) {
            DialogUnavailable.notify(plugin, player);
            return;
        }
        Translator t = plugin.translator();
        List<DialogBodyEntry> body = new ArrayList<>();
        body.add(DialogChrome.breadcrumb(t, TranslationKey.HUB_REGIONS, TranslationKey.CLAIM_MENU_TITLE, TranslationKey.CLAIM_LOCKS_NAME));
        body.add(DialogBodyEntry.icon(Material.TRIPWIRE_HOOK,
            gray(t.get(TranslationKey.CLAIM_LOCKS_HEADER, ClaimInfo.label(plugin, claim), own, members))));
        if (own + members == 0) {
            body.add(DialogBodyEntry.text(gray(t.get(TranslationKey.CLAIM_LOCKS_EMPTY))));
        }
        List<DialogButton> actions = new ArrayList<>();
        int index = 0;
        for (Row row : rows) {
            Location at = row.location();
            Component label = Component.translatable(row.blockKey(), GuardDialogStyles.GOLD_ACCENT)
                .append(Component.text(row.lockName().isBlank() ? "" : " " + GuardDialogStyles.stripColor(row.lockName()),
                    GuardDialogStyles.PASTEL_MINT))
                .append(Component.text(" " + GuardDialogStyles.stripColor(t.get(TranslationKey.CLAIM_LOCKS_ROW,
                    at.getBlockX(), at.getBlockY(), at.getBlockZ(), ClaimCommand.nameOf(plugin, row.owner()))), GuardDialogStyles.SOFT_GRAY));
            actions.add(new DialogButton("lock_" + index++, label,
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.CLAIM_LOCKS_ROW_TIP)), GuardDialogStyles.DARK_GRAY),
                p -> open(plugin, p, claim, page, backOrigin, at), row.icon()));
        }
        if (strays > 0) {
            actions.add(new DialogButton("remove_strangers",
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.CLAIM_LOCKS_REMOVE_STRANGERS, strays)),
                    GuardDialogStyles.PASTEL_CORAL),
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.CLAIM_LOCKS_REMOVE_STRANGERS_TIP)),
                    GuardDialogStyles.DARK_GRAY),
                p -> confirmRemoveStrangers(plugin, p, claim, page, backOrigin)));
        }
        actions.addAll(DialogChrome.paginationRow(plugin, page, pages,
            p -> show(plugin, p, claim, page - 1, backOrigin),
            p -> show(plugin, p, claim, page + 1, backOrigin)));
        DialogButton back = DialogNavigation.backButton(plugin, DialogOrigin.CLAIMS,
            p -> ClaimMenuDialog.show(plugin, p, claim, backOrigin));
        Component title = Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.CLAIM_LOCKS_TITLE,
            ClaimInfo.label(plugin, claim))), GuardDialogStyles.PASTEL_GOLD, TextDecoration.BOLD);
        bridge.showMultiAction(player, title, body, actions, back, 1);
    }

    public static void open(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull Region claim, int page,
                            @NotNull DialogOrigin backOrigin, @NotNull Location at) {
        ClaimLockBridge locks = ClaimLockBridge.active();
        if (locks == null || !mayManage(plugin, player, claim)) {
            Messages.send(player, plugin.translator(),
                locks == null ? TranslationKey.CLAIM_LOCKS_UNAVAILABLE : TranslationKey.CMD_NO_PERMISSION);
            return;
        }
        if (!claim.shape().contains(at)) {
            Messages.send(player, plugin.translator(), TranslationKey.CLAIM_LOCKS_OPEN_FAILED);
            return;
        }
        at.getWorld().getChunkAtAsync(at).thenAccept(chunk -> ThreadRouter.region(plugin, at, () -> {
            Block block = at.getBlock();
            if (locks.locks().owner(block) == null || !locks.locks().open(player, block)) {
                Messages.send(player, plugin.translator(), TranslationKey.CLAIM_LOCKS_OPEN_FAILED);
                show(plugin, player, claim, page, backOrigin);
            }
        }));
    }

    public static void confirmRemoveStrangers(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull Region claim,
                                              int page, @NotNull DialogOrigin backOrigin) {
        ClaimLockBridge locks = ClaimLockBridge.active();
        if (locks == null || !mayManage(plugin, player, claim)) {
            return;
        }
        Translator t = plugin.translator();
        after(plugin, player, locks.load(claim), inside -> {
            int strays = locks.strayLocks(claim, inside).size();
            if (strays == 0) {
                Messages.send(player, t, TranslationKey.CLAIM_LOCKS_NO_STRANGERS, ClaimInfo.label(plugin, claim));
                return;
            }
            ClaimMenuDialog.confirm(plugin, player,
                t.get(TranslationKey.CLAIM_LOCKS_REMOVE_STRANGERS_CONFIRM, strays, ClaimInfo.label(plugin, claim)),
                p -> removeStrangers(plugin, p, claim, backOrigin),
                p -> show(plugin, p, claim, page, backOrigin));
        });
    }

    private static void removeStrangers(ZellysGuard plugin, Player player, Region claim, DialogOrigin backOrigin) {
        ClaimLockBridge locks = ClaimLockBridge.active();
        if (locks == null || !mayManage(plugin, player, claim)) {
            return;
        }
        after(plugin, player, locks.unlockStrays(claim), removed -> {
            Messages.send(player, plugin.translator(), TranslationKey.CLAIM_LOCKS_REMOVED, removed.done(), removed.queued());
            plugin.getLogger().info(plugin.translator().get(TranslationKey.CLAIM_LOCKS_AUDIT, player.getName(), removed.done(),
                ClaimInfo.label(plugin, claim), claim.id(), removed.queued()));
            show(plugin, player, claim, 0, backOrigin);
        });
    }

    private static boolean mayManage(ZellysGuard plugin, Player player, Region claim) {
        ClaimModule module = ClaimModule.of(plugin);
        return player.hasPermission(Permissions.BYPASS.node()) || module != null && module.regions() != null
            && module.regions().manager().allows(claim, player.getUniqueId(), TrustLevel.MANAGE);
    }

    private static Component gray(String text) {
        return Component.text(GuardDialogStyles.stripColor(text), GuardDialogStyles.SOFT_GRAY);
    }
}
