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

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.config.ConfigEntry;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.config.ConfigFiles;
import dev.zellys.guard.common.config.ConfigType;
import dev.zellys.guard.dialog.ConfigEditorDialog;
import dev.zellys.guard.text.Messages;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

final class ConfigCli {
    static final List<String> VERBS = List.of("modules", "enable", "disable", "get", "set");
    static final List<String> NO_SWITCH = List.of("database");
    private static final String HIDDEN = "••••";

    private ConfigCli() {
    }

    static boolean allowed(String level, String verb) {
        String mode = level == null ? "full" : level.trim().toLowerCase(Locale.ROOT);
        if (mode.equals("off")) {
            return false;
        }
        return !mode.equals("toggles") || !verb.equals("set");
    }

    static Object parse(Object current, String raw) {
        String text = raw.trim();
        try {
            if (current instanceof Boolean) {
                return switch (text.toLowerCase(Locale.ROOT)) {
                    case "true", "on" -> true;
                    case "false", "off" -> false;
                    default -> null;
                };
            }
            if (current instanceof Integer) {
                return Integer.valueOf(text);
            }
            if (current instanceof Long) {
                return Long.valueOf(text);
            }
            if (current instanceof Number) {
                double number = Double.parseDouble(text);
                return Double.isFinite(number) ? number : null;
            }
        } catch (NumberFormatException e) {
            return null;
        }
        if (current instanceof List<?>) {
            return text.equals("[]") ? List.of()
                    : Arrays.stream(text.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
        }
        return text;
    }

    static boolean fits(ConfigEntry schema, Object value) {
        if (schema == null) {
            return true;
        }
        if (schema.type() == ConfigType.ENUM) {
            return schema.options().contains(String.valueOf(value));
        }
        if (value instanceof Number number && (schema.min() != 0 || schema.max() != 0)) {
            return number.doubleValue() >= schema.min() && number.doubleValue() <= schema.max();
        }
        return true;
    }

    private static String expected(ConfigEntry schema, Object current) {
        if (schema != null && schema.type() == ConfigType.ENUM) {
            return String.join(", ", schema.options());
        }
        if (schema != null && current instanceof Number && (schema.min() != 0 || schema.max() != 0)) {
            return (long) schema.min() + " - " + (long) schema.max();
        }
        return String.valueOf(current);
    }

    static void run(ZellysGuard plugin, CommandSender sender, String[] args) {
        Translator t = plugin.translator();
        String verb = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (!VERBS.contains(verb) || (args.length < 2 && !verb.equals("modules"))
                || (verb.equals("set") && args.length < 4)) {
            Messages.send(sender, t, TranslationKey.CONFIG_CLI_USAGE);
            return;
        }
        if (!(sender instanceof Player)
                && !allowed(ConfigEditorDialog.load(plugin, "core").getString("console_control"), verb)) {
            Messages.send(sender, t, TranslationKey.CONFIG_CLI_BLOCKED);
            return;
        }
        if (verb.equals("modules")) {
            for (String id : ConfigFiles.MODULES) {
                if (!NO_SWITCH.contains(id)) {
                    boolean on = ConfigEditorDialog.load(plugin, id).getBoolean("enabled", false);
                    Messages.send(sender, t, TranslationKey.CONFIG_CLI_MODULE, id, state(t, on));
                }
            }
            return;
        }
        String module = args[1].toLowerCase(Locale.ROOT);
        boolean toggle = verb.equals("enable") || verb.equals("disable");
        if (!ConfigFiles.MODULES.contains(module) && (toggle || !module.equals("core"))) {
            Messages.send(sender, t, TranslationKey.CONFIG_CLI_UNKNOWN_MODULE, args[1]);
            return;
        }
        if (toggle) {
            if (NO_SWITCH.contains(module)) {
                Messages.send(sender, t, TranslationKey.CONFIG_CLI_NO_SWITCH, module);
                return;
            }
            boolean on = verb.equals("enable");
            ConfigEditorDialog.write(plugin, module, Map.of("enabled", on));
            Messages.send(sender, plugin.translator(), TranslationKey.CONFIG_CLI_TOGGLED, module, state(plugin.translator(), on));
            return;
        }
        YamlConfiguration yaml = ConfigEditorDialog.load(plugin, module);
        List<String> keys = ConfigEditorDialog.editableKeys(yaml);
        if (verb.equals("get") && args.length == 2) {
            keys.forEach(key -> Messages.send(sender, t, TranslationKey.CONFIG_CLI_VALUE, module, key, shown(yaml, key)));
            return;
        }
        String key = args[2];
        if (!keys.contains(key)) {
            Messages.send(sender, t, TranslationKey.CONFIG_CLI_UNKNOWN_KEY, module, key, module);
            return;
        }
        if (verb.equals("get")) {
            Messages.send(sender, t, TranslationKey.CONFIG_CLI_VALUE, module, key, shown(yaml, key));
            return;
        }
        String raw = String.join(" ", Arrays.copyOfRange(args, 3, args.length));
        ConfigEntry schema = ConfigEditorDialog.schemaEntries(plugin, module).get(key);
        Object value = parse(yaml.get(key), raw);
        boolean language = key.equals("language_file");
        boolean hidden = ConfigEditorDialog.secret(key);
        if (value == null || !fits(schema, value)
                || (language && !ConfigEditorDialog.LANGUAGES.contains(String.valueOf(value)))) {
            Messages.send(sender, t, TranslationKey.CONFIG_CLI_BAD_VALUE, hidden ? HIDDEN : raw, key,
                    language ? String.join(", ", ConfigEditorDialog.LANGUAGES)
                            : hidden ? HIDDEN : expected(schema, yaml.get(key)));
            return;
        }
        ConfigEditorDialog.write(plugin, module, Map.of(key, value));
        Messages.send(sender, plugin.translator(), TranslationKey.CONFIG_CLI_SAVED, module, key,
                hidden ? HIDDEN : String.valueOf(value));
    }

    static List<String> complete(ZellysGuard plugin, String[] args) {
        String verb = args[0].toLowerCase(Locale.ROOT);
        String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
        boolean reads = verb.equals("get") || verb.equals("set");
        List<String> out = new ArrayList<>();
        if (args.length == 2 && !verb.equals("modules")) {
            out.addAll(ConfigFiles.MODULES);
            if (reads) {
                out.add("core");
            } else {
                out.removeAll(NO_SWITCH);
            }
        } else if (args.length == 3 && reads) {
            String module = args[1].toLowerCase(Locale.ROOT);
            if (module.equals("core") || ConfigFiles.MODULES.contains(module)) {
                out.addAll(ConfigEditorDialog.editableKeys(ConfigEditorDialog.load(plugin, module)));
            }
        }
        return out.stream().filter(s -> s.toLowerCase(Locale.ROOT).startsWith(typed)).sorted().toList();
    }

    private static String shown(YamlConfiguration yaml, String key) {
        return ConfigEditorDialog.secret(key) ? HIDDEN : String.valueOf(yaml.get(key));
    }

    private static String state(Translator t, boolean on) {
        return t.get(on ? TranslationKey.CONFIG_CLI_ON : TranslationKey.CONFIG_CLI_OFF);
    }
}
