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
package dev.zellys.guard.text;

import dev.zellys.guard.common.palette.GuardPalette;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.config.GuardConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import net.kyori.adventure.title.Title;
import org.bukkit.entity.Player;

public final class Messages {
    public enum Tone { SUCCESS, INFO, HINT, ERROR, WARNING }

    public static final String DEFAULT_PREFIX = "<#8FD3FF>[ZG]</#8FD3FF>";
    private static final Pattern SPEC = Pattern.compile("%(?:\\d+\\$)?[-#+ 0,(]*\\d*(?:\\.\\d+)?[a-zA-Z%]");
    private static final String[] ERROR_WORDS = {"NOT_", "NO_", "ONLY", "DENIED", "FAIL", "UNKNOWN", "INVALID", "TOO_", "LIMIT",
        "OVERLAP", "CANNOT", "UNAVAILABLE", "MISSING", "REJECT", "EXISTS", "BLOCKED", "FORBIDDEN"};
    private static final String[] HINT_WORDS = {"USAGE", "TIP", "HINT", "HELP", "GUIDE", "SUBCOMMANDS"};
    private static final String[] SUCCESS_WORDS = {"CREATED", "DELETED", "ADDED", "REMOVED", "SAVED", "UPDATED", "DONE",
        "ENABLED", "RESTORED", "GRANTED", "SET", "CLAIMED", "ABANDONED", "TRUSTED", "UNTRUSTED", "APPLIED"};

    private static volatile Component prefix = Component.empty();
    private static volatile GuardConfig config;

    private Messages() {
    }

    public static void configure(GuardConfig guardConfig) {
        config = guardConfig;
        String raw = guardConfig == null ? DEFAULT_PREFIX : guardConfig.theme("prefix", DEFAULT_PREFIX);
        prefix = raw.isBlank() ? Component.empty() : MiniMessage.miniMessage().deserialize(raw);
    }

    public static Component prefix() {
        return prefix;
    }

    public static TextColor color(Tone tone) {
        return switch (tone) {
            case SUCCESS -> role("success", GuardPalette.SUCCESS);
            case INFO -> role("text", GuardPalette.BODY);
            case HINT -> role("muted", GuardPalette.MUTED);
            case ERROR -> role("error", GuardPalette.ERROR);
            case WARNING -> role("warning", GuardPalette.WARNING);
        };
    }

    public static TextColor role(String role, int fallback) {
        String raw = config == null ? null : config.theme("colors." + role, null);
        if (raw != null) {
            try {
                return TextColor.color(Integer.parseInt(raw.replace("#", "").trim(), 16));
            } catch (NumberFormatException ignored) {
                return TextColor.color(fallback);
            }
        }
        return TextColor.color(fallback);
    }

    public static Tone toneOf(TranslationKey key) {
        String name = key.name();
        if (name.endsWith("_COOLDOWN")) {
            return Tone.WARNING;
        }
        if (contains(name, ERROR_WORDS)) {
            return Tone.ERROR;
        }
        if (contains(name, HINT_WORDS)) {
            return Tone.HINT;
        }
        return contains(name, SUCCESS_WORDS) ? Tone.SUCCESS : Tone.INFO;
    }

    private static boolean contains(String name, String[] words) {
        for (String word : words) {
            if (name.contains(word)) {
                return true;
            }
        }
        return false;
    }

    private static final Delivery.Throttle THROTTLE = new Delivery.Throttle(System::currentTimeMillis);

    public static void send(Audience target, Translator translator, TranslationKey key, Object... args) {
        deliver(target, key, of(translator, key, args));
    }

    public static void send(Audience target, Translator translator, Tone tone, TranslationKey key, Object... args) {
        deliver(target, key, of(translator, tone, key, args));
    }

    public static void deliver(Audience target, TranslationKey key, Component message) {
        if (!(target instanceof Player player)) {
            target.sendMessage(message);
            return;
        }
        Delivery.Kind kind = Delivery.kindOf(key);
        Delivery.Channel channel = Delivery.resolve(kind, DeliverySettings.override(key), DeliverySettings.channel(kind),
                PlainTextComponentSerializer.plainText().serialize(message));
        if (channel == Delivery.Channel.CHAT) {
            player.sendMessage(message);
        } else if (channel != Delivery.Channel.NONE
                && THROTTLE.allow(player.getUniqueId(), key.key(), DeliverySettings.throttleMs())) {
            if (channel == Delivery.Channel.ACTIONBAR) {
                player.sendActionBar(message);
            } else {
                player.showTitle(Title.title(Component.empty(), message, DeliverySettings.titleTimes()));
            }
        }
    }

    public static Component of(Translator translator, TranslationKey key, Object... args) {
        return prefixed(plain(translator, toneOf(key), key, args));
    }

    public static Component of(Translator translator, Tone tone, TranslationKey key, Object... args) {
        return prefixed(plain(translator, tone, key, args));
    }

    public static Component raw(String text, Tone tone) {
        return prefixed(Component.text(text, color(tone)));
    }

    public static Component prefixed(Component body) {
        Component p = prefix;
        return p.equals(Component.empty()) ? body : Component.empty().append(p).append(Component.space()).append(body);
    }

    public static Component plain(Translator translator, Tone tone, TranslationKey key, Object... args) {
        TextColor text = color(tone);
        TextColor value = role("highlight", GuardPalette.HIGHLIGHT);
        Component line = Component.empty();
        for (Part part : parts(translator.get(key), args)) {
            line = line.append(Component.text(part.text(), part.value() ? value : text));
        }
        return line;
    }

    public record Part(String text, boolean value) {
    }

    public static List<Part> parts(String template, Object... args) {
        List<Part> out = new ArrayList<>();
        Matcher m = SPEC.matcher(template);
        int last = 0;
        int index = 0;
        while (m.find()) {
            String spec = m.group();
            if (spec.endsWith("%") || spec.endsWith("n")) {
                continue;
            }
            if (m.start() > last) {
                out.add(new Part(template.substring(last, m.start()).replace("%%", "%"), false));
            }
            Object arg = args != null && index < args.length ? args[index] : null;
            index++;
            String formatted;
            try {
                formatted = String.format(Locale.ROOT, spec, arg);
            } catch (RuntimeException e) {
                formatted = String.valueOf(arg);
            }
            out.add(new Part(formatted, true));
            last = m.end();
        }
        if (last < template.length()) {
            out.add(new Part(template.substring(last).replace("%%", "%"), false));
        }
        return out;
    }
}
