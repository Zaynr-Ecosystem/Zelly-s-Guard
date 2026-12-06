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
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.stones.StoneConfig;
import dev.zellys.guard.stones.StoneEconomy;
import dev.zellys.guard.stones.StoneItems;
import dev.zellys.guard.stones.StoneManager;
import dev.zellys.guard.stones.StoneSettings;
import dev.zellys.guard.stones.StoneTier;
import dev.zellys.guard.stones.StonesModule;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class StonesMenuDialog {
    private static final int TEXT_LIMIT = 512;
    private static final int TEXT_WIDTH = 300;

    private StonesMenuDialog() {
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
        StoneManager manager = manager(plugin);
        int max = manager != null ? manager.maxPerPlayer() : 5;
        List<StoneTier> tiers = manager != null ? List.copyOf(manager.tiers().values()) : List.of();
        boolean admin = Permissions.ADMIN.has(player, plugin);
        boolean economy = plugin.getServer() != null && StoneEconomy.present(plugin.getServer());

        List<DialogBodyEntry> body = new ArrayList<>();
        body.add(DialogChrome.breadcrumb(t, TranslationKey.HUB_STONES));
        body.add(DialogBodyEntry.icon(Material.LODESTONE, text(t.get(TranslationKey.STONE_MENU_HEADER), GuardDialogStyles.SOFT_GRAY)));
        body.add(DialogBodyEntry.text(text(t.get(TranslationKey.STONE_LIMIT_INFO, max), GuardDialogStyles.GOLD_ACCENT)));
        if (tiers.isEmpty()) {
            body.add(DialogBodyEntry.text(text(t.get(TranslationKey.STONE_MENU_EMPTY), GuardDialogStyles.PASTEL_CORAL)));
        } else if (!admin) {
            for (StoneTier tier : tiers) {
                body.add(DialogBodyEntry.icon(tier.material(), text(summary(t, tier), GuardDialogStyles.SOFT_GRAY)));
            }
        }

        List<DialogButton> actions = new ArrayList<>();
        if (admin) {
            actions.add(button("give_all", t.get(TranslationKey.STONE_MENU_GIVE_ALL), GuardDialogStyles.PASTEL_MINT,
                    t.get(TranslationKey.STONE_MENU_GIVE_ALL_TIP), p -> {
                        p.performCommand("zg stone give " + p.getName() + " all");
                        show(plugin, p, backOrigin);
                    }));
            actions.add(button("reload", t.get(TranslationKey.STONE_MENU_RELOAD), GuardDialogStyles.PASTEL_MINT,
                    t.get(TranslationKey.STONE_MENU_RELOAD_TIP), p -> {
                        p.performCommand("zg reload");
                        show(plugin, p, backOrigin);
                    }));
            for (int i = 0; i < tiers.size(); i++) {
                StoneTier tier = tiers.get(i);
                actions.add(button("tier_" + i,
                        t.get(TranslationKey.STONE_MENU_TIER_BUTTON, shortName(t, tier), tier.width(), tier.length()),
                        GuardDialogStyles.GOLD_ACCENT, summary(t, tier) + "\n" + t.get(TranslationKey.STONE_MENU_TIER_TIP),
                        p -> editor(plugin, p, tier.id(), backOrigin)));
            }
            actions.add(button("new_tier", t.get(TranslationKey.STONE_MENU_NEW), GuardDialogStyles.GOLD_ACCENT,
                    t.get(TranslationKey.STONE_MENU_NEW_TIP), p -> newTier(plugin, p, backOrigin)));
        } else {
            for (int i = 0; i < tiers.size(); i++) {
                StoneTier tier = tiers.get(i);
                if (economy && tier.price() > 0) {
                    actions.add(buyButton(t, "buy_" + i, tier, p -> show(plugin, p, backOrigin)));
                }
            }
        }

        actions.add(button("info", t.get(TranslationKey.STONE_MENU_INFO), GuardDialogStyles.GOLD_ACCENT,
                t.get(TranslationKey.STONE_MENU_INFO_TIP), p -> {
                    bridge.closeDialog(p);
                    p.performCommand("zg stone info");
                }));
        actions.add(button("regions", t.get(TranslationKey.STONE_MENU_REGIONS), GuardDialogStyles.GOLD_ACCENT,
                t.get(TranslationKey.STONE_MENU_REGIONS_TIP), p -> {
                    bridge.closeDialog(p);
                    p.performCommand("zg region list");
                }));
        actions.add(button("here", t.get(TranslationKey.STONE_MENU_HERE), GuardDialogStyles.GOLD_ACCENT,
                t.get(TranslationKey.STONE_MENU_HERE_TIP), p -> {
                    bridge.closeDialog(p);
                    p.performCommand("zg region info");
                }));

        if (admin) {
            actions.add(DialogChrome.settingsButton(plugin, "stones", DialogOrigin.STONES, () -> show(plugin, player, backOrigin)));
        }

        DialogButton exit = DialogNavigation.backButton(plugin, backOrigin, null);

        bridge.showMultiAction(player, title(t.get(TranslationKey.STONE_MENU_TITLE)), body,
                DialogChrome.grouped(actions, t,
                        DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_OVERVIEW, "info", "regions", "here"),
                        DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_USE, "buy_*"),
                        DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_SETUP, "tier_*", "new_tier", "reload")), exit, 2);
    }

    private static void editor(ZellysGuard plugin, Player player, String id, DialogOrigin origin) {
        StoneManager manager = manager(plugin);
        StoneTier tier = manager == null ? null : manager.tiers().get(id);
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (tier == null || bridge == null || !Permissions.ADMIN.has(player, plugin)) {
            show(plugin, player, origin);
            return;
        }
        Translator t = plugin.translator();
        String label = StoneItems.label(t, tier);

        List<DialogBodyEntry> body = List.of(
                DialogChrome.breadcrumb(t, TranslationKey.HUB_STONES),
                DialogBodyEntry.icon(tier.material(), text(summary(t, tier), GuardDialogStyles.SOFT_GRAY)));

        List<DialogButton> actions = new ArrayList<>();
        actions.add(button("give_me", t.get(TranslationKey.STONE_MENU_GIVE_ME), GuardDialogStyles.PASTEL_MINT,
                t.get(TranslationKey.STONE_MENU_GIVE_ME_TIP), p -> {
                    p.performCommand("zg stone give " + p.getName() + " " + id);
                    editor(plugin, p, id, origin);
                }));
        actions.add(button("give_player", t.get(TranslationKey.STONE_MENU_GIVE_PLAYER), GuardDialogStyles.PASTEL_MINT,
                t.get(TranslationKey.STONE_MENU_GIVE_PLAYER_TIP), p -> givePlayer(plugin, p, id, origin)));
        if (tier.price() > 0 && StoneEconomy.present(plugin.getServer())) {
            actions.add(buyButton(t, "buy", tier, p -> editor(plugin, p, id, origin)));
        }
        for (String field : StoneConfig.FIELDS) {
            actions.add(fieldButton(plugin, tier, field, origin));
        }
        actions.add(button("delete", t.get(TranslationKey.STONE_MENU_DELETE), GuardDialogStyles.PASTEL_CORAL,
                t.get(TranslationKey.STONE_MENU_DELETE_TIP), p -> confirmDelete(plugin, p, tier, origin)));

        bridge.showMultiAction(player, title(label), body, DialogChrome.grouped(actions, t,
                        DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_USE, "give_me", "give_player", "buy"),
                        DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_SETUP, "field_*")),
                back(plugin, p -> show(plugin, p, origin)), 2);
    }

    private static DialogButton fieldButton(ZellysGuard plugin, StoneTier tier, String field, DialogOrigin origin) {
        Translator t = plugin.translator();
        String name = t.get(switch (field) {
            case "material" -> TranslationKey.STONE_FIELD_MATERIAL;
            case "radius_x" -> TranslationKey.STONE_FIELD_RADIUS_X;
            case "radius_y" -> TranslationKey.STONE_FIELD_RADIUS_Y;
            case "radius_z" -> TranslationKey.STONE_FIELD_RADIUS_Z;
            case "name" -> TranslationKey.STONE_FIELD_NAME;
            case "lore" -> TranslationKey.STONE_FIELD_LORE;
            case "glow" -> TranslationKey.STONE_FIELD_GLOW;
            case "price" -> TranslationKey.STONE_FIELD_PRICE;
            default -> TranslationKey.STONE_FIELD_ITEM_MODEL;
        });
        String tip = t.get(switch (field) {
            case "material" -> TranslationKey.STONE_FIELD_MATERIAL_TIP;
            case "radius_x" -> TranslationKey.STONE_FIELD_RADIUS_X_TIP;
            case "radius_y" -> TranslationKey.STONE_FIELD_RADIUS_Y_TIP;
            case "radius_z" -> TranslationKey.STONE_FIELD_RADIUS_Z_TIP;
            case "name" -> TranslationKey.STONE_FIELD_NAME_TIP;
            case "lore" -> TranslationKey.STONE_FIELD_LORE_TIP;
            case "glow" -> TranslationKey.STONE_FIELD_GLOW_TIP;
            case "price" -> TranslationKey.STONE_FIELD_PRICE_TIP;
            default -> TranslationKey.STONE_FIELD_ITEM_MODEL_TIP;
        });
        String current = switch (field) {
            case "material" -> tier.material().name();
            case "radius_x" -> String.valueOf(tier.radiusX());
            case "radius_y" -> String.valueOf(tier.radiusY());
            case "radius_z" -> String.valueOf(tier.radiusZ());
            case "name" -> tier.name();
            case "lore" -> String.join(StoneConfig.LINE_BREAK, tier.lore());
            case "glow" -> String.valueOf(tier.glow());
            case "price" -> String.valueOf(tier.price());
            default -> tier.itemModel();
        };
        String shown = "glow".equals(field)
                ? t.get(tier.glow() ? TranslationKey.STATE_ENABLED : TranslationKey.STATE_DISABLED)
                : current.isBlank() ? t.get(TranslationKey.STONE_MENU_DEFAULT) : current;
        Component label = text(name + ": ", GuardDialogStyles.SOFT_GRAY)
                .append(text(shown, GuardDialogStyles.GOLD_ACCENT));
        return new DialogButton("field_" + field, label, text(tip, GuardDialogStyles.DARK_GRAY), p -> {
            String id = tier.id();
            Runnable reopen = () -> editor(plugin, p, id, origin);
            switch (field) {
                case "glow" -> save(plugin, p, id, field, String.valueOf(!tier.glow()), origin);
                case "radius_x", "radius_y", "radius_z" -> ConfigValueDialog.openInt(plugin, p, "stone_" + field, name,
                        Integer.parseInt(current), 1, "radius_y".equals(field) ? 512 : 256,
                        value -> save(plugin, p, id, field, String.valueOf(value), origin), reopen);
                default -> ask(plugin, p, "stone_" + field, name, tip, current,
                        "name".equals(field) || "lore".equals(field)
                                ? PiiGuard.guard(plugin, p, value -> save(plugin, p, id, field, value.trim().isEmpty() ? "-" : value.trim(), origin),
                                        () -> editor(plugin, p, id, origin))
                                : value -> save(plugin, p, id, field, value.isEmpty() ? "-" : value, origin), reopen);
            }
        });
    }

    private static void save(ZellysGuard plugin, Player player, String id, String field, String value, DialogOrigin origin) {
        player.performCommand("zg stone tier set " + id + " " + field + " " + value);
        editor(plugin, player, id, origin);
    }

    private static void newTier(ZellysGuard plugin, Player player, DialogOrigin origin) {
        Translator t = plugin.translator();
        Runnable cancel = () -> show(plugin, player, origin);
        ask(plugin, player, "stone_new_id", t.get(TranslationKey.STONE_MENU_NEW_ID),
                t.get(TranslationKey.STONE_MENU_NEW_TIP), "", id -> ask(plugin, player, "stone_new_material",
                        t.get(TranslationKey.STONE_FIELD_MATERIAL), t.get(TranslationKey.STONE_FIELD_MATERIAL_TIP), "",
                        material -> {
                            player.performCommand("zg stone tier set " + id + " material " + material);
                            editor(plugin, player, id, origin);
                        }, cancel), cancel);
    }

    private static void ask(ZellysGuard plugin, Player player, String key, String label, String help, String current,
            Consumer<String> onValue, Runnable cancel) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null) {
            cancel.run();
            return;
        }
        Translator t = plugin.translator();
        DialogTextField field = new DialogTextField(key, text(label, GuardDialogStyles.SOFT_GRAY), current,
                TEXT_LIMIT, TEXT_WIDTH, GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_SAVE)));
        List<DialogBodyEntry> helpBody = List.of(DialogBodyEntry.text(text(help, GuardDialogStyles.SOFT_GRAY)));
        bridge.showValueInput(player, title(label),
                "stone_name".equals(key) || "stone_lore".equals(key) ? PiiGuard.withWarning(plugin, helpBody) : helpBody, field,
                value -> onValue.accept(value.trim()), back(plugin, p -> cancel.run()));
    }

    private static void givePlayer(ZellysGuard plugin, Player player, String id, DialogOrigin origin) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null) {
            return;
        }
        Translator t = plugin.translator();
        List<DialogSelect.Option> players = Bukkit.getOnlinePlayers().stream()
                .map(online -> new DialogSelect.Option(online.getName(), text(online.getName(), GuardDialogStyles.SOFT_GRAY)))
                .toList();
        List<DialogSelect.Option> amounts = List.of("1", "5", "16", "64").stream()
                .map(amount -> new DialogSelect.Option(amount, text(amount, GuardDialogStyles.SOFT_GRAY)))
                .toList();
        List<DialogSelect> selects = List.of(
                new DialogSelect("player", text(t.get(TranslationKey.STONE_MENU_PLAYER), GuardDialogStyles.SOFT_GRAY), players, player.getName()),
                new DialogSelect("amount", text(t.get(TranslationKey.STONE_MENU_AMOUNT), GuardDialogStyles.SOFT_GRAY), amounts, "1"));
        DialogFormAction give = new DialogFormAction("give",
                text(t.get(TranslationKey.STONE_MENU_GIVE), GuardDialogStyles.PASTEL_MINT),
                text(t.get(TranslationKey.STONE_MENU_GIVE_PLAYER_TIP), GuardDialogStyles.DARK_GRAY),
                (p, values) -> {
                    p.performCommand("zg stone give " + values.get("player") + " " + id + " " + values.get("amount"));
                    editor(plugin, p, id, origin);
                });
        bridge.showSelectForm(player, title(t.get(TranslationKey.STONE_MENU_GIVE_PLAYER)),
                List.of(DialogChrome.breadcrumb(t, TranslationKey.HUB_STONES)), selects, List.of(give),
                back(plugin, p -> editor(plugin, p, id, origin)));
    }

    private static void confirmDelete(ZellysGuard plugin, Player player, StoneTier tier, DialogOrigin origin) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null) {
            return;
        }
        Translator t = plugin.translator();
        DialogButton yes = button("delete_yes", t.get(TranslationKey.STONE_MENU_DELETE), GuardDialogStyles.PASTEL_CORAL,
                t.get(TranslationKey.STONE_MENU_DELETE_TIP), p -> {
                    p.performCommand("zg stone tier delete " + tier.id() + " confirm");
                    show(plugin, p, origin);
                });
        DialogButton no = button("cancel", t.get(TranslationKey.DIALOG_BACK), GuardDialogStyles.SOFT_GRAY,
                t.get(TranslationKey.DIALOG_RETURN_PREVIOUS), p -> editor(plugin, p, tier.id(), origin));
        bridge.showConfirmation(player, title(t.get(TranslationKey.DIALOG_CONFIRM_TITLE)),
                List.of(text(t.get(TranslationKey.STONE_MENU_DELETE_CONFIRM, StoneItems.label(t, tier)), GuardDialogStyles.PASTEL_CORAL)),
                yes, no);
    }

    private static DialogButton buyButton(Translator t, String buttonId, StoneTier tier, DialogButton.DialogClickHandler after) {
        return button(buttonId, t.get(TranslationKey.STONE_MENU_BUY, shortName(t, tier), tier.price()),
                GuardDialogStyles.PASTEL_MINT, summary(t, tier) + "\n" + t.get(TranslationKey.STONE_MENU_BUY_TIP), p -> {
                    p.performCommand("zg stone buy " + tier.id());
                    after.handle(p);
                });
    }

    private static String summary(Translator t, StoneTier tier) {
        String price = tier.price() > 0 ? String.valueOf(tier.price()) : t.get(TranslationKey.STONE_MENU_PRICE_FREE);
        return t.get(TranslationKey.STONE_MENU_TIER, StoneItems.label(t, tier), tier.width(), tier.length(), price);
    }

    /** Button name of a tier: the size word for a shipped tier, its own name or id otherwise. The full name is in the tooltip. */
    private static String shortName(Translator t, StoneTier tier) {
        if (!tier.name().isBlank()) {
            return StoneItems.label(t, tier);
        }
        return switch (tier.id()) {
            case "small" -> t.get(TranslationKey.STONE_MENU_SHORT_SMALL);
            case "medium" -> t.get(TranslationKey.STONE_MENU_SHORT_MEDIUM);
            case "large" -> t.get(TranslationKey.STONE_MENU_SHORT_LARGE);
            default -> tier.id();
        };
    }

    private static StoneManager manager(ZellysGuard plugin) {
        return plugin.modules() != null && plugin.modules().get("stones").orElse(null) instanceof StonesModule module
                ? module.manager() : null;
    }

    private static DialogButton back(ZellysGuard plugin, DialogButton.DialogClickHandler onBack) {
        return DialogNavigation.backButton(plugin, DialogOrigin.STONES, onBack);
    }

    private static Component title(String label) {
        return Component.text(GuardDialogStyles.stripColor(label), GuardDialogStyles.PASTEL_GOLD, TextDecoration.BOLD);
    }

    private static Component text(String value, TextColor color) {
        return Component.text(GuardDialogStyles.stripColor(value), color);
    }

    private static DialogButton button(String id, String label, TextColor color, String tip, DialogButton.DialogClickHandler onClick) {
        return new DialogButton(id, text(label, color), text(tip, GuardDialogStyles.DARK_GRAY), onClick);
    }
}
