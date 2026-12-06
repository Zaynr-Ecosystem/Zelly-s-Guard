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

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class GuardConfig {
    private final String language;
    private final String fallbackString;
    private final boolean replaceTranslations;
    private final boolean useDialogs;
    private final boolean bedrockForms;
    private final boolean setupNotice;
    private final boolean applyRecommendedOnStart;
    private final boolean adminTiersEnabled;
    private final boolean blockprotRecommendation;
    private final boolean colorblindDefault;
    private final boolean followNexusLanguage;
    private final boolean integrateNexusCommandAndMenu;
    private final Map<String, Boolean> modules;
    private final Map<String, Object> database;
    private final Map<String, Object> rawConfig;
    private final AutoReloadSettings autoReload;

    public record AutoReloadSettings(
            boolean enabled,
            int checkIntervalSeconds,
            boolean notifyAdmins
    ) {
        public AutoReloadSettings() {
            this(true, 3, true);
        }
    }

    private GuardConfig(
            String language,
            String fallbackString,
            boolean replaceTranslations,
            boolean useDialogs,
            boolean bedrockForms,
            boolean setupNotice,
            boolean applyRecommendedOnStart,
            boolean adminTiersEnabled,
            boolean blockprotRecommendation,
            boolean colorblindDefault,
            boolean followNexusLanguage,
            Map<String, Boolean> modules,
            Map<String, Object> database,
            Map<String, Object> rawConfig,
            AutoReloadSettings autoReload
    ) {
        this(
                language,
                fallbackString,
                replaceTranslations,
                useDialogs,
                bedrockForms,
                setupNotice,
                applyRecommendedOnStart,
                adminTiersEnabled,
                blockprotRecommendation,
                colorblindDefault,
                followNexusLanguage,
                rawConfig != null ? bool(rawConfig, "nexus.integrate_command_and_menu", true) : true,
                modules,
                database,
                rawConfig,
                autoReload
        );
    }

    private GuardConfig(
            String language,
            String fallbackString,
            boolean replaceTranslations,
            boolean useDialogs,
            boolean bedrockForms,
            boolean setupNotice,
            boolean applyRecommendedOnStart,
            boolean adminTiersEnabled,
            boolean blockprotRecommendation,
            boolean colorblindDefault,
            boolean followNexusLanguage,
            boolean integrateNexusCommandAndMenu,
            Map<String, Boolean> modules,
            Map<String, Object> database,
            Map<String, Object> rawConfig,
            AutoReloadSettings autoReload
    ) {
        this.language = language;
        this.fallbackString = fallbackString;
        this.replaceTranslations = replaceTranslations;
        this.useDialogs = useDialogs;
        this.bedrockForms = bedrockForms;
        this.setupNotice = setupNotice;
        this.applyRecommendedOnStart = applyRecommendedOnStart;
        this.adminTiersEnabled = adminTiersEnabled;
        this.blockprotRecommendation = blockprotRecommendation;
        this.colorblindDefault = colorblindDefault;
        this.followNexusLanguage = followNexusLanguage;
        this.integrateNexusCommandAndMenu = integrateNexusCommandAndMenu;
        this.modules = modules;
        this.database = database;
        this.rawConfig = rawConfig;
        this.autoReload = autoReload != null ? autoReload : new AutoReloadSettings();
    }

    public static final List<String> DEFAULT_COMMAND_REDACT = List.of("login", "l", "register", "reg",
            "changepassword", "changepass", "unregister", "totp", "2fa", "msg", "tell", "w", "whisper", "m",
            "t", "pm", "dm", "r", "reply", "mail");

    public static GuardConfig load(ConfigFiles files) {
        Map<String, Object> cfg = files.values("config.yml");
        Map<String, Object> values = new HashMap<>(cfg);
        Map<String, Boolean> mods = new HashMap<>();
        for (String module : ConfigFiles.MODULES) {
            Map<String, Object> moduleValues = files.values(ConfigFiles.moduleFile(module));
            mods.put(module, bool(moduleValues, "enabled", true));
            for (Map.Entry<String, Object> e : moduleValues.entrySet()) {
                if (!"enabled".equals(e.getKey())) {
                    values.put(module + "." + e.getKey(), e.getValue());
                }
            }
        }
        Map<String, Object> db = files.values(ConfigFiles.moduleFile("database"));

        return new GuardConfig(
                (String) cfg.get("language_file"),
                (String) cfg.get("fallback_string"),
                (Boolean) cfg.get("replace_translations"),
                resolveUseDialogs(cfg),
                bool(cfg, "bedrock_forms", true),
                bool(cfg, "setup_notice", true),
                bool(cfg, "apply_recommended_on_start", false),
                bool(cfg, "admin_tiers.enabled", false),
                bool(cfg, "blockprot_recommendation", true),
                (Boolean) cfg.get("colorblind_default"),
                (Boolean) cfg.get("nexus.follow_language"),
                bool(cfg, "nexus.integrate_command_and_menu", true),
                mods,
                db,
                values,
                new AutoReloadSettings(
                        bool(cfg, "auto_reload.enabled", true),
                        Math.max(1, cfg.containsKey("auto_reload.check_interval_seconds") ? ((Number) cfg.get("auto_reload.check_interval_seconds")).intValue() : 3),
                        bool(cfg, "auto_reload.notify_admins", true)
                )
        );
    }

    private static boolean resolveUseDialogs(Map<String, Object> cfg) {
        return true;
    }

    private static boolean bool(Map<String, Object> cfg, String key, boolean def) {
        Object value = cfg.get(key);
        return value instanceof Boolean b ? b : def;
    }

    public String language() {
        return language;
    }

    public String languageFile() {
        return language;
    }

    public String storageType() {
        Object type = database != null ? database.get("storage.type") : null;
        return type != null ? type.toString() : "sqlite";
    }

    public String fallbackString() {
        return fallbackString;
    }

    public boolean replaceTranslations() {
        return replaceTranslations;
    }

    public boolean dialogs() {
        return useDialogs;
    }

    public boolean useDialogs() {
        return useDialogs;
    }

    public boolean bedrockForms() {
        return bedrockForms;
    }

    public boolean setupNotice() {
        return setupNotice;
    }

    public boolean applyRecommendedOnStart() {
        return applyRecommendedOnStart;
    }

    public boolean adminTiersEnabled() {
        return adminTiersEnabled;
    }

    public boolean blockprotRecommendation() {
        return blockprotRecommendation;
    }

    public boolean colorblindDefault() {
        return colorblindDefault;
    }

    public boolean followNexusLanguage() {
        return followNexusLanguage;
    }

    public boolean integrateNexusCommandAndMenu() {
        return integrateNexusCommandAndMenu;
    }

    public boolean module(String id) {
        return modules.getOrDefault(id, false);
    }

    public Map<String, Boolean> modules() {
        return Collections.unmodifiableMap(modules);
    }

    public Map<String, Object> database() {
        return database;
    }

    public AutoReloadSettings autoReload() {
        return autoReload;
    }

    public int regionMaxPerPlayer() {
        return getInt("regions.max_per_player", 3);
    }

    public int dialogMaxRowWidth() {
        return Math.clamp(getInt("dialog_max_row_width", 600), 300, 1000);
    }

    /** A setting of the dialog menus and the settings search ({@code dialog.*}, {@code config_search.*}). */
    public int intAt(String path, int fallback) {
        return getInt(path, fallback);
    }

    public boolean flagAt(String path, boolean fallback) {
        return getBool(path, fallback);
    }

    public String textAt(String path, String fallback) {
        return getString(path, fallback);
    }

    public int regionMinSize() {
        return getInt("regions.min_size", 4);
    }

    public int regionMaxSize() {
        return getInt("regions.max_size", 500);
    }

    public boolean regionAutoExpandVertical() {
        return getBool("regions.default_auto_expand_vertical", true);
    }

    public boolean regionEntryTitles() {
        return getBool("regions.entry_titles", false);
    }

    public int regionVisualizerDurationSeconds() {
        return getInt("regions.visualizer_duration_seconds", 15);
    }

    public String regionVisualizerParticle() {
        return getString("regions.visualizer_particle", "FLAME");
    }

    public int combatTagDurationSeconds() {
        return getInt("combat.tag_duration_seconds", 15);
    }

    public boolean combatDisableElytra() {
        return getBool("combat.disable_elytra", true);
    }

    public boolean combatPunishDisconnect() {
        return getBool("combat.punish_disconnect", true);
    }

    public String combatPunishAction() {
        return getString("combat.punish_action", "WARN");
    }

    public List<String> combatPunishCommands() {
        Object val = rawConfig.get("combat.punish_commands");
        return val instanceof List<?> list ? list.stream().map(String::valueOf).toList() : List.of();
    }

    public boolean combatActionbarTimer() {
        return getBool("combat.actionbar_timer", true);
    }

    public int graveExpirationMinutes() {
        return getInt("graves.expiration_minutes", 60);
    }

    public int graveRetainXpPercent() {
        return getInt("graves.retain_xp_percent", 80);
    }

    public boolean graveGiveCompass() {
        return getBool("graves.give_compass", true);
    }

    public boolean graveHologram() {
        return getBool("graves.hologram", true);
    }

    /** Bare /zg opens the user menu (true, default) or prints the help (false). */
    public boolean useMenus() {
        return getBool("use-menus", true);
    }

    public boolean pranksEnabled() {
        return getBool("pranks_enabled", false);
    }

    public boolean pvpDefaultEnabled() {
        return getBool("pvp.default_enabled", true);
    }

    public int pvpNewbieProtectionMinutes() {
        return getInt("pvp.newbie_protection_minutes", 0);
    }

    public int pvpToggleCooldownSeconds() {
        return getInt("pvp.toggle_cooldown_seconds", 30);
    }

    public boolean antixrayAlertStaff() {
        return getBool("antixray.alert_staff", true);
    }

    public int antixraySuspicionThreshold() {
        return getInt("antixray.suspicion_threshold", 10);
    }

    public int logsKeepDays() {
        return Math.max(1, getInt("logs.keep_days", 14));
    }

    public boolean logsDebug() {
        return getBool("logs.debug", false);
    }

    public int backupsKeep() {
        return Math.max(1, getInt("backups.keep", 10));
    }

    public int loggingRetentionDays() {
        return getInt("logging.retention_days", 30);
    }

    public int loggingRollbackLimit() {
        return Math.max(1, getInt("logging.rollback_limit", 5000));
    }

    public boolean loggingTracks(String kind) {
        return getBool("logging.track." + kind, true);
    }

    public static final List<String> DEFAULT_COMBAT_BLOCKED = List.of("spawn", "home", "homes", "warp", "tpa", "tpaccept",
            "tpahere", "tp", "back", "rtp", "wild", "ec", "enderchest");

    public List<String> combatBlockedCommands() {
        Object val = rawConfig.get("combat.blocked_commands");
        return val instanceof List<?> list ? list.stream().map(String::valueOf).toList() : DEFAULT_COMBAT_BLOCKED;
    }

    public List<String> loggingCommandRedact() {
        Object val = rawConfig.get("logging.track.command_redact");
        return val instanceof List<?> list ? list.stream().map(String::valueOf).toList() : DEFAULT_COMMAND_REDACT;
    }

    public int loggingQueueBatchSize() {
        return getInt("logging.queue_batch_size", 100);
    }

    public String claimsToolMaterial() {
        return getString("claims.tool_material", "GOLDEN_SHOVEL");
    }

    public String claimsSelectionParticle() {
        return getString("claims.selection_corner_particle", "HAPPY_VILLAGER");
    }

    public boolean claimsBlocksEnabled() {
        return getBool("claims.blocks.enabled", true);
    }

    public int claimsStartingBlocks() {
        return getInt("claims.blocks.starting", 150);
    }

    public int claimsBlocksPerHour() {
        return getInt("claims.blocks.per_hour", 100);
    }

    public int claimsBlocksMaxAccrued() {
        return getInt("claims.blocks.max_accrued", 20000);
    }

    public boolean claimsMapMarkersEnabled() {
        return getBool("claims.map_markers.enabled", true);
    }

    public String claimsMapMarkersLabel() {
        return getString("claims.map_markers.label", "Claims");
    }

    public String claimsMapMarkersColor() {
        return getString("claims.map_markers.color", "#F2D16B");
    }

    public int claimsExpirationDays() {
        return getInt("claims.expiration_days", 0);
    }

    public String claimsDefaultTrust() {
        return getString("claims.trust.default_level", "BUILD");
    }

    public int claimsInt(String key, int def) {
        return getInt("claims." + key, def);
    }

    public boolean claimsBool(String key, boolean def) {
        return getBool("claims." + key, def);
    }

    public List<String> claimsList(String key, List<String> def) {
        Object val = rawConfig.get("claims." + key);
        return val instanceof List<?> list ? list.stream().map(String::valueOf).toList() : def;
    }

    public String claimsString(String key, String def) {
        return getString("claims." + key, def);
    }

    public boolean gravesBool(String key, boolean def) {
        return getBool("graves." + key, def);
    }

    public int gravesInt(String key, int def) {
        return getInt("graves." + key, def);
    }

    public String gravesString(String key, String def) {
        return getString("graves." + key, def);
    }

    public String theme(String key, String def) {
        return getString("theme." + key, def);
    }

    private int getInt(String key, int def) {
        Object val = rawConfig.get(key);
        return val instanceof Number n ? n.intValue() : def;
    }

    private boolean getBool(String key, boolean def) {
        Object val = rawConfig.get(key);
        return val instanceof Boolean b ? b : def;
    }

    private String getString(String key, String def) {
        Object val = rawConfig.get(key);
        return val != null ? val.toString() : def;
    }
}
