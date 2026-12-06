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

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import java.io.File;
import java.io.IOException;
import java.time.Duration;
import net.kyori.adventure.title.Title;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

public final class DeliverySettings {
    public static final int DEFAULT_THROTTLE_MS = 1500;
    public static final int MAX_THROTTLE_MS = 60_000;
    public static final int MAX_TICKS = 600;

    public enum TitlePart {
        FADE_IN(5), STAY(40), FADE_OUT(10);

        private final int fallback;

        TitlePart(int fallback) {
            this.fallback = fallback;
        }

        public int fallback() {
            return fallback;
        }

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private static volatile ConfigurationSection section;

    private DeliverySettings() {
    }

    public static void apply(ConfigurationSection delivery) {
        section = delivery;
    }

    public static Delivery.Channel channel(Delivery.Kind kind) {
        Delivery.Channel set = read("kinds." + kind.id());
        return set != null ? set : kind.recommended();
    }

    public static Delivery.Channel override(TranslationKey key) {
        return read("overrides." + key.key());
    }

    public static Delivery.Channel effective(TranslationKey key) {
        Delivery.Channel own = override(key);
        return own != null ? own : channel(Delivery.kindOf(key));
    }

    public static int throttleMs() {
        ConfigurationSection current = section;
        int ms = current == null ? DEFAULT_THROTTLE_MS : current.getInt("throttle_ms", DEFAULT_THROTTLE_MS);
        return Math.clamp(ms, 0, MAX_THROTTLE_MS);
    }

    public static int ticks(TitlePart part) {
        ConfigurationSection current = section;
        int ticks = current == null ? part.fallback : current.getInt("title_times." + part.id(), part.fallback);
        return Math.clamp(ticks, 0, MAX_TICKS);
    }

    static Title.Times titleTimes() {
        return Title.Times.times(duration(TitlePart.FADE_IN), duration(TitlePart.STAY), duration(TitlePart.FADE_OUT));
    }

    public static void setKind(ZellysGuard plugin, Delivery.Kind kind, Delivery.Channel channel) {
        save(plugin, "kinds." + kind.id(), channel.id());
    }

    public static void setOverride(ZellysGuard plugin, TranslationKey key, Delivery.Channel channel) {
        save(plugin, "overrides." + key.key(), channel == null ? null : channel.id());
    }

    public static void allToChat(ZellysGuard plugin) {
        write(plugin, yaml -> {
            for (Delivery.Kind kind : Delivery.Kind.values()) {
                yaml.set(Delivery.PATH + ".kinds." + kind.id(), Delivery.Channel.CHAT.id());
            }
            yaml.set(Delivery.PATH + ".overrides", null);
        });
    }

    public static void recommended(ZellysGuard plugin) {
        write(plugin, yaml -> {
            for (Delivery.Kind kind : Delivery.Kind.values()) {
                yaml.set(Delivery.PATH + ".kinds." + kind.id(), kind.recommended().id());
            }
            yaml.set(Delivery.PATH + ".throttle_ms", DEFAULT_THROTTLE_MS);
        });
    }

    public static void resetOverrides(ZellysGuard plugin) {
        save(plugin, "overrides", null);
    }

    public static void setThrottleMs(ZellysGuard plugin, int ms) {
        save(plugin, "throttle_ms", Math.clamp(ms, 0, MAX_THROTTLE_MS));
    }

    public static void setTicks(ZellysGuard plugin, TitlePart part, int ticks) {
        save(plugin, "title_times." + part.id(), Math.clamp(ticks, 0, MAX_TICKS));
    }

    private static void save(ZellysGuard plugin, String path, Object value) {
        write(plugin, yaml -> yaml.set(Delivery.PATH + "." + path, value));
    }

    private static void write(ZellysGuard plugin, java.util.function.Consumer<YamlConfiguration> change) {
        File file = new File(plugin.getDataFolder(), "config.yml");
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        change.accept(yaml);
        try {
            yaml.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning(ConsoleLines.of(plugin, TranslationKey.CONSOLE_SAVE_FAILED, file, e.getMessage()));
        }
        apply(yaml.getConfigurationSection(Delivery.PATH));
    }

    private static Delivery.Channel read(String path) {
        ConfigurationSection current = section;
        return current == null ? null : Delivery.Channel.parse(current.getString(path));
    }

    private static Duration duration(TitlePart part) {
        return Duration.ofMillis(ticks(part) * 50L);
    }
}
