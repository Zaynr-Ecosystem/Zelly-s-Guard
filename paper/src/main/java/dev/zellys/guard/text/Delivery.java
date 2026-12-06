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

import dev.zellys.guard.common.translation.TranslationKey;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;
import java.util.regex.Pattern;

public final class Delivery {
    public static final String PATH = "messages.delivery";
    public static final String CATALOGUE_RESOURCE = "/message-kinds.txt";

    public enum Channel {
        CHAT, ACTIONBAR, TITLE, NONE;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Channel parse(String raw) {
            if (raw == null) {
                return null;
            }
            for (Channel channel : values()) {
                if (channel.name().equalsIgnoreCase(raw.trim())) {
                    return channel;
                }
            }
            return null;
        }
    }

    public enum Kind {
        DENIED(Channel.ACTIONBAR),
        NOTICE(Channel.ACTIONBAR),
        COOLDOWN(Channel.ACTIONBAR),
        RESULT(Channel.CHAT),
        ERROR(Channel.CHAT),
        INFO(Channel.CHAT);

        private final Channel recommended;

        Kind(Channel recommended) {
            this.recommended = recommended;
        }

        public Channel recommended() {
            return recommended;
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Kind parse(String raw) {
            if (raw == null) {
                return null;
            }
            for (Kind kind : values()) {
                if (kind.name().equalsIgnoreCase(raw.trim())) {
                    return kind;
                }
            }
            return null;
        }
    }

    private static final Map<String, Kind> EXCEPTIONS = Map.of(
            "combat.tagged", Kind.NOTICE,
            "pvp.disabled", Kind.DENIED,
            "pvp.newbie_target", Kind.DENIED,
            "pvp.newbie_self", Kind.DENIED,
            "stone.cannot_craft", Kind.DENIED,
            "stone.cannot_smelt", Kind.DENIED,
            "stone.not_owner", Kind.DENIED,
            "grave.not_owner", Kind.DENIED);

    private static final Pattern DENIED = Pattern.compile("denied|no_permission|blocked");
    private static final Pattern COOLDOWN = Pattern.compile("cooldown|warmup");
    private static final Pattern NOTICE = Pattern.compile("(^|[._])(entered|greeting_message|farewell_message)($|_)");
    private static final Set<String> INFO_WORDS = Set.of("list", "info", "status", "header", "line", "entry", "usage",
            "help", "summary", "stats", "label", "preview", "view");

    private static final Map<TranslationKey, Kind> CATALOGUE = load();

    private Delivery() {
    }

    public static Kind kindOf(TranslationKey key) {
        String path = key.key();
        Kind exception = EXCEPTIONS.get(path);
        if (exception != null) {
            return exception;
        }
        if (DENIED.matcher(path).find()) {
            return Kind.DENIED;
        }
        if (COOLDOWN.matcher(path).find()) {
            return Kind.COOLDOWN;
        }
        if (NOTICE.matcher(path).find()) {
            return Kind.NOTICE;
        }
        Messages.Tone tone = Messages.toneOf(key);
        if (tone == Messages.Tone.ERROR) {
            return Kind.ERROR;
        }
        if (tone == Messages.Tone.HINT) {
            return Kind.INFO;
        }
        if (tone == Messages.Tone.SUCCESS) {
            return Kind.RESULT;
        }
        for (String word : path.split("[._]")) {
            if (INFO_WORDS.contains(word)) {
                return Kind.INFO;
            }
        }
        return Kind.RESULT;
    }

    public static Map<TranslationKey, Kind> catalogue() {
        return CATALOGUE;
    }

    public static TranslationKey byId(String id) {
        for (TranslationKey key : CATALOGUE.keySet()) {
            if (key.key().equalsIgnoreCase(id)) {
                return key;
            }
        }
        return null;
    }

    public static Channel resolve(Kind kind, Channel override, Channel kindSetting, String text) {
        Channel channel = override != null ? override : kindSetting != null ? kindSetting : kind.recommended();
        if (channel != Channel.NONE && text.indexOf('\n') >= 0) {
            return Channel.CHAT;
        }
        return channel;
    }

    public static final class Throttle {
        private static final int PRUNE_AT = 512;
        private final Map<String, Long> sent = new ConcurrentHashMap<>();
        private final LongSupplier clock;

        public Throttle(LongSupplier clock) {
            this.clock = clock;
        }

        public boolean allow(UUID player, String notice, long windowMs) {
            if (windowMs <= 0) {
                return true;
            }
            long now = clock.getAsLong();
            if (sent.size() > PRUNE_AT) {
                sent.values().removeIf(at -> now - at >= windowMs);
            }
            boolean[] allowed = {false};
            sent.compute(player + "|" + notice, (id, at) -> {
                if (at != null && now - at < windowMs) {
                    return at;
                }
                allowed[0] = true;
                return now;
            });
            return allowed[0];
        }
    }

    private static Map<TranslationKey, Kind> load() {
        Map<String, TranslationKey> byPath = new java.util.HashMap<>();
        for (TranslationKey key : TranslationKey.values()) {
            byPath.put(key.key(), key);
        }
        Map<TranslationKey, Kind> catalogue = new LinkedHashMap<>();
        try (InputStream stream = Delivery.class.getResourceAsStream(CATALOGUE_RESOURCE)) {
            if (stream == null) {
                throw new IllegalStateException("Missing resource " + CATALOGUE_RESOURCE);
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                int split = line.indexOf('=');
                if (split < 0 || line.startsWith("#")) {
                    continue;
                }
                TranslationKey key = byPath.get(line.substring(0, split).trim());
                if (key == null) {
                    throw new IllegalStateException("Unknown message in " + CATALOGUE_RESOURCE + ": " + line);
                }
                catalogue.put(key, Kind.parse(line.substring(split + 1)));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return Collections.unmodifiableMap(catalogue);
    }
}
