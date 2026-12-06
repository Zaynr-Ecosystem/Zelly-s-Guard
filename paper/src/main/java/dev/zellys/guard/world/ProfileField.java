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
package dev.zellys.guard.world;

import dev.zellys.guard.common.translation.TranslationKey;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public enum ProfileField {
    ENABLED("enabled", "enabled", Type.BOOL, TranslationKey.WORLDS_FIELD_ENABLED, TranslationKey.WORLDS_FIELD_ENABLED_TIP),
    WORLD("world", "world", Type.TEXT, TranslationKey.WORLDS_FIELD_WORLD, TranslationKey.WORLDS_FIELD_WORLD_TIP),
    ALIAS("alias", "alias", Type.TEXT, TranslationKey.WORLDS_FIELD_ALIAS, TranslationKey.WORLDS_FIELD_ALIAS_TIP),
    PVP("pvp", "pvp", Type.BOOL, TranslationKey.WORLDS_FIELD_PVP, TranslationKey.WORLDS_FIELD_PVP_TIP),
    CLAIMS_ENABLED("claims.enabled", "claims_enabled", Type.BOOL, TranslationKey.WORLDS_FIELD_CLAIMS_ENABLED, TranslationKey.WORLDS_FIELD_CLAIMS_ENABLED_TIP),
    MAX_CLAIMS("claims.max-claims", "max_claims", 0, 10_000, TranslationKey.WORLDS_FIELD_MAX_CLAIMS, TranslationKey.WORLDS_FIELD_MAX_CLAIMS_TIP),
    MAX_CLAIM_SIZE("claims.max-size", "max_claim_size", 0, 100_000, TranslationKey.WORLDS_FIELD_MAX_CLAIM_SIZE, TranslationKey.WORLDS_FIELD_MAX_CLAIM_SIZE_TIP),
    KEEP_INVENTORY("keep-inventory", "keep_inventory", Type.BOOL, TranslationKey.WORLDS_FIELD_KEEP_INVENTORY, TranslationKey.WORLDS_FIELD_KEEP_INVENTORY_TIP),
    ALLOW_PRANKS("allow-pranks", "allow_pranks", Type.BOOL, TranslationKey.WORLDS_FIELD_ALLOW_PRANKS, TranslationKey.WORLDS_FIELD_ALLOW_PRANKS_TIP),
    EXPLOSIONS("explosions", "explosions", Type.BOOL, TranslationKey.WORLDS_FIELD_EXPLOSIONS, TranslationKey.WORLDS_FIELD_EXPLOSIONS_TIP),
    MOB_SPAWNING("mob-spawning", "mob_spawning", Type.BOOL, TranslationKey.WORLDS_FIELD_MOB_SPAWNING, TranslationKey.WORLDS_FIELD_MOB_SPAWNING_TIP),
    DIFFICULTY("difficulty", "difficulty", List.of("PEACEFUL", "EASY", "NORMAL", "HARD", "-"), TranslationKey.WORLDS_FIELD_DIFFICULTY, TranslationKey.WORLDS_FIELD_DIFFICULTY_TIP),
    GAME_MODE("game-mode", "game_mode", List.of("SURVIVAL", "CREATIVE", "ADVENTURE", "SPECTATOR", "-"), TranslationKey.WORLDS_FIELD_GAME_MODE, TranslationKey.WORLDS_FIELD_GAME_MODE_TIP),
    RESPAWN_WORLD("respawn-world", "respawn_world", Type.TEXT, TranslationKey.WORLDS_FIELD_RESPAWN_WORLD, TranslationKey.WORLDS_FIELD_RESPAWN_WORLD_TIP),
    SPAWN_X("spawn.x", "spawn_x", -30_000_000, 30_000_000, Type.NUMBER, TranslationKey.WORLDS_FIELD_SPAWN_X, TranslationKey.WORLDS_FIELD_SPAWN_X_TIP),
    SPAWN_Y("spawn.y", "spawn_y", -2_048, 2_048, Type.NUMBER, TranslationKey.WORLDS_FIELD_SPAWN_Y, TranslationKey.WORLDS_FIELD_SPAWN_Y_TIP),
    SPAWN_Z("spawn.z", "spawn_z", -30_000_000, 30_000_000, Type.NUMBER, TranslationKey.WORLDS_FIELD_SPAWN_Z, TranslationKey.WORLDS_FIELD_SPAWN_Z_TIP),
    SPAWN_YAW("spawn.yaw", "spawn_yaw", -180, 180, Type.NUMBER, TranslationKey.WORLDS_FIELD_SPAWN_YAW, TranslationKey.WORLDS_FIELD_SPAWN_YAW_TIP),
    SPAWN_PITCH("spawn.pitch", "spawn_pitch", -90, 90, Type.NUMBER, TranslationKey.WORLDS_FIELD_SPAWN_PITCH, TranslationKey.WORLDS_FIELD_SPAWN_PITCH_TIP),
    BORDER_SIZE("border.size", "border_size", 1, 59_999_968, Type.NUMBER, TranslationKey.WORLDS_FIELD_BORDER_SIZE, TranslationKey.WORLDS_FIELD_BORDER_SIZE_TIP),
    BORDER_CENTER_X("border.center-x", "border_center_x", -30_000_000, 30_000_000, Type.NUMBER, TranslationKey.WORLDS_FIELD_BORDER_X, TranslationKey.WORLDS_FIELD_BORDER_X_TIP),
    BORDER_CENTER_Z("border.center-z", "border_center_z", -30_000_000, 30_000_000, Type.NUMBER, TranslationKey.WORLDS_FIELD_BORDER_Z, TranslationKey.WORLDS_FIELD_BORDER_Z_TIP),
    LOCKS_ENABLED("blockprot-reloaded.enabled", "blockprot_enabled", Type.BOOL, TranslationKey.WORLDS_FIELD_LOCKS_ENABLED, TranslationKey.WORLDS_FIELD_LOCKS_ENABLED_TIP),
    MAX_LOCKS("blockprot-reloaded.max-locks", "max_locks", 0, 100_000, TranslationKey.WORLDS_FIELD_MAX_LOCKS, TranslationKey.WORLDS_FIELD_MAX_LOCKS_TIP);

    public enum Type {
        BOOL, WHOLE, NUMBER, TEXT, CHOICE
    }

    public static final String EMPTY = "-";
    private static final int TEXT_MAX = 64;

    private final String path;
    private final String mapKey;
    private final Type type;
    private final int min;
    private final int max;
    private final List<String> options;
    private final TranslationKey label;
    private final TranslationKey tip;

    ProfileField(String path, String mapKey, Type type, TranslationKey label, TranslationKey tip) {
        this(path, mapKey, type, 0, 0, List.of(), label, tip);
    }

    ProfileField(String path, String mapKey, int min, int max, TranslationKey label, TranslationKey tip) {
        this(path, mapKey, Type.WHOLE, min, max, List.of(), label, tip);
    }

    ProfileField(String path, String mapKey, int min, int max, Type type, TranslationKey label, TranslationKey tip) {
        this(path, mapKey, type, min, max, List.of(), label, tip);
    }

    ProfileField(String path, String mapKey, List<String> options, TranslationKey label, TranslationKey tip) {
        this(path, mapKey, Type.CHOICE, 0, 0, options, label, tip);
    }

    ProfileField(String path, String mapKey, Type type, int min, int max, List<String> options,
                 TranslationKey label, TranslationKey tip) {
        this.path = path;
        this.mapKey = mapKey;
        this.type = type;
        this.min = min;
        this.max = max;
        this.options = options;
        this.label = label;
        this.tip = tip;
    }

    public static Optional<ProfileField> byPath(String path) {
        return Arrays.stream(values()).filter(field -> field.path.equalsIgnoreCase(path)).findFirst();
    }

    public Optional<Object> parse(String raw) {
        String value = raw == null || raw.trim().equals(EMPTY) ? "" : raw.trim();
        return Optional.ofNullable(switch (type) {
            case BOOL -> switch (value.toLowerCase(Locale.ROOT)) {
                case "true", "on" -> Boolean.TRUE;
                case "false", "off" -> Boolean.FALSE;
                default -> null;
            };
            case WHOLE -> number(value);
            case NUMBER -> value.isEmpty() ? "" : number(value);
            case CHOICE -> value.isEmpty() ? "" : options.stream().filter(option -> option.equalsIgnoreCase(value)).findFirst().orElse(null);
            case TEXT -> value.length() <= TEXT_MAX ? value : null;
        });
    }

    private Object number(String value) {
        try {
            double number = type == Type.WHOLE ? Integer.parseInt(value) : Double.parseDouble(value);
            if (!(number >= min && number <= max)) {
                return null;
            }
            return number == Math.rint(number) ? (Object) (int) number : (Object) number;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public String path() {
        return path;
    }

    public String mapKey() {
        return mapKey;
    }

    public Type type() {
        return type;
    }

    public int min() {
        return min;
    }

    public int max() {
        return max;
    }

    public List<String> options() {
        return options;
    }

    public TranslationKey label() {
        return label;
    }

    public TranslationKey tip() {
        return tip;
    }
}
