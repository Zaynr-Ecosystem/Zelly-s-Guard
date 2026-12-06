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
package dev.zellys.guard.command;

import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.world.WorldProfile;
import dev.zellys.guard.dialog.DialogOrigin;
import dev.zellys.guard.dialog.WorldsMenuDialog;
import dev.zellys.guard.link.NexusLink;
import dev.zellys.guard.text.Messages;
import dev.zellys.guard.world.ProfileField;
import dev.zellys.guard.world.WorldProfileEditor;
import dev.zellys.guard.world.WorldProfileEditor.Result;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class WorldsCommand implements Subcommand {
    private static final String CONFIRM = "-y";
    private static final String NONE = "none";
    private static final List<String> VERBS = List.of("list", "enable", "disable", "reload", "info", "create", "rename", "delete", "set");

    private final ZellysGuard plugin;

    public WorldsCommand(ZellysGuard plugin) {
        this.plugin = plugin;
    }

    @Override
    public String name() {
        return "worlds";
    }

    @Override
    public Permissions permission() {
        return Permissions.ADMIN;
    }

    @Override
    public boolean playerOnly() {
        return false;
    }

    @Override
    public void run(CommandSender sender, String[] args) {
        if (!Permissions.ADMIN.has(sender, plugin)) {
            send(sender, TranslationKey.CMD_NO_PERMISSION);
            return;
        }
        if (args.length == 0) {
            if (sender instanceof Player player) {
                WorldsMenuDialog.show(plugin, player, DialogOrigin.NONE);
            } else {
                list(sender);
            }
            return;
        }
        WorldProfileEditor editor = new WorldProfileEditor(plugin.getDataFolder());
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "list" -> list(sender);
            case "enable", "disable" -> {
                boolean enable = args[0].equalsIgnoreCase("enable");
                report(sender, editor.setEnabled(enable), "",
                        enable ? TranslationKey.WORLDS_MODULE_ON : TranslationKey.WORLDS_MODULE_OFF);
            }
            case "reload" -> {
                refresh();
                send(sender, TranslationKey.WORLDS_RELOAD_DONE, editor.ids().size());
            }
            case "info" -> {
                if (args.length == 2) {
                    info(sender, editor, args[1]);
                } else {
                    usage(sender);
                }
            }
            case "create" -> {
                if (args.length >= 2) {
                    String world = args.length > 2 ? rest(args, 2) : "";
                    report(sender, editor.create(args[1], world), args[1], TranslationKey.WORLDS_CREATED, args[1]);
                } else {
                    usage(sender);
                }
            }
            case "rename" -> {
                if (args.length == 3) {
                    report(sender, editor.rename(args[1], args[2]), args[1], TranslationKey.WORLDS_RENAME_DONE, args[1], args[2]);
                } else {
                    usage(sender);
                }
            }
            case "delete" -> {
                if (args.length < 2) {
                    usage(sender);
                } else if (args.length < 3 || !args[2].equalsIgnoreCase(CONFIRM)) {
                    send(sender, TranslationKey.WORLDS_DELETE_HINT, "/zg worlds delete " + args[1] + " " + CONFIRM);
                } else {
                    report(sender, editor.delete(args[1]), args[1], TranslationKey.WORLDS_DELETED, args[1]);
                }
            }
            case "set" -> {
                if (args.length >= 4) {
                    set(sender, editor, args[1], args[2], rest(args, 3));
                } else {
                    usage(sender);
                }
            }
            default -> world(sender, editor, args);
        }
    }

    private void world(CommandSender sender, WorldProfileEditor editor, String[] args) {
        for (int i = 1; i < args.length; i++) {
            boolean profile = args[i].equalsIgnoreCase("profile") && i + 2 == args.length;
            boolean flag = args[i].equalsIgnoreCase("flag") && i + 3 == args.length;
            if (!profile && !flag) {
                continue;
            }
            String world = String.join(" ", Arrays.copyOfRange(args, 0, i));
            if (profile) {
                assign(sender, editor, world, args[i + 1]);
            } else {
                String id = editor.profileFor(world).orElse(null);
                if (id == null) {
                    send(sender, TranslationKey.WORLDS_NO_PROFILE, world);
                } else {
                    set(sender, editor, id, args[i + 1], args[i + 2]);
                }
            }
            return;
        }
        usage(sender);
    }

    private void assign(CommandSender sender, WorldProfileEditor editor, String world, String id) {
        World loaded = Bukkit.getWorld(world);
        if (loaded == null && editor.profileFor(world).isEmpty()) {
            send(sender, TranslationKey.WORLDS_UNKNOWN_WORLD, world,
                    String.join(", ", Bukkit.getWorlds().stream().map(World::getName).toList()));
            return;
        }
        String name = loaded != null ? loaded.getName() : world;
        if (id.equalsIgnoreCase(NONE)) {
            report(sender, editor.unassign(name), id, TranslationKey.WORLDS_UNASSIGN_DONE, name);
        } else {
            report(sender, editor.set(id, ProfileField.WORLD.path(), name), id, TranslationKey.WORLDS_ASSIGN_DONE, id, name);
        }
    }

    private void set(CommandSender sender, WorldProfileEditor editor, String id, String path, String value) {
        Result result = editor.set(id, path, value);
        if (result == Result.UNKNOWN_KEY) {
            send(sender, TranslationKey.WORLDS_UNKNOWN_KEY, path);
        } else if (result == Result.BAD_VALUE) {
            send(sender, TranslationKey.WORLDS_INVALID_VALUE, value, path);
        } else {
            report(sender, result, id, TranslationKey.WORLDS_SAVED, id, path);
        }
    }

    private void report(CommandSender sender, Result result, String id, TranslationKey success, Object... args) {
        switch (result) {
            case OK -> {
                refresh();
                send(sender, success, args);
            }
            case UNKNOWN_PROFILE -> send(sender, TranslationKey.WORLDS_UNKNOWN_PROFILE, id);
            case BAD_ID -> send(sender, TranslationKey.WORLDS_INVALID_ID);
            case EXISTS -> send(sender, TranslationKey.WORLDS_EXISTS);
            default -> send(sender, TranslationKey.WORLDS_FAILED);
        }
    }

    private void refresh() {
        if (plugin.worldProfileService() != null) {
            plugin.worldProfileService().reload();
            NexusLink.clearWorldProfileCache(plugin);
        }
    }

    private void list(CommandSender sender) {
        WorldProfileEditor editor = new WorldProfileEditor(plugin.getDataFolder());
        send(sender, editor.enabled() ? TranslationKey.WORLDS_MODULE_ON : TranslationKey.WORLDS_MODULE_OFF);
        List<String> ids = editor.ids();
        if (ids.isEmpty()) {
            send(sender, TranslationKey.WORLDS_EMPTY);
        }
        for (String id : ids) {
            editor.profile(id).ifPresent(profile -> send(sender, TranslationKey.WORLDS_ROW, id,
                    WorldsMenuDialog.shown(plugin.translator(), ProfileField.WORLD, profile.toMap()),
                    WorldsMenuDialog.shown(plugin.translator(), ProfileField.ENABLED, profile.toMap())));
        }
    }

    private void info(CommandSender sender, WorldProfileEditor editor, String name) {
        String id = editor.profileFor(name).orElse(name);
        WorldProfile profile = editor.profile(id).orElse(null);
        if (profile == null) {
            send(sender, TranslationKey.WORLDS_UNKNOWN_PROFILE, name);
            return;
        }
        send(sender, TranslationKey.WORLDS_INFO_HEADER, profile.key());
        Map<String, Object> values = profile.toMap();
        for (ProfileField field : ProfileField.values()) {
            send(sender, TranslationKey.WORLDS_INFO_ROW, field.path(),
                    WorldsMenuDialog.shown(plugin.translator(), field, values));
        }
    }

    private static String rest(String[] args, int from) {
        return String.join(" ", Arrays.copyOfRange(args, from, args.length));
    }

    private void usage(CommandSender sender) {
        send(sender, TranslationKey.WORLDS_USAGE);
    }

    private void send(CommandSender sender, TranslationKey key, Object... args) {
        Messages.send(sender, plugin.translator(), key, args);
    }

    @Override
    public List<String> complete(CommandSender sender, String[] args) {
        String typed = args.length == 0 ? "" : args[args.length - 1];
        if (args.length <= 1) {
            List<String> first = new ArrayList<>(VERBS);
            if (Bukkit.getServer() != null) {
                Bukkit.getWorlds().forEach(world -> first.add(world.getName()));
            }
            return matching(first, typed);
        }
        String verb = args[0].toLowerCase(Locale.ROOT);
        List<String> ids = plugin == null ? List.of() : new WorldProfileEditor(plugin.getDataFolder()).ids();
        List<String> paths = Arrays.stream(ProfileField.values()).map(ProfileField::path).toList();
        if (VERBS.contains(verb)) {
            return switch (verb) {
                case "info", "rename" -> args.length == 2 ? matching(ids, typed) : List.of();
                case "delete" -> matching(args.length == 2 ? ids : List.of(CONFIRM), typed);
                case "set" -> switch (args.length) {
                    case 2 -> matching(ids, typed);
                    case 3 -> matching(paths, typed);
                    case 4 -> matching(values(args[2]), typed);
                    default -> List.of();
                };
                default -> List.of();
            };
        }
        return switch (args.length) {
            case 2 -> matching(List.of("profile", "flag"), typed);
            case 3 -> {
                if (args[1].equalsIgnoreCase("flag")) {
                    yield matching(paths, typed);
                }
                List<String> choices = new ArrayList<>(ids);
                choices.add(NONE);
                yield matching(choices, typed);
            }
            case 4 -> args[1].equalsIgnoreCase("flag") ? matching(values(args[2]), typed) : List.of();
            default -> List.of();
        };
    }

    private static List<String> values(String path) {
        return ProfileField.byPath(path).map(field -> field.type() == ProfileField.Type.BOOL
                ? List.of("true", "false") : field.options()).orElse(List.of());
    }

    private static List<String> matching(List<String> options, String typed) {
        String prefix = typed.toLowerCase(Locale.ROOT);
        return options.stream().filter(option -> option.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
    }
}
