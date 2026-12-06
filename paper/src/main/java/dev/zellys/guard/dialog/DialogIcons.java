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

import java.util.Locale;
import java.util.Map;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.jetbrains.annotations.NotNull;

/** The item picture of each button, the same in vanilla dialogs and in the mod. */
public final class DialogIcons {
    /** Only an id nobody described gets this one; DialogIconsTest fails when a shipped button does. */
    static final String FALLBACK = "minecraft:shield";

    private static final Map<String, String> EXACT = Map.ofEntries(
        Map.entry("claim", "minecraft:golden_shovel"),
        Map.entry("sec_", "minecraft:paper"),
        Map.entry("hub", "minecraft:oak_door"),
        Map.entry("link", "minecraft:lead"),
        Map.entry("log", "minecraft:lectern"),
        Map.entry("prank", "minecraft:firework_rocket"),
        Map.entry("updater", "minecraft:clock"),
        Map.entry("compass_menu", "minecraft:compass"),
        Map.entry("default_protection", "minecraft:bricks"),
        Map.entry("back", "minecraft:oak_door"),
        Map.entry("close", "minecraft:barrier"),
        Map.entry("prev", "minecraft:spectral_arrow"),
        Map.entry("prev_disabled", "minecraft:spectral_arrow"),
        Map.entry("next", "minecraft:arrow"),
        Map.entry("next_disabled", "minecraft:arrow"),
        Map.entry("claims", "minecraft:golden_shovel"),
        Map.entry("members", "minecraft:player_head"),
        Map.entry("add_member", "minecraft:name_tag"),
        Map.entry("add_name", "minecraft:oak_sign"),
        Map.entry("remove", "minecraft:barrier"),
        Map.entry("apply_level", "minecraft:writable_book"),
        Map.entry("abandon", "minecraft:tnt"),
        Map.entry("show_borders", "minecraft:blaze_powder"),
        Map.entry("show", "minecraft:blaze_powder"),
        Map.entry("wand", "minecraft:golden_hoe"),
        Map.entry("claim_blocks", "minecraft:grass_block"),
        Map.entry("claim_locks", "minecraft:tripwire_hook"),
        Map.entry("change_claim", "minecraft:ender_pearl"),
        Map.entry("adjust_blocks", "minecraft:scaffolding"),
        Map.entry("transfer", "minecraft:ender_chest"),
        Map.entry("rename", "minecraft:anvil"),
        Map.entry("flags_page", "minecraft:white_banner"),
        Map.entry("subdivide", "minecraft:shears"),
        Map.entry("inspect", "minecraft:spyglass"),
        Map.entry("lookup", "minecraft:book"),
        Map.entry("locate", "minecraft:compass"),
        Map.entry("restore", "minecraft:recovery_compass"),
        Map.entry("purge", "minecraft:lava_bucket"),
        Map.entry("messages", "minecraft:oak_sign"),
        Map.entry("delivery_all_chat", "minecraft:writable_book"),
        Map.entry("delivery_recommended", "minecraft:nether_star"),
        Map.entry("delivery_per_message", "minecraft:name_tag"),
        Map.entry("delivery_throttle", "minecraft:repeater"),
        Map.entry("delivery_fade_in", "minecraft:glowstone_dust"),
        Map.entry("delivery_stay", "minecraft:clock"),
        Map.entry("delivery_fade_out", "minecraft:gunpowder"),
        Map.entry("delivery_reset", "minecraft:tnt"),
        Map.entry("delivery_kind_denied", "minecraft:barrier"),
        Map.entry("delivery_kind_notice", "minecraft:bell"),
        Map.entry("delivery_kind_cooldown", "minecraft:clock"),
        Map.entry("delivery_kind_result", "minecraft:emerald"),
        Map.entry("delivery_kind_error", "minecraft:redstone"),
        Map.entry("delivery_kind_info", "minecraft:book"),
        Map.entry("worlds", "minecraft:grass_block"),
        Map.entry("worlds_toggle", "minecraft:lever"),
        Map.entry("worlds_reload", "minecraft:ender_eye"),
        Map.entry("worlds_profiles", "minecraft:filled_map"),
        Map.entry("worlds_create", "minecraft:writable_book"),
        Map.entry("worlds_assign", "minecraft:name_tag"),
        Map.entry("worlds_edit", "minecraft:comparator"),
        Map.entry("worlds_rename", "minecraft:anvil"),
        Map.entry("worlds_delete", "minecraft:lava_bucket"),
        Map.entry("assign_none", "minecraft:gray_dye"),
        Map.entry("flag_pvp", "minecraft:iron_sword"),
        Map.entry("flag_mob-spawning", "minecraft:zombie_head"),
        Map.entry("flag_fire", "minecraft:flint_and_steel"),
        Map.entry("flag_explosions", "minecraft:tnt"),
        Map.entry("flag_entry", "minecraft:oak_door"),
        Map.entry("flag_build", "minecraft:bricks"),
        Map.entry("flag_interact", "minecraft:lever"),
        Map.entry("flag_use", "minecraft:stone_button"),
        Map.entry("flag_chest-access", "minecraft:chest"),
        Map.entry("flag_item-drop", "minecraft:dropper"),
        Map.entry("flag_item-pickup", "minecraft:hopper"),
        Map.entry("flag_inherit", "minecraft:lead"),
        Map.entry("flag_protected-blocks", "minecraft:beacon"),
        Map.entry("level_access", "minecraft:oak_button"),
        Map.entry("level_container", "minecraft:chest"),
        Map.entry("level_build", "minecraft:bricks"),
        Map.entry("level_manage", "minecraft:writable_book"),
        Map.entry("text_greeting", "minecraft:poppy"),
        Map.entry("text_farewell", "minecraft:feather"),
        Map.entry("regions", "minecraft:filled_map"),
        Map.entry("region", "minecraft:compass"),
        Map.entry("region_flags", "minecraft:white_banner"),
        Map.entry("create_region", "minecraft:wooden_axe"),
        Map.entry("delete_region", "minecraft:lava_bucket"),
        Map.entry("stones", "minecraft:lodestone"),
        Map.entry("stone", "minecraft:lodestone"),
        Map.entry("new_tier", "minecraft:crafting_table"),
        Map.entry("give", "minecraft:hopper"),
        Map.entry("give_me", "minecraft:chest"),
        Map.entry("give_all", "minecraft:bundle"),
        Map.entry("give_player", "minecraft:player_head"),
        Map.entry("graves", "minecraft:skeleton_skull"),
        Map.entry("grave", "minecraft:skeleton_skull"),
        Map.entry("grave_path", "minecraft:leather_boots"),
        Map.entry("grave_teleport", "minecraft:ender_pearl"),
        Map.entry("combat", "minecraft:iron_sword"),
        Map.entry("pvp", "minecraft:diamond_sword"),
        Map.entry("toggle_pvp", "minecraft:diamond_sword"),
        Map.entry("newbie_off", "minecraft:wheat_seeds"),
        Map.entry("antixray", "minecraft:diamond_ore"),
        Map.entry("update", "minecraft:clock"),
        Map.entry("logging", "minecraft:writable_book"),
        Map.entry("blacklist", "minecraft:barrier"),
        Map.entry("config", "minecraft:comparator"),
        Map.entry("lang", "minecraft:book"),
        Map.entry("languages", "minecraft:book"),
        Map.entry("lang_en", "minecraft:book"),
        Map.entry("lang_es", "minecraft:writable_book"),
        Map.entry("integrations", "minecraft:chain_command_block"),
        Map.entry("blockprot", "minecraft:iron_door"),
        Map.entry("blockprot_reloaded", "minecraft:iron_door"),
        Map.entry("floodgate", "minecraft:bell"),
        Map.entry("luckperms", "minecraft:enchanted_book"),
        Map.entry("nexus", "minecraft:nether_star"),
        Map.entry("papi", "minecraft:name_tag"),
        Map.entry("reload", "minecraft:ender_eye"),
        Map.entry("settings", "minecraft:ender_eye"),
        Map.entry("module_settings", "minecraft:comparator"),
        Map.entry("nav_home", "minecraft:compass"),
        Map.entry("about", "minecraft:knowledge_book"),
        Map.entry("modules", "minecraft:bookshelf"),
        Map.entry("admin", "minecraft:command_block"),
        Map.entry("info", "minecraft:book"),
        Map.entry("status", "minecraft:redstone_torch"),
        Map.entry("reports", "minecraft:lectern"),
        Map.entry("debug", "minecraft:repeater"),
        Map.entry("pranks", "minecraft:firework_rocket"),
        Map.entry("console_control", "minecraft:comparator"),
        Map.entry("config_cli", "minecraft:comparator"),
        Map.entry("placements", "minecraft:map"),
        Map.entry("player_data", "minecraft:player_head"),
        Map.entry("data_network", "minecraft:ender_pearl"),
        Map.entry("data_view", "minecraft:spyglass"),
        Map.entry("data_export", "minecraft:writable_book"),
        Map.entry("data_purge", "minecraft:lava_bucket"),
        Map.entry("data_delete", "minecraft:tnt"),
        Map.entry("mydata", "minecraft:player_head"),
        Map.entry("network", "minecraft:ender_pearl"),
        Map.entry("player_actions", "minecraft:player_head"),
        Map.entry("list", "minecraft:bookshelf"),
        Map.entry("here", "minecraft:spyglass"),
        Map.entry("preview", "minecraft:spyglass"),
        Map.entry("apply", "minecraft:lime_dye"),
        Map.entry("cancel", "minecraft:red_dye"),
        Map.entry("add", "minecraft:name_tag"),
        Map.entry("type_name", "minecraft:name_tag"),
        Map.entry("add_hand", "minecraft:hopper"),
        Map.entry("delete", "minecraft:lava_bucket"),
        Map.entry("confirm_yes", "minecraft:lime_dye"),
        Map.entry("confirm_no", "minecraft:red_dye"),
        Map.entry("delete_yes", "minecraft:lime_dye"),
        Map.entry("yes", "minecraft:lime_dye"),
        Map.entry("no", "minecraft:red_dye"),
        Map.entry("apply_recommended", "minecraft:nether_star"),
        Map.entry("apply_recommended_module", "minecraft:nether_star"),
        Map.entry("toggle_all", "minecraft:lever"),
        Map.entry("toggle_module_bools", "minecraft:lever"),
        Map.entry("cat_core", "minecraft:comparator"),
        Map.entry("config_recent", "minecraft:clock"),
        Map.entry("form_edit", "minecraft:writable_book"),
        Map.entry("search_submit", "minecraft:spyglass")
    );

