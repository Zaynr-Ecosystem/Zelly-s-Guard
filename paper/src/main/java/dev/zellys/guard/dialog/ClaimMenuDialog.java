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

import dev.zellys.guard.text.Messages;
import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.claim.ClaimBlocks;
import dev.zellys.guard.claim.ClaimCommand;
import dev.zellys.guard.claim.ClaimInfo;
import dev.zellys.guard.claim.ClaimModule;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.link.ClaimLockBridge;
import dev.zellys.guard.region.Cuboid;
import dev.zellys.guard.region.Region;
import dev.zellys.guard.region.RegionCommand;
import dev.zellys.guard.region.TrustLevel;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class ClaimMenuDialog {
    public static final List<String> FLAGS = dev.zellys.guard.region.FlagRegistry.ids();

    private ClaimMenuDialog() {}

    /** What a claim screen opens first: nothing to manage, the only claim, or the selector (2 or more claims). */
    public enum Entry { NONE, DIRECT, SELECT }

    public static @NotNull Entry entryFor(int manageable) {
        return manageable <= 0 ? Entry.NONE : manageable == 1 ? Entry.DIRECT : Entry.SELECT;
    }

    /** Claims of one selector page, from 0; the page is clamped into range. */
    public static @NotNull <T> List<T> pageOf(@NotNull List<T> all, int page, int size) {
        int pages = Math.max(1, (all.size() + size - 1) / size);
        int from = Math.max(0, Math.min(page, pages - 1)) * size;
        return all.subList(from, Math.min(all.size(), from + size));
    }

    public static void show(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull DialogOrigin backOrigin) {
        ClaimModule module = ClaimModule.of(plugin);
        if (module == null || module.getCommand() == null) {
            return;
        }
        List<Region> owned = module.getCommand().manageableClaims(player);
        // Standing in a claim you manage opens that claim, whatever the number of claims; the selector is for players in none.
        Region here = module.getCommand().findManagedClaim(player);
        if (here != null) {
            show(plugin, player, here, backOrigin);
            return;
        }
        switch (entryFor(owned.size())) {
            case DIRECT -> show(plugin, player, owned.get(0), backOrigin);
            default -> showSelector(plugin, player, backOrigin, (p, c) -> show(plugin, p, c, backOrigin));
        }
    }

    static Region current(ZellysGuard plugin, Player player) {
        ClaimModule module = ClaimModule.of(plugin);
        if (module == null || module.getCommand() == null) {
            return null;
        }
        java.util.UUID chosen = module.tool() != null ? module.tool().getSession(player).getMenuClaim() : null;
        Region picked = chosen == null || module.regions() == null ? null : module.regions().manager().getRegion(chosen);
        return picked != null ? picked : module.getCommand().findManagedClaim(player);
    }

    public static void show(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull Region claim, @NotNull DialogOrigin backOrigin) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null) {
            DialogUnavailable.notify(plugin, player);
            return;
        }
        ClaimModule module = ClaimModule.of(plugin);
        if (module.tool() != null) {
            module.tool().getSession(player).setMenuClaim(claim.id());
        }
        Translator t = plugin.translator();
        List<DialogBodyEntry> body = new ArrayList<>();
        body.add(DialogChrome.breadcrumb(t, TranslationKey.HUB_REGIONS, TranslationKey.CLAIM_MENU_TITLE));
        int area = claim.shape() instanceof Cuboid c ? ClaimBlocks.area(c) : 0;
        String owner = claim.owners().isEmpty() ? "-" : ClaimCommand.nameOf(plugin, claim.owners().iterator().next());
        body.add(DialogBodyEntry.icon(Material.GOLDEN_SHOVEL, gray(t.get(TranslationKey.CLAIM_MENU_HEADER, owner, area, claim.trust().size()))));
        body.add(DialogBodyEntry.text(gray(ClaimInfo.describe(plugin, claim))));
        ClaimBlocks blocks = ClaimModule.blocks(plugin);
        if (blocks != null && blocks.enabled() && module.regions() != null) {
            int used = ClaimBlocks.used(module.regions().manager(), player.getUniqueId());
            int total = blocks.total(player.getUniqueId());
            body.add(DialogBodyEntry.text(gray(t.get(TranslationKey.CLAIM_BLOCKS_STATUS, Math.max(0, total - used), used, total))));
        }
        boolean owns = claim.owners().contains(player.getUniqueId()) || player.hasPermission(Permissions.BYPASS.node());

        List<DialogButton> actions = new ArrayList<>();
        actions.add(section(t, TranslationKey.CLAIM_MENU_SECTION_VIEW));
        actions.add(button("show_borders", t.get(TranslationKey.CLAIM_MENU_BORDERS), t.get(TranslationKey.CLAIM_MENU_BORDERS_TIP), p -> {
            bridge.closeDialog(p);
            module.getCommand().showBorders(p, claim);
        }));
        actions.add(button("locate", t.get(TranslationKey.CLAIM_MENU_LOCATE), t.get(TranslationKey.CLAIM_MENU_LOCATE_TIP), p -> {
            bridge.closeDialog(p);
            module.getCommand().locate(p, claim);
        }));
        if (module.getCommand() != null && module.getCommand().manageableClaims(player).size() > 1) {
            actions.add(button("change_claim", t.get(TranslationKey.CLAIM_MENU_SELECT_TITLE), t.get(TranslationKey.CLAIM_MENU_SELECT_HEADER),
                p -> showSelector(plugin, p, backOrigin, (q, c) -> show(plugin, q, c, backOrigin))));
        }
        actions.add(section(t, TranslationKey.CLAIM_MENU_SECTION_PEOPLE));
        actions.add(button("members", t.get(TranslationKey.CLAIM_MENU_MEMBERS), t.get(TranslationKey.CLAIM_MENU_MEMBERS_TIP),
            p -> showMembers(plugin, p, backOrigin)));
        actions.add(button("add_member", t.get(TranslationKey.CLAIM_MENU_ADD), t.get(TranslationKey.CLAIM_MENU_ADD_TIP),
            p -> showAddMember(plugin, p, backOrigin)));
        actions.add(button("flags_page", t.get(TranslationKey.CLAIM_MENU_FLAGS_PAGE), t.get(TranslationKey.CLAIM_MENU_FLAGS_PAGE_TIP),
            p -> showFlags(plugin, p, claim, backOrigin)));
        ClaimLockBridge locks = ClaimLockBridge.active();
        if (locks != null) {
            actions.add(button("claim_locks", t.get(TranslationKey.CLAIM_LOCKS_BUTTON, locks.countText(claim)),
                t.get(TranslationKey.CLAIM_LOCKS_BUTTON_TIP), p -> ClaimLocksDialog.show(plugin, p, claim, 0, backOrigin)));
        }
        actions.add(section(t, TranslationKey.CLAIM_MENU_SECTION_EDIT));
        boolean greetings = plugin.guardConfig() == null || plugin.guardConfig().claimsBool("greetings.enabled", true);
        if (greetings) {
            for (String textFlag : RegionCommand.TEXT_FLAGS) {
                TranslationKey label = "greeting".equals(textFlag) ? TranslationKey.CLAIM_MENU_GREETING : TranslationKey.CLAIM_MENU_FAREWELL;
                boolean on = claim.flags().get(textFlag) != null && claim.flags().bool(textFlag + "-enabled", true);
                actions.add(valueButton("text_" + textFlag, t.get(label), t.get(on ? TranslationKey.CLAIM_STATE_ON : TranslationKey.CLAIM_STATE_OFF),
                    on ? GuardDialogStyles.PASTEL_MINT : GuardDialogStyles.SOFT_GRAY, t.get(TranslationKey.CLAIM_MENU_TEXT_TIP),
                    p -> showTextFlag(plugin, p, backOrigin, textFlag, label)));
            }
        }
        actions.add(valueButton("rename", t.get(TranslationKey.CLAIM_MENU_RENAME), ClaimInfo.label(plugin, claim), GuardDialogStyles.SOFT_GRAY,
            t.get(TranslationKey.CLAIM_MENU_RENAME_TIP), p -> showRename(plugin, p, claim, backOrigin)));
        actions.add(button("wand", t.get(TranslationKey.CLAIM_MENU_WAND), t.get(TranslationKey.CLAIM_MENU_WAND_TIP), p -> {
            p.performCommand("zg claim wand");
            bridge.closeDialog(p);
        }));
        boolean subdividing = module.tool() != null && module.tool().getSession(player).isSubdivide();
        actions.add(button("subdivide", t.get(subdividing ? TranslationKey.CLAIM_MENU_SUBDIVIDE_STOP : TranslationKey.CLAIM_MENU_SUBDIVIDE),
            t.get(TranslationKey.CLAIM_MENU_SUBDIVIDE_TIP), p -> {
                p.performCommand("zg claim subdivide");
                show(plugin, p, claim, backOrigin);
            }));
        if (owns) {
            actions.add(button("transfer", t.get(TranslationKey.CLAIM_MENU_TRANSFER), t.get(TranslationKey.CLAIM_MENU_TRANSFER_TIP),
                p -> showTransfer(plugin, p, claim, backOrigin)));
        }
        if (blocks != null && blocks.enabled()) {
            actions.add(button("claim_blocks", t.get(TranslationKey.CLAIM_MENU_BLOCKS), t.get(TranslationKey.CLAIM_MENU_BLOCKS_TIP), p -> {
                p.performCommand("zg claim blocks");
                show(plugin, p, claim, backOrigin);
            }));
        }
        if (Permissions.ADMIN_T2.has(player, plugin)) {
            actions.add(button("adjust_blocks", t.get(TranslationKey.CLAIM_MENU_ADJUST_BLOCKS), t.get(TranslationKey.CLAIM_MENU_ADJUST_BLOCKS_TIP),
                p -> showAdjustBlocks(plugin, p, backOrigin)));
        }
        if (Permissions.ADMIN.has(player, plugin)) {
            actions.add(DialogChrome.settingsButton(plugin, "claims", DialogOrigin.CLAIMS, () -> show(plugin, player, claim, backOrigin)));
        }
        if (owns) {
            actions.add(DialogChrome.dangerSection(t));
            actions.add(new DialogButton("abandon",
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.CLAIM_MENU_ABANDON)), GuardDialogStyles.PASTEL_CORAL),
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.CLAIM_MENU_ABANDON_TIP)), GuardDialogStyles.DARK_GRAY),
                p -> confirmAbandon(plugin, p, claim, backOrigin)));
        }
        body.add(DialogBodyEntry.text(gray(t.get(TranslationKey.CLAIM_MENU_RESIZE_HINT))));

        DialogOrigin shownOrigin = backOrigin == DialogOrigin.NONE && DialogNavigation.hasCameFrom(player, "claim") ? DialogOrigin.CLAIMS : backOrigin;
        DialogButton exit = DialogNavigation.backButton(plugin, shownOrigin, DialogNavigation.returning("claim", p -> {
            if (backOrigin == DialogOrigin.REGIONS) {
                RegionMenuDialog.show(plugin, p, DialogOrigin.ROOT_MENU);
            } else {
                DialogNavigation.navigateBack(plugin, p, backOrigin);
            }
        }));
        bridge.showMultiAction(player, title(t), body, actions, exit, 2);
    }

    public static void confirmAbandon(ZellysGuard plugin, Player player, Region claim, DialogOrigin backOrigin) {
        ClaimModule module = ClaimModule.of(plugin);
        confirm(plugin, player, plugin.translator().get(TranslationKey.CLAIM_MENU_ABANDON_CONFIRM, ClaimInfo.label(plugin, claim)), q -> {
            module.getCommand().abandon(q, claim);
            DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, q);
            if (bridge != null) {
                bridge.closeDialog(q);
            }
        }, q -> show(plugin, q, claim, backOrigin));
    }

    public static void showFlags(ZellysGuard plugin, Player player, Region claim, DialogOrigin backOrigin) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        ClaimModule module = ClaimModule.of(plugin);
        if (bridge == null || module == null) {
            DialogUnavailable.notify(plugin, player);
            return;
        }
        if (module.tool() != null) {
            module.tool().getSession(player).setMenuClaim(claim.id());
        }
        Translator t = plugin.translator();
        List<DialogBodyEntry> body = List.of(
            DialogChrome.breadcrumb(t, TranslationKey.HUB_REGIONS, TranslationKey.CLAIM_MENU_TITLE, TranslationKey.CLAIM_MENU_FLAGS_PAGE),
            DialogBodyEntry.text(gray(t.get(TranslationKey.CLAIM_MENU_FLAGS_HEADER, ClaimInfo.label(plugin, claim)))));
        List<String> flags = new ArrayList<>(FLAGS);
        if (claim.parent() != null) {
            flags.add("inherit");
        }
        List<DialogButton> actions = new ArrayList<>();
        for (String flag : flags) {
            boolean allowed = effectiveAllowed(module, claim, flag);
            actions.add(valueButton("flag_" + flag, flagName(t, flag), stateName(t, claim, flag, allowed), stateColour(allowed),
                flagTip(t, flag), p -> {
                    if (module.regions() != null) {
                        RegionCommand.applyFlag(plugin, module.regions().store(), p, claim, flag, nextStateFor(claim, flag), true);
                    }
                    showFlags(plugin, p, claim, backOrigin);
                }));
        }
        DialogButton back = DialogNavigation.backButton(plugin, DialogOrigin.CLAIMS, p -> show(plugin, p, claim, backOrigin));
        bridge.showMultiAction(player, title(t), body, DialogChrome.grouped(actions, t,
            DialogChrome.Group.of(TranslationKey.CLAIM_FLAGS_GROUP_BUILD, "flag_build", "flag_protected-blocks", "flag_interact", "flag_use", "flag_chest-access"),
            DialogChrome.Group.of(TranslationKey.CLAIM_FLAGS_GROUP_DAMAGE, "flag_pvp", "flag_explosions", "flag_fire", "flag_mob-griefing", "flag_mob-spawning"),
            DialogChrome.Group.of(TranslationKey.CLAIM_FLAGS_GROUP_VISITORS, "flag_entry", "flag_item-drop", "flag_item-pickup", "flag_inherit")), back, 2);
    }

    static void showRename(ZellysGuard plugin, Player player, Region claim, DialogOrigin backOrigin) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        ClaimModule module = ClaimModule.of(plugin);
        if (bridge == null || module == null) {
            return;
        }
        Translator t = plugin.translator();
        int max = plugin.guardConfig() == null ? 32 : plugin.guardConfig().claimsInt("names.max_length", 32);
        List<DialogBodyEntry> body = List.of(
            DialogChrome.breadcrumb(t, TranslationKey.HUB_REGIONS, TranslationKey.CLAIM_MENU_TITLE, TranslationKey.CLAIM_MENU_RENAME),
            DialogBodyEntry.text(gray(t.get(TranslationKey.CLAIM_MENU_RENAME_TIP))));
        DialogTextField field = new DialogTextField("claim_name", Component.text(t.get(TranslationKey.CLAIM_MENU_RENAME)),
            ClaimInfo.label(plugin, claim), max, DialogTextField.DEFAULT_WIDTH, t.get(TranslationKey.CLAIM_MENU_TEXT_SAVE));
        DialogButton back = DialogNavigation.backButton(plugin, DialogOrigin.CLAIMS, p -> show(plugin, p, claim, backOrigin));
        bridge.showValueInput(player, title(t), PiiGuard.withWarning(plugin, body), field, PiiGuard.guard(plugin, player, raw -> {
            module.getCommand().rename(player, claim, raw);
            show(plugin, player, claim, backOrigin);
        }, () -> showRename(plugin, player, claim, backOrigin)), back);
    }

    static void showTransfer(ZellysGuard plugin, Player player, Region claim, DialogOrigin backOrigin) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null) {
            return;
        }
        Translator t = plugin.translator();
        List<DialogBodyEntry> body = List.of(
            DialogChrome.breadcrumb(t, TranslationKey.HUB_REGIONS, TranslationKey.CLAIM_MENU_TITLE, TranslationKey.CLAIM_MENU_TRANSFER),
            DialogBodyEntry.text(gray(t.get(TranslationKey.CLAIM_MENU_TRANSFER_TIP))));
        DialogTextField field = new DialogTextField("claim_transfer", Component.text(t.get(TranslationKey.CLAIM_MENU_TRANSFER)),
            "", 16, DialogTextField.DEFAULT_WIDTH, t.get(TranslationKey.CLAIM_MENU_TEXT_SAVE));
        DialogButton back = DialogNavigation.backButton(plugin, DialogOrigin.CLAIMS, p -> show(plugin, p, claim, backOrigin));
        bridge.showValueInput(player, title(t), body, field, raw -> {
            String name = raw == null ? "" : raw.trim();
            if (name.isEmpty()) {
                show(plugin, player, claim, backOrigin);
                return;
            }
            confirm(plugin, player, t.get(TranslationKey.CLAIM_MENU_TRANSFER_CONFIRM, ClaimInfo.label(plugin, claim), name), q -> {
                q.performCommand("zg claim transfer " + name);
                bridge.closeDialog(q);
            }, q -> show(plugin, q, claim, backOrigin));
        }, back);
    }

    private static net.kyori.adventure.text.format.TextColor stateColour(boolean allowed) {
        return allowed ? GuardDialogStyles.PASTEL_CORAL : GuardDialogStyles.PASTEL_MINT;
    }

    public static boolean effectiveAllowed(ClaimModule module, Region claim, String flag) {
        dev.zellys.guard.region.RegionManager manager = module == null || module.regions() == null ? null : module.regions().manager();
        Object explicit = manager == null ? claim.flags().get(flag) : manager.explicitFlag(claim, flag);
        if (explicit != null) {
            return dev.zellys.guard.common.region.AccessRules.flag(explicit, true);
        }
        return !dev.zellys.guard.region.FlagRegistry.protectsByDefault(flag, manager == null ? null : manager.flagDefaults());
    }

    public static void showSelector(ZellysGuard plugin, Player player, DialogOrigin backOrigin,
                                    java.util.function.BiConsumer<Player, Region> then) {
        showSelector(plugin, player, backOrigin, then, 0);
    }

    public static void showSelector(ZellysGuard plugin, Player player, DialogOrigin backOrigin,
                                    java.util.function.BiConsumer<Player, Region> then, int page) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        ClaimModule module = ClaimModule.of(plugin);
        Translator t = plugin.translator();
        if (module == null || module.getCommand() == null) {
            return;
        }
        List<Region> owned = module.getCommand().manageableClaims(player);
        if (owned.isEmpty()) {
            if (bridge == null) {
                Messages.send(player, t, TranslationKey.CLAIM_FIRST_CLAIM_HINT);
                return;
            }
            List<DialogBodyEntry> noClaim = List.of(
                DialogChrome.breadcrumb(t, TranslationKey.HUB_REGIONS, TranslationKey.CLAIM_MENU_TITLE),
                DialogBodyEntry.icon(Material.GOLDEN_SHOVEL, gray(t.get(TranslationKey.CLAIM_MENU_NO_CLAIM_HELP))));
            List<DialogButton> only = new ArrayList<>();
            only.add(button("wand", t.get(TranslationKey.CLAIM_MENU_WAND), t.get(TranslationKey.CLAIM_MENU_WAND_TIP), p -> {
                p.performCommand("zg claim wand");
                bridge.closeDialog(p);
            }));
            DialogButton exitNoClaim = DialogNavigation.backButton(plugin, backOrigin, null);
            bridge.showMultiAction(player, title(t), noClaim, only, exitNoClaim, 1);
            return;
        }
        if (bridge == null) {
            Messages.send(player, t, TranslationKey.CLAIM_SELECT_PROMPT);
            return;
        }
        List<DialogBodyEntry> body = List.of(
            DialogChrome.breadcrumb(t, TranslationKey.HUB_REGIONS, TranslationKey.CLAIM_MENU_TITLE, TranslationKey.CLAIM_MENU_SELECT_TITLE),
            DialogBodyEntry.text(gray(t.get(TranslationKey.CLAIM_MENU_SELECT_HEADER))));
        List<DialogButton> actions = new ArrayList<>();
        Region standing = module.getCommand().findManagedClaim(player);
        int size = DialogChrome.perPage(DialogChrome.pageSize(plugin), 0);
        int totalPages = Math.max(1, (owned.size() + size - 1) / size);
        int safe = Math.max(0, Math.min(page, totalPages - 1));
        int index = safe * size + 1;
        for (Region region : pageOf(owned, safe, size)) {
            Region picked = region;
            String label = ClaimInfo.label(t, owned, region);
            String where = region.shape() instanceof Cuboid c
                ? t.get(TranslationKey.CLAIM_SELECTOR_ROW, c.minX(), c.minZ(), ClaimInfo.dimension(t, c.world()), ClaimBlocks.area(c)) : "";
            actions.add(new DialogButton("claim_" + index++,
                Component.text(GuardDialogStyles.stripColor(label), GuardDialogStyles.GOLD_ACCENT)
                    .append(Component.text(" " + GuardDialogStyles.stripColor(where) + (standing != null && standing.id().equals(region.id())
                        ? " " + GuardDialogStyles.stripColor(t.get(TranslationKey.CLAIM_SELECTOR_HERE)) : ""), GuardDialogStyles.SOFT_GRAY)),
                Component.text(GuardDialogStyles.stripColor(ClaimInfo.describe(t, owned, region) + lockCountLine(t, region)),
                    GuardDialogStyles.DARK_GRAY),
                p -> {
                    module.getCommand().select(p, picked);
                    DialogNavigation.cameFrom(p, "claim", () -> showSelector(plugin, p, backOrigin, then, safe));
                    then.accept(p, picked);
                }));
        }
        if (totalPages > 1) {
            actions.addAll(DialogChrome.paginationRow(plugin, safe, totalPages,
                p -> showSelector(plugin, p, backOrigin, then, safe - 1), p -> showSelector(plugin, p, backOrigin, then, safe + 1)));
        }
        DialogButton exit = DialogNavigation.backButton(plugin, backOrigin, null);
        bridge.showMultiAction(player, title(t), body, actions, exit, 1);
    }

    static String lockCountLine(Translator t, Region claim) {
        ClaimLockBridge locks = ClaimLockBridge.active();
        return locks == null ? "" : "\n" + t.get(TranslationKey.CLAIM_LOCKS_COUNT_TIP, locks.countText(claim));
    }

    static void showMembers(ZellysGuard plugin, Player player, DialogOrigin rootOrigin) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        ClaimModule module = ClaimModule.of(plugin);
        Region claim = module != null && module.getCommand() != null ? current(plugin, player) : null;
        Translator t = plugin.translator();
        if (bridge == null || claim == null) {
            Messages.send(player, t, TranslationKey.CLAIM_SELECT_PROMPT);
            return;
        }
        List<DialogBodyEntry> body = new ArrayList<>();
        body.add(DialogChrome.breadcrumb(t, TranslationKey.HUB_REGIONS, TranslationKey.CLAIM_MENU_TITLE, TranslationKey.CLAIM_MENU_MEMBERS));
        List<DialogSelect> selects = new ArrayList<>();
        List<DialogFormAction> actions = new ArrayList<>();
        if (claim.trust().isEmpty()) {
            body.add(DialogBodyEntry.text(gray(t.get(TranslationKey.CMD_NONE))));
        } else {
            List<DialogSelect.Option> members = new ArrayList<>();
            for (Map.Entry<UUID, TrustLevel> entry : claim.trust().entrySet()) {
                members.add(new DialogSelect.Option(entry.getKey().toString(),
                    Component.text(ClaimCommand.nameOf(plugin, entry.getKey()) + ": " + levelName(t, entry.getValue()))));
            }
            selects.add(new DialogSelect("member", Component.text(t.get(TranslationKey.CLAIM_MENU_MEMBER_SELECT)), members, members.get(0).id()));
            selects.add(levelSelect(plugin, t));
            actions.add(formAction("apply_level", t.get(TranslationKey.CLAIM_MENU_APPLY_LEVEL), t.get(TranslationKey.CLAIM_MENU_APPLY_LEVEL_TIP),
                (p, values) -> applyChoice(plugin, module, p, rootOrigin, values.get("member"), TrustLevel.parse(values.get("level")))));
            actions.add(formAction("remove", t.get(TranslationKey.CLAIM_MENU_REMOVE), t.get(TranslationKey.CLAIM_MENU_REMOVE_TIP),
                (p, values) -> confirm(plugin, p, t.get(TranslationKey.CLAIM_MENU_REMOVE_CONFIRM, memberName(plugin, values.get("member"))),
                    q -> applyChoice(plugin, module, q, rootOrigin, values.get("member"), TrustLevel.NONE),
                    q -> showMembers(plugin, q, rootOrigin))));
        }
        actions.add(formAction("add_member", t.get(TranslationKey.CLAIM_MENU_ADD), t.get(TranslationKey.CLAIM_MENU_ADD_TIP),
            (p, values) -> showAddMember(plugin, p, rootOrigin)));
        DialogButton back = DialogNavigation.backButton(plugin, DialogOrigin.CLAIMS, p -> show(plugin, p, rootOrigin));
        bridge.showSelectForm(player, title(t), body, selects, actions, back);
    }


    private static void apply(ZellysGuard plugin, ClaimModule module, Player player, DialogOrigin rootOrigin,
                              UUID member, String name, TrustLevel level) {
        Region claim = current(plugin, player);
        if (claim != null) {
            module.getCommand().setTrust(player, claim, member, name, level);
        }
        showMembers(plugin, player, rootOrigin);
    }

    static void showAddMember(ZellysGuard plugin, Player player, DialogOrigin rootOrigin) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        ClaimModule module = ClaimModule.of(plugin);
        Region claim = module != null && module.getCommand() != null ? current(plugin, player) : null;
        Translator t = plugin.translator();
        if (bridge == null || claim == null) {
            return;
        }
        List<DialogSelect.Option> candidates = new ArrayList<>();
        for (Player online : plugin.getServer().getOnlinePlayers()) {
            if (!claim.owners().contains(online.getUniqueId()) && !claim.trust().containsKey(online.getUniqueId())) {
                candidates.add(new DialogSelect.Option(online.getUniqueId().toString(), Component.text(online.getName())));
            }
        }
        if (candidates.isEmpty()) {
            showAddMemberByName(plugin, player, rootOrigin);
            return;
        }
        candidates.sort(java.util.Comparator.comparing(o -> GuardDialogStyles.stripColor(
            net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(o.label())).toLowerCase(java.util.Locale.ROOT)));
        List<DialogBodyEntry> body = List.of(
            DialogChrome.breadcrumb(t, TranslationKey.HUB_REGIONS, TranslationKey.CLAIM_MENU_TITLE, TranslationKey.CLAIM_MENU_ADD));
        List<DialogSelect> selects = List.of(
            new DialogSelect("player", Component.text(t.get(TranslationKey.CLAIM_MENU_PLAYER_SELECT)), candidates, candidates.get(0).id()),
            levelSelect(plugin, t));
        List<DialogFormAction> actions = List.of(
            formAction("add", t.get(TranslationKey.CLAIM_MENU_ADD), t.get(TranslationKey.CLAIM_MENU_ADD_TIP), (p, values) ->
                applyChoice(plugin, module, p, rootOrigin, values.get("player"), TrustLevel.parse(values.get("level")))),
            formAction("type_name", t.get(TranslationKey.CLAIM_MENU_TYPE_NAME), t.get(TranslationKey.CLAIM_MENU_TYPE_NAME_TIP),
                (p, values) -> showAddMemberByName(plugin, p, rootOrigin)));
        DialogButton back = DialogNavigation.backButton(plugin, DialogOrigin.CLAIMS, p -> showMembers(plugin, p, rootOrigin));
        bridge.showSelectForm(player, title(t), body, selects, actions, back);
    }

    static void showAddMemberByName(ZellysGuard plugin, Player player, DialogOrigin rootOrigin) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        Translator t = plugin.translator();
        if (bridge == null) {
            return;
        }
        List<DialogBodyEntry> body = List.of(
            DialogChrome.breadcrumb(t, TranslationKey.HUB_REGIONS, TranslationKey.CLAIM_MENU_TITLE, TranslationKey.CLAIM_MENU_ADD));
        DialogTextField field = DialogTextField.of("claim_member",
            Component.text(t.get(TranslationKey.CLAIM_MENU_ADD_LABEL)), "", t.get(TranslationKey.CLAIM_MENU_ADD));
        DialogButton back = DialogNavigation.backButton(plugin, DialogOrigin.CLAIMS, p -> showMembers(plugin, p, rootOrigin));
        bridge.showValueInput(player, title(t), body, field, raw -> {
            String name = raw == null ? "" : raw.trim();
            if (name.matches("[A-Za-z0-9_.]{1,17}")) {
                player.performCommand("zg claim trust " + name);
            } else {
                Messages.send(player, t, TranslationKey.CLAIM_INVALID_NAME, name);
            }
            showMembers(plugin, player, rootOrigin);
        }, back);
    }

    static DialogSelect levelSelect(ZellysGuard plugin, Translator t) {
        List<DialogSelect.Option> levels = new ArrayList<>();
        for (TrustLevel level : TrustLevel.grantable()) {
            levels.add(new DialogSelect.Option(level.name(), Component.text(levelName(t, level))));
        }
        String initial = plugin.guardConfig() == null ? TrustLevel.BUILD.name()
            : plugin.guardConfig().claimsDefaultTrust().toUpperCase(java.util.Locale.ROOT);
        return new DialogSelect("level", Component.text(t.get(TranslationKey.CLAIM_MENU_LEVEL_SELECT)), levels, initial);
    }

    private static DialogFormAction formAction(String id, String label, String tip, DialogFormAction.Handler handler) {
        return new DialogFormAction(id, Component.text(GuardDialogStyles.stripColor(label), GuardDialogStyles.GOLD_ACCENT),
            Component.text(GuardDialogStyles.stripColor(tip), GuardDialogStyles.DARK_GRAY), handler);
    }

    private static String memberName(ZellysGuard plugin, String memberId) {
        try {
            return ClaimCommand.nameOf(plugin, UUID.fromString(memberId));
        } catch (IllegalArgumentException | NullPointerException invalid) {
            return String.valueOf(memberId);
        }
    }

    static void confirm(ZellysGuard plugin, Player player, String question,
                        DialogButton.DialogClickHandler yes, DialogButton.DialogClickHandler no) {
        DialogNavigation.confirm(plugin, player, title(plugin.translator()), question, yes, no);
    }

    static void showTextFlag(ZellysGuard plugin, Player player, DialogOrigin backOrigin, String flag, TranslationKey label) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        ClaimModule module = ClaimModule.of(plugin);
        Region claim = module != null && module.getCommand() != null ? current(plugin, player) : null;
        Translator t = plugin.translator();
        if (bridge == null || claim == null) {
            return;
        }
        Object current = claim.flags().get(flag);
        List<DialogBodyEntry> body = List.of(
            DialogChrome.breadcrumb(t, TranslationKey.HUB_REGIONS, TranslationKey.CLAIM_MENU_TITLE, label),
            DialogBodyEntry.text(gray(t.get(TranslationKey.CLAIM_MENU_TEXT_TIP))));
        DialogTextField field = new DialogTextField("claim_" + flag, Component.text(t.get(label)),
            current == null ? "" : current.toString(),
            plugin.guardConfig() == null ? 64 : plugin.guardConfig().claimsInt("greetings.max_length", 64), DialogTextField.DEFAULT_WIDTH, t.get(TranslationKey.CLAIM_MENU_TEXT_SAVE));
        DialogButton back = DialogNavigation.backButton(plugin, DialogOrigin.CLAIMS, p -> show(plugin, p, backOrigin));
        bridge.showValueInput(player, title(t), PiiGuard.withWarning(plugin, body), field, PiiGuard.guard(plugin, player, raw -> {
            Region target = current(plugin, player);
            if (target != null) {
                String text = raw == null ? "" : raw.trim();
                module.getCommand().setAnnounce(player, target, flag, text.isEmpty() ? "off" : text);
            }
            show(plugin, player, backOrigin);
        }, () -> showTextFlag(plugin, player, backOrigin, flag, label)), back);
    }

    private static void applyChoice(ZellysGuard plugin, ClaimModule module, Player player, DialogOrigin rootOrigin,
                                    String memberId, TrustLevel level) {
        UUID member;
        try {
            member = UUID.fromString(memberId);
        } catch (IllegalArgumentException | NullPointerException invalid) {
            showMembers(plugin, player, rootOrigin);
            return;
        }
        apply(plugin, module, player, rootOrigin, member, ClaimCommand.nameOf(plugin, member), level == null ? TrustLevel.BUILD : level);
    }

    static void showAdjustBlocks(ZellysGuard plugin, Player player, DialogOrigin rootOrigin) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        Translator t = plugin.translator();
        if (bridge == null) {
            return;
        }
        List<DialogBodyEntry> body = List.of(
            DialogChrome.breadcrumb(t, TranslationKey.HUB_REGIONS, TranslationKey.CLAIM_MENU_TITLE, TranslationKey.CLAIM_MENU_ADJUST_BLOCKS),
            DialogBodyEntry.text(gray(t.get(TranslationKey.CLAIM_MENU_ADJUST_BLOCKS_TIP))));
        DialogTextField field = DialogTextField.of("claim_blocks",
            Component.text(t.get(TranslationKey.CLAIM_MENU_ADJUST_BLOCKS_LABEL)), "", t.get(TranslationKey.CLAIM_MENU_ADJUST_BLOCKS));
        DialogButton back = DialogNavigation.backButton(plugin, DialogOrigin.CLAIMS, p -> show(plugin, p, rootOrigin));
        bridge.showValueInput(player, title(t), body, field, raw -> {
            String[] parts = raw == null ? new String[0] : raw.trim().split(" +");
            if (parts.length == 2 && parts[0].matches("[A-Za-z0-9_.]{1,17}") && parts[1].matches("-?[0-9]{1,7}") && !parts[1].equals("0")
                    && !parts[1].equals("-0")) {
                int amount = Integer.parseInt(parts[1]);
                player.performCommand("zg claim blocks " + (amount > 0 ? "give " : "take ") + parts[0] + " " + Math.abs(amount));
            } else {
                Messages.send(player, t, TranslationKey.CMD_USAGE, "<player> <amount>");
            }
            show(plugin, player, rootOrigin);
        }, back);
    }

    public static String nextStateFor(Region claim, String flag) {
        if (!claim.flags().has(flag)) {
            return "deny";
        }
        return claim.flags().bool(flag, true) ? "none" : "allow";
    }

    private static String stateName(Translator t, Region claim, String flag, boolean allowed) {
        String state = t.get(allowed ? TranslationKey.CLAIM_STATE_ALLOW : TranslationKey.CLAIM_STATE_DENY);
        return claim.flags().has(flag) ? state : state + " " + t.get(TranslationKey.CLAIM_STATE_DEFAULT);
    }

    private static String flagTip(Translator t, String flag) {
        String tip = t.get(TranslationKey.CLAIM_MENU_FLAG_TIP);
        return "protected-blocks".equals(flag) ? t.get(TranslationKey.CLAIM_FLAG_DESC_PROTECTED_BLOCKS) + " " + tip : tip;
    }

    private static String flagName(Translator t, String flag) {
        return switch (flag) {
            case "protected-blocks" -> t.get(TranslationKey.CLAIM_FLAG_NAME_PROTECTED_BLOCKS);
            case "pvp" -> t.get(TranslationKey.CLAIM_FLAG_NAME_PVP);
            case "mob-spawning" -> t.get(TranslationKey.CLAIM_FLAG_NAME_MOB_SPAWNING);
            case "mob-griefing" -> t.get(TranslationKey.CLAIM_FLAG_NAME_MOB_GRIEFING);
            case "fire" -> t.get(TranslationKey.CLAIM_FLAG_NAME_FIRE);
            case "explosions" -> t.get(TranslationKey.CLAIM_FLAG_NAME_EXPLOSIONS);
            case "inherit" -> t.get(TranslationKey.CLAIM_FLAG_NAME_INHERIT);
            case "build" -> t.get(TranslationKey.CLAIM_FLAG_NAME_BUILD);
            case "interact" -> t.get(TranslationKey.CLAIM_FLAG_NAME_INTERACT);
            case "use" -> t.get(TranslationKey.CLAIM_FLAG_NAME_USE);
            case "chest-access" -> t.get(TranslationKey.CLAIM_FLAG_NAME_CHEST_ACCESS);
            case "item-drop" -> t.get(TranslationKey.CLAIM_FLAG_NAME_ITEM_DROP);
            case "item-pickup" -> t.get(TranslationKey.CLAIM_FLAG_NAME_ITEM_PICKUP);
            default -> t.get(TranslationKey.CLAIM_FLAG_NAME_ENTRY);
        };
    }

    public static String levelName(Translator t, TrustLevel level) {
        return switch (level) {
            case ACCESS -> t.get(TranslationKey.CLAIM_LEVEL_ACCESS);
            case CONTAINER -> t.get(TranslationKey.CLAIM_LEVEL_CONTAINER);
            case MANAGE -> t.get(TranslationKey.CLAIM_LEVEL_MANAGE);
            default -> t.get(TranslationKey.CLAIM_LEVEL_BUILD);
        };
    }

    private static Component title(Translator t) {
        return Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.CLAIM_MENU_TITLE)), GuardDialogStyles.PASTEL_GOLD, TextDecoration.BOLD);
    }

    private static Component gray(String text) {
        return Component.text(GuardDialogStyles.stripColor(text), GuardDialogStyles.SOFT_GRAY);
    }

    private static DialogButton valueButton(String id, String name, String value, net.kyori.adventure.text.format.TextColor colour,
                                            String tip, DialogButton.DialogClickHandler handler) {
        return new DialogButton(id,
            Component.text(GuardDialogStyles.stripColor(name) + ": ", GuardDialogStyles.GOLD_ACCENT)
                .append(Component.text(GuardDialogStyles.stripColor(value), colour)),
            tip == null ? null : Component.text(GuardDialogStyles.stripColor(tip), GuardDialogStyles.DARK_GRAY),
            handler);
    }

    private static DialogButton section(Translator t, TranslationKey title) {
        return new DialogButton("section_" + title.name().toLowerCase(java.util.Locale.ROOT),
            Component.text(GuardDialogStyles.stripColor(t.get(title)), GuardDialogStyles.GOLD_ACCENT), Component.empty(), p -> { });
    }

    private static DialogButton button(String id, String label, String tip, DialogButton.DialogClickHandler handler) {
        return new DialogButton(id,
            Component.text(GuardDialogStyles.stripColor(label), GuardDialogStyles.GOLD_ACCENT),
            tip == null ? null : Component.text(GuardDialogStyles.stripColor(tip), GuardDialogStyles.DARK_GRAY),
            handler);
    }
}
