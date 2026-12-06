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
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class RegionMenuDialog {
    private RegionMenuDialog() {}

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
            GuardDialogStyles.stripColor(t.get(TranslationKey.REGION_MENU_TITLE)),
            GuardDialogStyles.PASTEL_GOLD,
            TextDecoration.BOLD
        );

        List<DialogBodyEntry> body = List.of(
            DialogChrome.breadcrumb(t, TranslationKey.HUB_REGIONS),
            DialogBodyEntry.icon(Material.GOLDEN_SHOVEL, Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.REGION_MENU_HEADER)), GuardDialogStyles.SOFT_GRAY))
        );

        List<DialogButton> actions = new ArrayList<>();
        actions.add(new DialogButton(
            "list",
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.REGION_MENU_MY_REGIONS)), GuardDialogStyles.GOLD_ACCENT),
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_CLICK_TO_OPEN)), GuardDialogStyles.DARK_GRAY),
            p -> {
                p.performCommand("zg region list");
                bridge.closeDialog(p);
            }
        ));

        actions.add(new DialogButton(
            "here",
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.REGION_MENU_HERE)), GuardDialogStyles.GOLD_ACCENT),
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.REGION_MENU_HERE_TIP)), GuardDialogStyles.DARK_GRAY),
            p -> {
                p.performCommand("zg region here");
                bridge.closeDialog(p);
            }
        ));

        dev.zellys.guard.region.RegionsModule hereModule = plugin.modules() == null ? null : plugin.modules().get("regions")
            .filter(dev.zellys.guard.region.RegionsModule.class::isInstance)
            .map(dev.zellys.guard.region.RegionsModule.class::cast).orElse(null);
        dev.zellys.guard.region.Region here = hereModule == null || hereModule.manager() == null ? null : hereModule.manager().highestAt(player.getLocation());
        if (here == null || !dev.zellys.guard.claim.ClaimInfo.isClaim(here)) actions.add(new DialogButton(
            "show",
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.REGION_MENU_SHOW)), GuardDialogStyles.GOLD_ACCENT),
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.REGION_MENU_SHOW_TIP)), GuardDialogStyles.DARK_GRAY),
            p -> {
                p.performCommand("zg region show");
                bridge.closeDialog(p);
            }
        ));

        actions.add(new DialogButton(
            "claim",
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.CLAIM_MENU_OPEN)), GuardDialogStyles.GOLD_ACCENT),
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.CLAIM_MENU_OPEN_TIP)), GuardDialogStyles.DARK_GRAY),
            p -> ClaimMenuDialog.show(plugin, p, DialogOrigin.REGIONS)
        ));

        dev.zellys.guard.region.RegionsModule regions = plugin.modules() == null ? null : plugin.modules().get("regions")
            .filter(dev.zellys.guard.region.RegionsModule.class::isInstance)
            .map(dev.zellys.guard.region.RegionsModule.class::cast).orElse(null);
        if (regions != null && regions.manager() != null && dev.zellys.guard.Permissions.ADMIN_T2.has(player, plugin)) {
            actions.add(button("create_region", t.get(TranslationKey.REGION_MENU_CREATE), t.get(TranslationKey.REGION_MENU_CREATE_TIP),
                p -> showCreate(plugin, p, backOrigin)));
            actions.add(button("region_flags", t.get(TranslationKey.REGION_MENU_FLAGS), t.get(TranslationKey.REGION_MENU_FLAGS_TIP),
                p -> showFlags(plugin, p, backOrigin)));
            actions.add(button("delete_region", t.get(TranslationKey.REGION_MENU_DELETE), t.get(TranslationKey.REGION_MENU_DELETE_TIP),
                p -> showDelete(plugin, p, backOrigin)));
        }
        if (dev.zellys.guard.Permissions.ADMIN.has(player, plugin)) {
            actions.add(DialogChrome.settingsButton(plugin, "regions", DialogOrigin.REGIONS, () -> show(plugin, player, backOrigin)));
        }
        if (regions != null && regions.manager() != null) {
            boolean admin = dev.zellys.guard.Permissions.ADMIN_T1.has(player, plugin);
            regions.manager().all().stream()
                .filter(r -> r.shape() instanceof dev.zellys.guard.region.Cuboid && r.parent() == null)
                .filter(r -> admin ? r.flags().has("home")
                    : regions.manager().allows(r, player.getUniqueId(), dev.zellys.guard.region.TrustLevel.ACCESS))
                .sorted(java.util.Comparator.comparing(dev.zellys.guard.region.Region::name))
                .limit(8)
                .map(r -> java.util.Map.entry(r.name(), dev.zellys.guard.claim.ClaimInfo.shown(plugin, r)))
                .forEach(target -> actions.add(new DialogButton(
                    "tp:" + target.getKey(),
                    Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.REGION_MENU_TP, target.getValue())), GuardDialogStyles.SOFT_BLUE),
                    Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.REGION_MENU_TP_TIP)), GuardDialogStyles.DARK_GRAY),
                    p -> {
                        p.performCommand("zg region tp " + target.getKey());
                        bridge.closeDialog(p);
                    }
                )));
        }

        DialogButton exit = DialogNavigation.backButton(plugin, backOrigin, null);

        bridge.showMultiAction(player, title, body, DialogChrome.grouped(actions, t,
            DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_OVERVIEW, "list", "here", "show"),
            DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_USE, "claim", "tp:*"),
            DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_SETUP, "create_region", "region_flags")), exit, 2);
    }

    static List<String> regionNames(ZellysGuard plugin) {
        dev.zellys.guard.region.RegionsModule regions = plugin.modules() == null ? null : plugin.modules().get("regions")
            .filter(dev.zellys.guard.region.RegionsModule.class::isInstance)
            .map(dev.zellys.guard.region.RegionsModule.class::cast).orElse(null);
        if (regions == null || regions.manager() == null) {
            return List.of();
        }
        return regions.manager().all().stream()
            .filter(r -> !(r.shape() instanceof dev.zellys.guard.region.GlobalRegion))
            .map(dev.zellys.guard.region.Region::name)
            .filter(name -> name.matches("[^\\s]{1,64}"))
            .sorted()
            .limit(50)
            .toList();
    }

    private static String shownName(ZellysGuard plugin, String name) {
        dev.zellys.guard.region.RegionsModule regions = plugin.modules() == null ? null : plugin.modules().get("regions")
            .filter(dev.zellys.guard.region.RegionsModule.class::isInstance)
            .map(dev.zellys.guard.region.RegionsModule.class::cast).orElse(null);
        dev.zellys.guard.region.Region region = regions == null || regions.manager() == null ? null : regions.manager().findByName(name);
        return region == null ? name : GuardDialogStyles.stripColor(dev.zellys.guard.claim.ClaimInfo.shown(plugin, region));
    }

    private static DialogSelect.Option option(ZellysGuard plugin, String name) {
        return new DialogSelect.Option(name, Component.text(shownName(plugin, name)));
    }

    static void showCreate(ZellysGuard plugin, Player player, DialogOrigin backOrigin) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null || !dev.zellys.guard.Permissions.ADMIN_T2.has(player, plugin)) {
            return;
        }
        Translator t = plugin.translator();
        List<DialogBodyEntry> body = List.of(
            DialogChrome.breadcrumb(t, TranslationKey.HUB_REGIONS, TranslationKey.REGION_MENU_CREATE),
            DialogBodyEntry.text(Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.REGION_MENU_CREATE_TIP)), GuardDialogStyles.SOFT_GRAY)));
        DialogTextField field = DialogTextField.of("region_create",
            Component.text(t.get(TranslationKey.REGION_MENU_CREATE_FIELD)), "", t.get(TranslationKey.REGION_MENU_CREATE));
        DialogButton back = DialogNavigation.backButton(plugin, DialogOrigin.REGIONS, p -> show(plugin, p, backOrigin));
        bridge.showValueInput(player, title(t), PiiGuard.withWarning(plugin, body), field, PiiGuard.guard(plugin, player, raw -> {
            String value = raw == null ? "" : raw.trim();
            if (value.matches("[A-Za-z0-9_\\-]{1,32}( [0-9]{1,4})?")) {
                player.performCommand("zg region create " + value);
            } else {
                Messages.send(player, t, TranslationKey.CMD_USAGE, "/zg region create <name> [radius]");
            }
            show(plugin, player, backOrigin);
        }, () -> showCreate(plugin, player, backOrigin)), back);
    }

    static void showFlags(ZellysGuard plugin, Player player, DialogOrigin backOrigin) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null || !dev.zellys.guard.Permissions.ADMIN_T2.has(player, plugin)) {
            return;
        }
        Translator t = plugin.translator();
        List<String> names = new ArrayList<>(List.of(dev.zellys.guard.region.RegionCommand.GLOBAL));
        names.addAll(regionNames(plugin));
        List<DialogSelect.Option> regionOptions = names.stream()
            .map(name -> option(plugin, name)).toList();
        List<DialogSelect.Option> flagOptions = dev.zellys.guard.region.RegionCommand.ALLOWED_FLAGS.stream()
            .filter(flag -> !dev.zellys.guard.region.RegionCommand.TEXT_FLAGS.contains(flag))
            .map(flag -> new DialogSelect.Option(flag, Component.text(flag))).toList();
        List<DialogSelect.Option> stateOptions = List.of(
            new DialogSelect.Option("allow", Component.text(t.get(TranslationKey.CLAIM_STATE_ALLOW))),
            new DialogSelect.Option("deny", Component.text(t.get(TranslationKey.CLAIM_STATE_DENY))),
            new DialogSelect.Option("none", Component.text(t.get(TranslationKey.CLAIM_STATE_DEFAULT))));
        List<DialogBodyEntry> body = List.of(
            DialogChrome.breadcrumb(t, TranslationKey.HUB_REGIONS, TranslationKey.REGION_MENU_FLAGS),
            DialogBodyEntry.text(Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.REGION_MENU_FLAGS_TIP)), GuardDialogStyles.SOFT_GRAY)));
        List<DialogSelect> selects = List.of(
            new DialogSelect("region", Component.text(t.get(TranslationKey.REGION_MENU_REGION_SELECT)), regionOptions, regionOptions.get(0).id()),
            new DialogSelect("flag", Component.text(t.get(TranslationKey.REGION_MENU_FLAG_SELECT)), flagOptions, flagOptions.get(0).id()),
            new DialogSelect("state", Component.text(t.get(TranslationKey.REGION_MENU_STATE_SELECT)), stateOptions, "deny"));
        List<DialogFormAction> actions = List.of(formAction("apply_flag", t.get(TranslationKey.REGION_MENU_APPLY),
            t.get(TranslationKey.REGION_MENU_APPLY_TIP), (p, values) -> {
                String region = values.get("region");
                String flag = values.get("flag");
                String state = values.get("state");
                if (names.contains(region) && dev.zellys.guard.region.RegionCommand.ALLOWED_FLAGS.contains(flag)
                        && dev.zellys.guard.region.RegionCommand.FLAG_VALUES.contains(state)) {
                    p.performCommand("zg region flag " + region + " " + flag + " " + state);
                }
                showFlags(plugin, p, backOrigin);
            }));
        DialogButton back = DialogNavigation.backButton(plugin, DialogOrigin.REGIONS, p -> show(plugin, p, backOrigin));
        bridge.showSelectForm(player, title(t), body, selects, actions, back);
    }

    static void showDelete(ZellysGuard plugin, Player player, DialogOrigin backOrigin) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null || !dev.zellys.guard.Permissions.ADMIN_T2.has(player, plugin)) {
            return;
        }
        Translator t = plugin.translator();
        List<String> names = regionNames(plugin);
        List<DialogBodyEntry> body = new ArrayList<>();
        body.add(DialogChrome.breadcrumb(t, TranslationKey.HUB_REGIONS, TranslationKey.REGION_MENU_DELETE));
        List<DialogSelect> selects = new ArrayList<>();
        List<DialogFormAction> actions = new ArrayList<>();
        if (names.isEmpty()) {
            body.add(DialogBodyEntry.text(Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.CMD_NONE)), GuardDialogStyles.SOFT_GRAY)));
        } else {
            List<DialogSelect.Option> options = names.stream().map(name -> option(plugin, name)).toList();
            selects.add(new DialogSelect("region", Component.text(t.get(TranslationKey.REGION_MENU_REGION_SELECT)), options, options.get(0).id()));
            actions.add(formAction("remove", t.get(TranslationKey.REGION_MENU_DELETE), t.get(TranslationKey.REGION_MENU_DELETE_TIP), (p, values) -> {
                String region = values.get("region");
                if (!names.contains(region)) {
                    showDelete(plugin, p, backOrigin);
                    return;
                }
                DialogNavigation.confirm(plugin, p, title(t), t.get(TranslationKey.REGION_MENU_DELETE_CONFIRM, shownName(plugin, region)), q -> {
                    q.performCommand("zg region delete " + region);
                    show(plugin, q, backOrigin);
                }, q -> showDelete(plugin, q, backOrigin));
            }));
        }
        DialogButton back = DialogNavigation.backButton(plugin, DialogOrigin.REGIONS, p -> show(plugin, p, backOrigin));
        bridge.showSelectForm(player, title(t), body, selects, actions, back);
    }

    private static Component title(Translator t) {
        return Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.REGION_MENU_TITLE)), GuardDialogStyles.PASTEL_GOLD, TextDecoration.BOLD);
    }

    private static DialogButton button(String id, String label, String tip, DialogButton.DialogClickHandler handler) {
        return new DialogButton(id, Component.text(GuardDialogStyles.stripColor(label), GuardDialogStyles.GOLD_ACCENT),
            Component.text(GuardDialogStyles.stripColor(tip), GuardDialogStyles.DARK_GRAY), handler);
    }

    private static DialogFormAction formAction(String id, String label, String tip, DialogFormAction.Handler handler) {
        return new DialogFormAction(id, Component.text(GuardDialogStyles.stripColor(label), GuardDialogStyles.GOLD_ACCENT),
            Component.text(GuardDialogStyles.stripColor(tip), GuardDialogStyles.DARK_GRAY), handler);
    }
}