    /** Words looked up in the id, first match wins. */
    private static final String[][] KEYWORDS = {
        {"colors.text", "minecraft:white_dye"},
        {"colors.muted", "minecraft:light_gray_dye"},
        {"colors.success", "minecraft:lime_dye"},
        {"colors.warning", "minecraft:yellow_dye"},
        {"colors.error", "minecraft:red_dye"},
        {"colors.highlight", "minecraft:orange_dye"},
        {"colors.accent", "minecraft:light_blue_dye"},
        {"colors.on", "minecraft:lime_dye"},
        {"colors.off", "minecraft:gray_dye"},
        {"colors.number", "minecraft:cyan_dye"},
        {"delivery.kinds.denied", "minecraft:barrier"},
        {"delivery.kinds.notice", "minecraft:bell"},
        {"delivery.kinds.cooldown", "minecraft:clock"},
        {"delivery.kinds.result", "minecraft:emerald"},
        {"delivery.kinds.error", "minecraft:redstone"},
        {"delivery.kinds.info", "minecraft:book"},
        {"password", "minecraft:tripwire_hook"},
        {"mysql.user", "minecraft:name_tag"},
        {"mysql.host", "minecraft:ender_pearl"},
        {"mysql.port", "minecraft:iron_door"},
        {"mysql.database", "minecraft:chest"},
        {"sqlite.file", "minecraft:paper"},
        {"pool_size", "minecraft:water_bucket"},
        {"storage.type", "minecraft:barrel"},
        {"repository", "minecraft:writable_book"},
        {"sprite_min_protocol", "minecraft:spyglass"},
        {"button_width", "minecraft:oak_button"},
        {"body_width", "minecraft:oak_sign"},
        {"row_width", "minecraft:painting"},
        {"page_size", "minecraft:bookshelf"},
        {"per_page", "minecraft:bookshelf"},
        {"text_max_length", "minecraft:writable_book"},
        {"text_lines", "minecraft:lectern"},
        {"min_chars", "minecraft:feather"},
        {"recent_size", "minecraft:clock"},
        {"language_file", "minecraft:book"},
        {"fallback_string", "minecraft:knowledge_book"},
        {"prefix", "minecraft:name_tag"},
        {"overrides", "minecraft:writable_book"},
        {"throttle", "minecraft:repeater"},
        {"fade_in", "minecraft:glowstone_dust"},
        {"fade_out", "minecraft:gunpowder"},
        {"title_times.stay", "minecraft:clock"},
        {"keep_days", "minecraft:barrel"},
        {"backups", "minecraft:ender_chest"},
        {"retention", "minecraft:barrel"},
        {"retain_xp", "minecraft:experience_bottle"},
        {"check_interval", "minecraft:repeater"},
        {"suspicion", "minecraft:redstone_torch"},
        {"min_veins", "minecraft:diamond_ore"},
        {"window_minutes", "minecraft:clock"},
        {"tracked_ores", "minecraft:iron_ore"},
        {"denied_blocks", "minecraft:barrier"},
        {"tool_material", "minecraft:golden_shovel"},
        {"particle", "minecraft:blaze_powder"},
        {"cooldown", "minecraft:snowball"},
        {"notice_cooldown", "minecraft:snowball"},
        {"expiration", "minecraft:clock"},
        {"newbie", "minecraft:wheat_seeds"},
        {"duration", "minecraft:clock"},
        {"blocks.starting", "minecraft:grass_block"},
        {"per_hour", "minecraft:hopper"},
        {"max_accrued", "minecraft:bundle"},
        {"default_level", "minecraft:oak_button"},
        {"map_markers.label", "minecraft:name_tag"},
        {"color", "minecraft:painting"},
        {"max_length", "minecraft:writable_book"},
        {"borders.below", "minecraft:dirt"},
        {"borders.above", "minecraft:oak_leaves"},
        {".step", "minecraft:leather_boots"},
        {"refresh_ticks", "minecraft:repeater"},
        {"protected_blocks.materials", "minecraft:bricks"},
        {"protected_blocks.groups", "minecraft:chest"},
        {"on_abandon", "minecraft:tnt"},
        {"cache", "minecraft:ender_chest"},
        {"punish_action", "minecraft:iron_axe"},
        {"punish_commands", "minecraft:command_block"},
        {"blocked_commands", "minecraft:iron_bars"},
        {"command_redact", "minecraft:ink_sac"},
        {"queue_batch", "minecraft:hopper"},
        {"rollback", "minecraft:recovery_compass"},
        {"block.material", "minecraft:skeleton_skull"},
        {"block.base", "minecraft:cobblestone"},
        {"length_blocks", "minecraft:lead"},
        {"cost_levels", "minecraft:experience_bottle"},
        {"max_per_player", "minecraft:player_head"},
        {"min_size", "minecraft:oak_button"},
        {"max_size", "minecraft:grass_block"},
        {"max-locks", "minecraft:tripwire_hook"},
        {"max-claims", "minecraft:golden_shovel"},
        {"max-size", "minecraft:map"},
        {"claim-size", "minecraft:map"},
        {"difficulty", "minecraft:iron_sword"},
        {"game-mode", "minecraft:crafting_table"},
        {"gamemode", "minecraft:crafting_table"},
        {"respawn", "minecraft:red_bed"},
        {"spawn", "minecraft:compass"},
        {"border", "minecraft:iron_bars"},
        {"alias", "minecraft:name_tag"},
        {"price", "minecraft:gold_ingot"},
        {"radius", "minecraft:spyglass"},
        {"lore", "minecraft:book"},
        {".name", "minecraft:name_tag"},
        {"material", "minecraft:bricks"},
        {"config_version", "minecraft:paper"},
        {"privacy", "minecraft:spyglass"},
        {"messages", "minecraft:oak_sign"},
        {"protected_blocks", "minecraft:beacon"},
        {"claims", "minecraft:golden_shovel"},
        {"blocks", "minecraft:grass_block"},
        {"trust", "minecraft:player_head"},
        {"map_markers", "minecraft:filled_map"},
        {"names", "minecraft:name_tag"},
        {"borders", "minecraft:iron_bars"},
        {"locate", "minecraft:compass"},
        {"greetings", "minecraft:poppy"},
        {"block_locks", "minecraft:tripwire_hook"},
        {"delivery", "minecraft:oak_sign"},
        {"theme", "minecraft:painting"},
        {"logs", "minecraft:barrel"},
        {"auto_reload", "minecraft:repeater"},
        {"admin_tiers", "minecraft:command_block"},
        {"nexus", "minecraft:nether_star"},
        {"config_search", "minecraft:spyglass"},
        {"dialog", "minecraft:painting"},
        {"database", "minecraft:barrel"},
        {"storage", "minecraft:chest"},
        {"boot", "minecraft:clock"},
        {"cmd", "minecraft:command_block"},
        {"help", "minecraft:knowledge_book"},
        {"data", "minecraft:ender_chest"},
        {"tiers", "minecraft:lodestone"},
        {"track", "minecraft:writable_book"},
        {"path", "minecraft:leather_boots"},
        {"teleport", "minecraft:ender_pearl"},
        {"block", "minecraft:bricks"},
        {"worlds", "minecraft:grass_block"},
        {"world", "minecraft:grass_block"},
        {"size", "minecraft:map"},
        {"name", "minecraft:name_tag"},
        {"member", "minecraft:player_head"},
        {"player", "minecraft:player_head"},
        {"flag", "minecraft:white_banner"},
        {"grave", "minecraft:skeleton_skull"},
        {"lock", "minecraft:tripwire_hook"},
        {"claim", "minecraft:golden_shovel"},
        {"stone", "minecraft:lodestone"},
        {"tier", "minecraft:lodestone"},
        {"profile", "minecraft:filled_map"},
        {"region", "minecraft:compass"},
        {"combat", "minecraft:iron_sword"},
        {"pvp", "minecraft:diamond_sword"},
        {"enabled", "minecraft:lever"}
    };

