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
package dev.zellys.guard.config;

import dev.zellys.guard.common.config.ConfigEntry;
import dev.zellys.guard.common.config.ConfigSchema;
import java.util.List;

public final class CoreSchema {
    private CoreSchema() {}

    public static void register(ConfigSchema schema) {
        schema.register(ConfigEntry.integer("config.yml", "config-version", "core", 3, 1, 100));
        schema.register(ConfigEntry.string("config.yml", "language_file", "core", "en"));
        schema.register(ConfigEntry.string("config.yml", "fallback_string", "core", "Unknown translation"));
        schema.register(ConfigEntry.bool("config.yml", "replace_translations", "core", true));
        schema.register(ConfigEntry.integer("config.yml", "dialog_max_row_width", "core", 600, 300, 1000));
        schema.register(ConfigEntry.bool("config.yml", "dialog.sprites", "core", true));
        schema.register(ConfigEntry.integer("config.yml", "dialog.sprite_min_protocol", "core", 773, 773, 100000));
        schema.register(ConfigEntry.integer("config.yml", "dialog.button_width", "core", 220, 150, 300));
        schema.register(ConfigEntry.bool("config.yml", "dialog.fixed_size", "core", true));
        schema.register(ConfigEntry.integer("config.yml", "dialog.body_width", "core", 400, 200, 600));
        schema.register(ConfigEntry.integer("config.yml", "dialog.page_size", "core", 12, 2, 48));
        schema.register(ConfigEntry.integer("config.yml", "dialog.text_max_length", "core", 256, 32, 4096));
        schema.register(ConfigEntry.integer("config.yml", "dialog.text_lines", "core", 4, 1, 20));
        schema.register(ConfigEntry.string("config.yml", "dialog.colors.on", "core", "#55FF55"));
        schema.register(ConfigEntry.string("config.yml", "dialog.colors.off", "core", "#AAAAAA"));
        schema.register(ConfigEntry.string("config.yml", "dialog.colors.number", "core", "#55FFFF"));
        schema.register(ConfigEntry.string("config.yml", "dialog.colors.text", "core", "#FFFF55"));
        schema.register(ConfigEntry.integer("config.yml", "config_search.page_size", "core", 12, 2, 48));
        schema.register(ConfigEntry.integer("config.yml", "config_search.min_chars", "core", 2, 1, 10));
        schema.register(ConfigEntry.integer("config.yml", "config_search.recent_size", "core", 6, 0, 30));
        schema.register(ConfigEntry.bool("config.yml", "use-menus", "core", true));
        schema.register(ConfigEntry.bool("config.yml", "bedrock_forms", "core", true));
        schema.register(ConfigEntry.bool("config.yml", "setup_notice", "core", true));
        schema.register(ConfigEntry.bool("config.yml", "apply_recommended_on_start", "core", false));
        schema.register(ConfigEntry.bool("config.yml", "admin_tiers.enabled", "core", false));
        schema.register(ConfigEntry.bool("config.yml", "blockprot_recommendation", "core", true));
        schema.register(ConfigEntry.bool("config.yml", "colorblind_default", "core", false));
        schema.register(ConfigEntry.bool("config.yml", "pranks_enabled", "core", false));
        schema.register(ConfigEntry.bool("config.yml", "privacy.pii.warn", "core", true));
        schema.register(ConfigEntry.choice("config.yml", "privacy.pii.mode", "core", "block", java.util.List.of("block", "mask", "off")));
        schema.register(ConfigEntry.integer("config.yml", "privacy.pii.min_phone_digits", "core", 7, 5, 15));
        schema.register(ConfigEntry.bool("config.yml", "privacy.export_enabled", "core", true));
        schema.register(ConfigEntry.integer("config.yml", "privacy.audit_days", "core", 365, 0, 3650));
        schema.register(ConfigEntry.bool("config.yml", "network.update_checks", "core", true));
        schema.register(ConfigEntry.bool("config.yml", "network.metrics_enabled", "core", true).restartOnly());
        schema.register(ConfigEntry.choice("config.yml", "console_control", "core", "full", java.util.List.of("full", "toggles", "off")));
        schema.register(ConfigEntry.integer("config.yml", "logs.keep_days", "core", 14, 1, 365));
        schema.register(ConfigEntry.bool("config.yml", "logs.debug", "core", false));
        schema.register(ConfigEntry.integer("config.yml", "backups.keep", "core", 10, 1, 100));
        schema.register(ConfigEntry.bool("config.yml", "nexus.follow_language", "core", true));
        schema.register(ConfigEntry.bool("config.yml", "nexus.integrate_command_and_menu", "core", true));

        for (dev.zellys.guard.text.Delivery.Kind kind : dev.zellys.guard.text.Delivery.Kind.values()) {
            schema.register(ConfigEntry.choice("config.yml", "messages.delivery.kinds." + kind.id(), "core", kind.recommended().id(),
                    java.util.Arrays.stream(dev.zellys.guard.text.Delivery.Channel.values()).map(dev.zellys.guard.text.Delivery.Channel::id).toList()));
        }
        schema.register(ConfigEntry.integer("config.yml", "messages.delivery.throttle_ms", "core", 1500, 0, 60000));
        for (dev.zellys.guard.text.DeliverySettings.TitlePart part : dev.zellys.guard.text.DeliverySettings.TitlePart.values()) {
            schema.register(ConfigEntry.integer("config.yml", "messages.delivery.title_times." + part.id(), "core",
                    part.fallback(), 0, 600));
        }

        for (String module : ConfigFiles.MODULES) {
            if (!"database".equals(module)) {
                schema.register(ConfigEntry.bool(ConfigFiles.moduleFile(module), "enabled", module, true).restartOnly());
            }
        }

        String updater = ConfigFiles.moduleFile("updater");
        schema.register(ConfigEntry.bool(updater, "check_on_start", "updater", true));
        schema.register(ConfigEntry.integer(updater, "check_interval_hours", "updater", 24, 0, 720));
        schema.register(ConfigEntry.string(updater, "repository", "updater", "Zaynr-Ecosystem/Zelly-s-Guard"));
        schema.register(ConfigEntry.bool(updater, "notify_admins", "updater", true));

        // Regions
        String regions = ConfigFiles.moduleFile("regions");
        schema.register(ConfigEntry.integer(regions, "max_per_player", "regions", 3, -1, 1000));
        schema.register(ConfigEntry.integer(regions, "min_size", "regions", 4, 1, 100));
        schema.register(ConfigEntry.integer(regions, "max_size", "regions", 500, -1, 100000));
        schema.register(ConfigEntry.bool(regions, "default_auto_expand_vertical", "regions", true));
        schema.register(ConfigEntry.bool(regions, "entry_titles", "regions", true));
        schema.register(ConfigEntry.integer(regions, "visualizer_duration_seconds", "regions", 15, 1, 120));
        schema.register(ConfigEntry.string(regions, "visualizer_particle", "regions", "FLAME"));

        // Combat
        String combat = ConfigFiles.moduleFile("combat");
        schema.register(ConfigEntry.integer(combat, "tag_duration_seconds", "combat", 15, 1, 300));
        schema.register(ConfigEntry.bool(combat, "disable_elytra", "combat", true));
        schema.register(ConfigEntry.bool(combat, "punish_disconnect", "combat", true));
        schema.register(ConfigEntry.choice(combat, "punish_action", "combat", "WARN",
                List.of("WARN", "KILL", "DROP_INVENTORY", "DROP_ALL", "COMMANDS", "NONE")));
        schema.register(ConfigEntry.list(combat, "punish_commands", "combat", List.of()));
        schema.register(ConfigEntry.bool(combat, "actionbar_timer", "combat", true));
        schema.register(ConfigEntry.list(combat, "blocked_commands", "combat", GuardConfig.DEFAULT_COMBAT_BLOCKED));

        // Graves
        String graves = ConfigFiles.moduleFile("graves");
        schema.register(ConfigEntry.integer(graves, "expiration_minutes", "graves", 60, 0, 1440));
        schema.register(ConfigEntry.integer(graves, "retain_xp_percent", "graves", 80, 0, 100));
        schema.register(ConfigEntry.bool(graves, "give_compass", "graves", true));
        schema.register(ConfigEntry.bool(graves, "hologram", "graves", true));
        schema.register(ConfigEntry.bool(graves, "block.enabled", "graves", true));
        schema.register(ConfigEntry.string(graves, "block.material", "graves", "PLAYER_HEAD"));
        schema.register(ConfigEntry.string(graves, "block.base", "graves", "MOSSY_COBBLESTONE"));
        schema.register(ConfigEntry.bool(graves, "compass_menu.enabled", "graves", true));
        schema.register(ConfigEntry.bool(graves, "path.enabled", "graves", true));
        schema.register(ConfigEntry.integer(graves, "path.duration_seconds", "graves", 10, 1, 120));
        schema.register(ConfigEntry.string(graves, "path.particle", "graves", "END_ROD"));
        schema.register(ConfigEntry.integer(graves, "path.length_blocks", "graves", 48, 4, 256));
        schema.register(ConfigEntry.bool(graves, "teleport.enabled", "graves", false));
        schema.register(ConfigEntry.integer(graves, "teleport.cost_levels", "graves", 0, 0, 1000));
        schema.register(ConfigEntry.integer(graves, "teleport.cooldown_seconds", "graves", 300, 0, 86400));

        // PvP
        String pvp = ConfigFiles.moduleFile("pvp");
        schema.register(ConfigEntry.bool(pvp, "default_enabled", "pvp", true));
        schema.register(ConfigEntry.integer(pvp, "toggle_cooldown_seconds", "pvp", 30, 0, 600));
        schema.register(ConfigEntry.integer(pvp, "newbie_protection_minutes", "pvp", 0, 0, 10080));

        // AntiXray
        String antixray = ConfigFiles.moduleFile("antixray");
        schema.register(ConfigEntry.bool(antixray, "alert_staff", "antixray", true));
        schema.register(ConfigEntry.integer(antixray, "suspicion_threshold", "antixray", 10, 1, 100));
        schema.register(ConfigEntry.integer(antixray, "min_veins", "antixray", 3, 1, 100));
        schema.register(ConfigEntry.integer(antixray, "window_minutes", "antixray", 30, 1, 1440));
        schema.register(ConfigEntry.list(antixray, "tracked_ores", "antixray",
                List.of("DIAMOND_ORE", "DEEPSLATE_DIAMOND_ORE", "EMERALD_ORE", "DEEPSLATE_EMERALD_ORE", "ANCIENT_DEBRIS")));

        // Logging
        String logging = ConfigFiles.moduleFile("logging");
        schema.register(ConfigEntry.integer(logging, "retention_days", "logging", 30, 1, 365));
        schema.register(ConfigEntry.integer(logging, "queue_batch_size", "logging", 100, 10, 10000));
        schema.register(ConfigEntry.integer(logging, "rollback_limit", "logging", 5000, 1, 1000000));
        for (String kind : List.of("containers", "chat", "commands", "kills", "signs", "fire", "explosions", "liquids", "mobs")) {
            schema.register(ConfigEntry.bool(logging, "track." + kind, "logging", true));
        }
        schema.register(ConfigEntry.list(logging, "track.command_redact", "logging", GuardConfig.DEFAULT_COMMAND_REDACT));

        // Claims
        String claims = ConfigFiles.moduleFile("claims");
        schema.register(ConfigEntry.string(claims, "tool_material", "claims", "GOLDEN_SHOVEL"));
        schema.register(ConfigEntry.string(claims, "selection_corner_particle", "claims", "HAPPY_VILLAGER"));
        schema.register(ConfigEntry.bool(claims, "blocks.enabled", "claims", true));
        schema.register(ConfigEntry.integer(claims, "blocks.starting", "claims", 150, 0, 1000000));
        schema.register(ConfigEntry.integer(claims, "blocks.per_hour", "claims", 100, 0, 100000));
        schema.register(ConfigEntry.integer(claims, "blocks.max_accrued", "claims", 20000, 0, 10000000));
        schema.register(ConfigEntry.choice(claims, "trust.default_level", "claims", "BUILD", List.of("ACCESS", "CONTAINER", "BUILD", "MANAGE")));
        schema.register(ConfigEntry.integer(claims, "expiration_days", "claims", 0, 0, 3650));
        schema.register(ConfigEntry.bool(claims, "map_markers.enabled", "claims", true));
        schema.register(ConfigEntry.string(claims, "map_markers.label", "claims", "Claims"));
        schema.register(ConfigEntry.string(claims, "map_markers.color", "claims", "#F2D16B"));
        schema.register(ConfigEntry.bool(claims, "wand.remove_after_use", "claims", true));
        schema.register(ConfigEntry.integer(claims, "names.max_length", "claims", 32, 4, 64));
        schema.register(ConfigEntry.integer(claims, "borders.duration_seconds", "claims", 15, 1, 300));
        schema.register(ConfigEntry.integer(claims, "borders.below", "claims", 5, 0, 64));
        schema.register(ConfigEntry.integer(claims, "borders.above", "claims", 10, 0, 64));
        schema.register(ConfigEntry.string(claims, "borders.particle", "claims", "END_ROD"));
        schema.register(ConfigEntry.integer(claims, "borders.step", "claims", 2, 1, 8));
        schema.register(ConfigEntry.integer(claims, "borders.refresh_ticks", "claims", 10, 2, 100));
        schema.register(ConfigEntry.integer(claims, "locate.duration_seconds", "claims", 20, 1, 300));
        schema.register(ConfigEntry.string(claims, "locate.particle", "claims", "END_ROD"));
        schema.register(ConfigEntry.integer(claims, "locate.step", "claims", 2, 1, 8));
        schema.register(ConfigEntry.integer(claims, "locate.refresh_ticks", "claims", 10, 2, 100));
        schema.register(ConfigEntry.bool(claims, "locate.corners", "claims", false));
        schema.register(ConfigEntry.bool(claims, "greetings.enabled", "claims", true));
        schema.register(ConfigEntry.integer(claims, "greetings.max_length", "claims", 64, 8, 256));
        schema.register(ConfigEntry.bool(claims, "greetings.allow_colors", "claims", true));
        schema.register(ConfigEntry.integer(claims, "greetings.cooldown_seconds", "claims", 3, 0, 600));
        schema.register(ConfigEntry.bool(claims, "protected_blocks.use_blockprot_lockables", "claims", true));
        schema.register(ConfigEntry.bool(claims, "protected_blocks.use_blockprot_entities", "claims", true));
        schema.register(ConfigEntry.list(claims, "protected_blocks.materials", "claims",
            dev.zellys.guard.region.ProtectedBlocks.DEFAULT_MATERIALS));
        schema.register(ConfigEntry.list(claims, "protected_blocks.groups", "claims",
            dev.zellys.guard.region.ProtectedBlocks.DEFAULT_GROUPS));
        schema.register(ConfigEntry.bool(claims, "protected_blocks.plugin_hooks", "claims", true));
        schema.register(ConfigEntry.integer(claims, "protected_blocks.notice_cooldown_seconds", "claims", 3, 0, 60));
        schema.register(ConfigEntry.bool(claims, "block_locks.enabled", "claims", true));
        schema.register(ConfigEntry.bool(claims, "block_locks.bind_member_locks", "claims", false));
        schema.register(ConfigEntry.choice(claims, "block_locks.on_abandon", "claims", "keep", List.of("keep", "unlock")));
        schema.register(ConfigEntry.integer(claims, "block_locks.count_cache_seconds", "claims", 30, 0, 600));
        schema.register(ConfigEntry.integer(claims, "block_locks.locks_per_page", "claims", 8, 1, 30));
        schema.register(ConfigEntry.bool(claims, "block_locks.queue_unloaded", "claims", true));
        for (String key : List.of("build", "protected_blocks", "interact", "use", "chest_access", "pvp", "explosions", "fire",
                "mob_griefing")) {
            schema.register(ConfigEntry.bool(claims, "default_protection." + key, "claims", true));
        }
        for (String key : List.of("mob_spawning", "entry", "item_drop", "item_pickup")) {
            schema.register(ConfigEntry.bool(claims, "default_protection." + key, "claims", false));
        }

        String database = ConfigFiles.moduleFile("database");
        schema.register(ConfigEntry.choice(database, "storage.type", "core", "sqlite", List.of("sqlite", "mysql")).restartOnly());
        schema.register(ConfigEntry.string(database, "storage.sqlite.file", "core", "guard.db").restartOnly());
        schema.register(ConfigEntry.string(database, "storage.mysql.host", "core", "localhost").restartOnly());
        schema.register(ConfigEntry.integer(database, "storage.mysql.port", "core", 3306, 1, 65535).restartOnly());
        schema.register(ConfigEntry.string(database, "storage.mysql.database", "core", "guard").restartOnly());
        schema.register(ConfigEntry.string(database, "storage.mysql.user", "core", "guard").restartOnly());
        schema.register(ConfigEntry.string(database, "storage.mysql.password", "core", "").restartOnly());
        schema.register(ConfigEntry.integer(database, "storage.mysql.pool_size", "core", 10, 2, 64).restartOnly());
    }
}
