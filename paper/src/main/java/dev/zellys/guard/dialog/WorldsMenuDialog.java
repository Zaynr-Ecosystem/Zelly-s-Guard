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
import dev.zellys.guard.common.world.WorldProfile;
import dev.zellys.guard.text.Messages;
import dev.zellys.guard.world.ProfileField;
import dev.zellys.guard.world.WorldProfileEditor;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class WorldsMenuDialog {
    private static final List<ProfileField> WORLD_FLAGS = List.of(
            ProfileField.PVP, ProfileField.CLAIMS_ENABLED, ProfileField.KEEP_INVENTORY, ProfileField.ALLOW_PRANKS,
            ProfileField.EXPLOSIONS, ProfileField.MOB_SPAWNING);

    private WorldsMenuDialog() {
    }

    public static void show(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull DialogOrigin backOrigin) {
        main(plugin, player, backOrigin, 0);
    }

    private static void main(ZellysGuard plugin, Player player, DialogOrigin origin, int page) {
        DialogBridge bridge = bridge(plugin, player);
        if (bridge == null) {
            return;
        }
        Translator t = plugin.translator();
        WorldProfileEditor editor = editor(plugin);
        boolean enabled = editor.enabled();

        List<DialogButton> actions = new ArrayList<>();
        actions.add(button("worlds_toggle",
                t.get(TranslationKey.MENU_WORLDS_TOGGLE, state(t, enabled)),
                enabled ? GuardDialogStyles.PASTEL_MINT : GuardDialogStyles.PASTEL_CORAL,
                t.get(TranslationKey.MENU_WORLDS_TOGGLE_TIP), p -> {
                    p.performCommand("zg worlds " + (enabled ? "disable" : "enable"));
                    main(plugin, p, origin, page);
                }));
        actions.add(button("worlds_reload", t.get(TranslationKey.MENU_WORLDS_RELOAD), GuardDialogStyles.PASTEL_MINT,
                t.get(TranslationKey.MENU_WORLDS_RELOAD_TIP), p -> {
                    p.performCommand("zg worlds reload");
                    main(plugin, p, origin, page);
                }));
        actions.add(button("worlds_profiles", t.get(TranslationKey.MENU_WORLDS_PROFILES, editor.ids().size()),
                GuardDialogStyles.GOLD_ACCENT, t.get(TranslationKey.MENU_WORLDS_PROFILES_TIP),
                p -> profiles(plugin, p, origin, 0)));

        List<World> worlds = Bukkit.getWorlds();
        paged(plugin, actions, worlds.size(), page, i -> {
            String world = worlds.get(i).getName();
            String id = editor.profileFor(world).orElse(null);
            actions.add(button("world_" + i,
                    t.get(TranslationKey.MENU_WORLDS_WORLD_ROW, world,
                            id == null ? t.get(TranslationKey.MENU_WORLDS_NONE) : id),
                    id == null ? GuardDialogStyles.SOFT_GRAY : GuardDialogStyles.GOLD_ACCENT,
                    t.get(TranslationKey.MENU_WORLDS_WORLD_TIP),
                    p -> world(plugin, p, world, origin)));
        }, next -> main(plugin, player, origin, next));

        List<DialogBodyEntry> body = List.of(
                crumb(t),
                DialogBodyEntry.icon(Material.GRASS_BLOCK, text(
                        t.get(enabled ? TranslationKey.MENU_WORLDS_HEADER_ON : TranslationKey.MENU_WORLDS_HEADER_OFF),
                        GuardDialogStyles.SOFT_GRAY)));
        bridge.showMultiAction(player, title(t.get(TranslationKey.MENU_WORLDS_TITLE)), body,
                DialogChrome.grouped(actions, t,
                        DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_OVERVIEW, "world_*"),
                        DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_SETUP, "worlds_profiles")), page > 0
                        ? back(plugin, p -> main(plugin, p, origin, page - 1))
                        : DialogNavigation.backButton(plugin, origin, null), 2);
    }

    private static void profiles(ZellysGuard plugin, Player player, DialogOrigin origin, int page) {
        DialogBridge bridge = bridge(plugin, player);
        if (bridge == null) {
            return;
        }
        Translator t = plugin.translator();
        WorldProfileEditor editor = editor(plugin);
        List<String> ids = editor.ids();
        Consumer<Player> here = p -> profiles(plugin, p, origin, page);

        List<DialogButton> actions = new ArrayList<>();
        actions.add(createButton(plugin, "", origin, here));
        paged(plugin, actions, ids.size(), page, i -> editor.profile(ids.get(i)).ifPresent(profile ->
                actions.add(button("profile_" + i,
                        t.get(TranslationKey.MENU_WORLDS_WORLD_ROW, profile.key(),
                                shown(t, ProfileField.WORLD, profile.toMap())),
                        profile.enabled() ? GuardDialogStyles.GOLD_ACCENT : GuardDialogStyles.PASTEL_CORAL,
                        t.get(TranslationKey.MENU_WORLDS_PROFILE_TIP),
                        p -> profile(plugin, p, profile.key(), origin, 0, here)))),
                next -> profiles(plugin, player, origin, next));

        List<DialogBodyEntry> body = List.of(crumb(t), DialogBodyEntry.icon(Material.FILLED_MAP, text(
                t.get(ids.isEmpty() ? TranslationKey.WORLDS_EMPTY : TranslationKey.MENU_WORLDS_PROFILES_HEADER),
                GuardDialogStyles.SOFT_GRAY)));
        bridge.showMultiAction(player, title(t.get(TranslationKey.MENU_WORLDS_PROFILES, ids.size())), body,
                DialogChrome.grouped(actions, t,
                        DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_USE, "profile_*"),
                        DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_SETUP, "worlds_create")), back(plugin, page > 0
                        ? p -> profiles(plugin, p, origin, page - 1) : p -> main(plugin, p, origin, 0)), 2);
    }

    private static void profile(ZellysGuard plugin, Player player, String id, DialogOrigin origin, int page,
                                Consumer<Player> from) {
        WorldProfile profile = editor(plugin).profile(id).orElse(null);
        if (profile == null) {
            profiles(plugin, player, origin, 0);
            return;
        }
        DialogBridge bridge = bridge(plugin, player);
        if (bridge == null) {
            return;
        }
        Translator t = plugin.translator();
        Map<String, Object> values = profile.toMap();
        Consumer<Player> here = p -> profile(plugin, p, profile.key(), origin, page, from);

        List<DialogButton> actions = new ArrayList<>();
        ProfileField[] fields = ProfileField.values();
        paged(plugin, actions, fields.length, page,
                i -> actions.add(fieldButton(plugin, profile.key(), fields[i], values, here)),
                next -> profile(plugin, player, profile.key(), origin, next, from));
        actions.add(button("worlds_rename", t.get(TranslationKey.MENU_WORLDS_RENAME), GuardDialogStyles.GOLD_ACCENT,
                t.get(TranslationKey.MENU_WORLDS_RENAME_TIP), p -> ConfigValueDialog.openText(plugin, p, "worlds_rename",
                        t.get(TranslationKey.MENU_WORLDS_NEW_ID), profile.key(),
                        value -> idError(plugin, value), value -> {
                            p.performCommand("zg worlds rename " + profile.key() + " " + value);
                            profile(plugin, p, value, origin, page, from);
                        }, () -> here.accept(p))));
        actions.add(button("worlds_delete", t.get(TranslationKey.MENU_WORLDS_DELETE), GuardDialogStyles.PASTEL_CORAL,
                t.get(TranslationKey.MENU_WORLDS_DELETE_TIP),
                p -> confirmDelete(plugin, p, profile.key(), origin, here)));

        List<DialogBodyEntry> body = List.of(crumb(t), DialogBodyEntry.icon(Material.WRITABLE_BOOK, text(
                t.get(TranslationKey.MENU_WORLDS_PROFILE_HEADER, profile.key()), GuardDialogStyles.SOFT_GRAY)));
        bridge.showMultiAction(player, title(profile.key()), body, DialogChrome.grouped(actions, t,
                        DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_SETUP, "field_*", "worlds_rename")),
                back(plugin, page > 0 ? p -> profile(plugin, p, profile.key(), origin, page - 1, from) : from::accept), 2);
    }

    private static DialogButton fieldButton(ZellysGuard plugin, String id, ProfileField field, Map<String, Object> values,
                                            Consumer<Player> reopen) {
        Translator t = plugin.translator();
        String name = t.get(field.label());
        Object current = values.get(field.mapKey());
        TextColor color = field.type() != ProfileField.Type.BOOL ? GuardDialogStyles.GOLD_ACCENT
                : Boolean.TRUE.equals(current) ? GuardDialogStyles.PASTEL_MINT : GuardDialogStyles.PASTEL_CORAL;
        Component label = text(name + ": ", GuardDialogStyles.SOFT_GRAY).append(text(shown(t, field, values), color));
        return new DialogButton("field_" + field.mapKey(), label,
                text(t.get(field.tip()), GuardDialogStyles.DARK_GRAY), p -> {
            Consumer<String> save = value -> {
                p.performCommand("zg worlds set " + id + " " + field.path() + " "
                        + (value.isBlank() ? ProfileField.EMPTY : value));
                reopen.accept(p);
            };
            Runnable cancel = () -> reopen.accept(p);
            String key = "worlds_" + field.mapKey();
            switch (field.type()) {
                case BOOL -> save.accept(String.valueOf(!Boolean.TRUE.equals(current)));
                case CHOICE -> {
                    int at = field.options().indexOf(String.valueOf(current).toUpperCase(java.util.Locale.ROOT));
                    save.accept(field.options().get((at + 1) % field.options().size()));
                }
                case WHOLE -> ConfigValueDialog.openInt(plugin, p, key, name, ((Number) current).intValue(),
                        field.min(), field.max(), value -> save.accept(String.valueOf(value)), cancel);
                default -> ConfigValueDialog.openText(plugin, p, key, name, raw(current),
                        value -> field.parse(value).isPresent() ? null : t.get(TranslationKey.WORLDS_INVALID_VALUE, value, name),
                        save, cancel);
            }
        });
    }

    private static void world(ZellysGuard plugin, Player player, String world, DialogOrigin origin) {
        DialogBridge bridge = bridge(plugin, player);
        if (bridge == null) {
            return;
        }
        Translator t = plugin.translator();
        WorldProfileEditor editor = editor(plugin);
        WorldProfile profile = editor.profileFor(world).flatMap(editor::profile).orElse(null);
        Consumer<Player> here = p -> world(plugin, p, world, origin);

        List<DialogButton> actions = new ArrayList<>();
        actions.add(button("worlds_assign", t.get(TranslationKey.MENU_WORLDS_ASSIGN), GuardDialogStyles.GOLD_ACCENT,
                t.get(TranslationKey.MENU_WORLDS_ASSIGN_TIP), p -> assign(plugin, p, world, origin, 0)));
        if (profile == null) {
            actions.add(createButton(plugin, world, origin, here));
        } else {
            Map<String, Object> values = profile.toMap();
            for (ProfileField flag : WORLD_FLAGS) {
                boolean on = Boolean.TRUE.equals(values.get(flag.mapKey()));
                actions.add(button("flag_" + flag.path(), t.get(flag.label()) + ": " + state(t, on),
                        on ? GuardDialogStyles.PASTEL_MINT : GuardDialogStyles.PASTEL_CORAL, t.get(flag.tip()), p -> {
                            p.performCommand("zg worlds " + world + " flag " + flag.path() + " " + !on);
                            here.accept(p);
                        }));
            }
            actions.add(button("worlds_edit", t.get(TranslationKey.MENU_WORLDS_EDIT, profile.key()),
                    GuardDialogStyles.GOLD_ACCENT, t.get(TranslationKey.MENU_WORLDS_PROFILE_TIP),
                    p -> profile(plugin, p, profile.key(), origin, 0, here)));
        }

        List<DialogBodyEntry> body = List.of(crumb(t), DialogBodyEntry.icon(Material.GRASS_BLOCK, text(
                t.get(TranslationKey.MENU_WORLDS_WORLD_ROW, world,
                        profile == null ? t.get(TranslationKey.MENU_WORLDS_NONE) : profile.key()),
                GuardDialogStyles.SOFT_GRAY)));
        bridge.showMultiAction(player, title(world), body, DialogChrome.grouped(actions, t,
                        DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_USE, "worlds_assign"),
                        DialogChrome.Group.of(TranslationKey.DIALOG_SECTION_SETUP, "flag_*", "worlds_edit", "worlds_create")),
                back(plugin, p -> main(plugin, p, origin, 0)), 2);
    }

    private static void assign(ZellysGuard plugin, Player player, String world, DialogOrigin origin, int page) {
        DialogBridge bridge = bridge(plugin, player);
        if (bridge == null) {
            return;
        }
        Translator t = plugin.translator();
        WorldProfileEditor editor = editor(plugin);
        List<String> ids = editor.ids();
        String current = editor.profileFor(world).orElse(null);
        Consumer<String> choose = id -> {
            player.performCommand("zg worlds " + world + " profile " + id);
            world(plugin, player, world, origin);
        };

        List<DialogButton> actions = new ArrayList<>();
        actions.add(button("assign_none", t.get(TranslationKey.MENU_WORLDS_NONE), GuardDialogStyles.SOFT_GRAY,
                t.get(TranslationKey.MENU_WORLDS_ASSIGN_TIP), p -> choose.accept("none")));
        paged(plugin, actions, ids.size(), page, i -> actions.add(button("assign_" + i, ids.get(i),
                ids.get(i).equals(current) ? GuardDialogStyles.PASTEL_MINT : GuardDialogStyles.GOLD_ACCENT,
                t.get(TranslationKey.MENU_WORLDS_ASSIGN_TIP), p -> choose.accept(ids.get(i)))),
                next -> assign(plugin, player, world, origin, next));

        List<DialogBodyEntry> body = List.of(crumb(t), DialogBodyEntry.icon(Material.NAME_TAG, text(
                t.get(TranslationKey.MENU_WORLDS_ASSIGN_TIP), GuardDialogStyles.SOFT_GRAY)));
        bridge.showMultiAction(player, title(world), body, actions,
                back(plugin, page > 0
                        ? p -> assign(plugin, p, world, origin, page - 1) : p -> world(plugin, p, world, origin)), 2);
    }

    private static DialogButton createButton(ZellysGuard plugin, String world, DialogOrigin origin, Consumer<Player> from) {
        Translator t = plugin.translator();
        return button("worlds_create", t.get(TranslationKey.MENU_WORLDS_CREATE), GuardDialogStyles.GOLD_ACCENT,
                t.get(TranslationKey.MENU_WORLDS_CREATE_TIP), p -> ConfigValueDialog.openText(plugin, p, "worlds_create",
                        t.get(TranslationKey.MENU_WORLDS_NEW_ID), "", value -> idError(plugin, value), value -> {
                            p.performCommand(("zg worlds create " + value + " " + world).trim());
                            profile(plugin, p, value, origin, 0, from);
                        }, () -> from.accept(p)));
    }

    private static String idError(ZellysGuard plugin, String id) {
        if (!WorldProfileEditor.validId(id)) {
            return plugin.translator().get(TranslationKey.WORLDS_INVALID_ID);
        }
        return editor(plugin).profile(id).isPresent() ? plugin.translator().get(TranslationKey.WORLDS_EXISTS) : null;
    }

    private static void confirmDelete(ZellysGuard plugin, Player player, String id, DialogOrigin origin,
                                      Consumer<Player> cancel) {
        Translator t = plugin.translator();
        DialogNavigation.confirm(plugin, player, title(t.get(TranslationKey.DIALOG_CONFIRM_TITLE)),
                t.get(TranslationKey.MENU_WORLDS_DELETE_CONFIRM, id), p -> {
                    p.performCommand("zg worlds delete " + id + " -y");
                    profiles(plugin, p, origin, 0);
                }, cancel::accept);
    }

    private static void paged(ZellysGuard plugin, List<DialogButton> actions, int size, int page, IntConsumer item,
                              IntConsumer open) {
        int perPage = DialogChrome.perPage(DialogChrome.pageSize(plugin), actions.size());
        int pages = Math.max(1, (size + perPage - 1) / perPage);
        int shown = Math.max(0, Math.min(page, pages - 1));
        int from = shown * perPage;
        int to = Math.min(size, from + perPage);
        for (int i = from; i < to; i++) {
            item.accept(i);
        }
        if (pages > 1) {
            actions.addAll(DialogChrome.paginationRow(plugin, shown, pages,
                    p -> open.accept(shown - 1), p -> open.accept(shown + 1)));
        }
    }

    public static @NotNull String shown(@NotNull Translator t, @NotNull ProfileField field, @NotNull Map<String, Object> values) {
        Object value = values.get(field.mapKey());
        if (value instanceof Boolean on) {
            return state(t, on);
        }
        String text = raw(value);
        return text.isBlank() ? t.get(TranslationKey.MENU_WORLDS_NONE) : text;
    }

    private static String raw(Object value) {
        if (value instanceof Number number && number.doubleValue() == Math.rint(number.doubleValue())) {
            return String.valueOf(number.longValue());
        }
        return value == null ? "" : String.valueOf(value);
    }

    private static String state(Translator t, boolean on) {
        return GuardDialogStyles.stripColor(t.get(on ? TranslationKey.STATE_ENABLED : TranslationKey.STATE_DISABLED));
    }

    private static DialogBridge bridge(ZellysGuard plugin, Player player) {
        if (!Permissions.ADMIN.has(player, plugin)) {
            Messages.send(player, plugin.translator(), TranslationKey.CMD_NO_PERMISSION);
            return null;
        }
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null) {
            DialogUnavailable.notify(plugin, player);
        }
        return bridge;
    }

    private static WorldProfileEditor editor(ZellysGuard plugin) {
        return new WorldProfileEditor(plugin.getDataFolder());
    }

    private static DialogBodyEntry crumb(Translator t) {
        return DialogChrome.breadcrumb(t, TranslationKey.HUB_ADMIN_TITLE, TranslationKey.HUB_WORLDS);
    }

    private static DialogButton back(ZellysGuard plugin, DialogButton.DialogClickHandler onBack) {
        return DialogNavigation.backButton(plugin, DialogOrigin.ADMIN_MENU, onBack);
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