    /** Rows of one kind of thing: they share the picture of that kind. */
    private static final String[][] PREFIXES = {
        {"claim_", "minecraft:golden_shovel"},
        {"world_", "minecraft:grass_block"},
        {"assign_", "minecraft:filled_map"},
        {"lock_", "minecraft:tripwire_hook"},
        {"grave_", "minecraft:skeleton_skull"},
        {"stone_", "minecraft:lodestone"},
        {"tier_", "minecraft:lodestone"},
        {"check:", "minecraft:spyglass"},
        {"reset:", "minecraft:lava_bucket"},
        {"tp:", "minecraft:ender_pearl"},
        {"remove_", "minecraft:barrier"}
    };

    private DialogIcons() {
    }

    public static @NotNull String of(@NotNull DialogButton button) {
        if (button.icon() != null) {
            return button.icon();
        }
        String id = button.id();
        String direct = EXACT.get(id);
        if (direct != null) {
            return direct;
        }
        String label = PlainTextComponentSerializer.plainText().serialize(button.label()).trim();
        // Switches show their state.
        if (label.startsWith("\u2714") || label.startsWith("\u25cf") || label.startsWith("\u25c6")) {
            return "minecraft:lime_dye";
        }
        if (label.startsWith("\u2716") || label.startsWith("\u25cb") || label.startsWith("\u25c7")) {
            return "minecraft:gray_dye";
        }
        for (String[] prefix : PREFIXES) {
            if (id.startsWith(prefix[0])) {
                return prefix[1];
            }
        }
        String name = id;
        for (String lead : new String[] {"mod_", "sec_", "field_", "assign_", "world_", "delivery_group_", "delivery_msg_", "result_"}) {
            if (name.startsWith(lead)) {
                name = name.substring(lead.length());
                String named = EXACT.get(name);
                if (named != null) {
                    return named;
                }
                break;
            }
        }
        String lower = name.toLowerCase(Locale.ROOT);
        for (String[] keyword : KEYWORDS) {
            if (lower.contains(keyword[0])) {
                return keyword[1];
            }
        }
        return DialogChrome.isDanger(id) ? "minecraft:barrier" : FALLBACK;
    }
}
