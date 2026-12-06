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

import dev.zellys.guard.text.ConsoleLines;
import dev.zellys.guard.text.Messages;
import dev.zellys.guard.Permissions;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.config.ConfigEntry;
import dev.zellys.guard.common.config.ConfigType;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.config.ConfigFiles;
import dev.zellys.guard.config.RecommendedService;
import dev.zellys.guard.link.NexusLink;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class ConfigEditorDialog {
    private ConfigEditorDialog() {}

    private static final int COLUMNS = 2;
    private static final int SEARCH_WIDTH = 300;
    private static final int QUERY_LENGTH = 64;
    private static final int SLIDER_LIMIT = 1000;

    public static void show(@NotNull ZellysGuard plugin, @NotNull Player player) {
        show(plugin, player, DialogOrigin.NONE, 0);
    }

    public static void show(@NotNull ZellysGuard plugin, @NotNull Player player, @Nullable DialogOrigin backOrigin) {
        show(plugin, player, backOrigin, 0);
    }

    public static void show(@NotNull ZellysGuard plugin, @NotNull Player player, @Nullable DialogOrigin backOrigin, int page) {
        DialogNavigation.forget(player);
        if (NexusLink.shouldSkipAuth(player)) {
            NexusLink.notifyAuthRequired(plugin, player);
            return;
        }
        if (!requireAdmin(plugin, player)) {
            return;
        }
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null) {
            DialogUnavailable.notify(plugin, player);
            return;
        }
        DialogOrigin safeOrigin = backOrigin != null ? backOrigin : DialogOrigin.NONE;

        Translator t = plugin.translator();
        boolean allEnabled = true;
        for (String m : ConfigFiles.MODULES) {
            if (!isToggleableModule(m)) continue;
            File modFile = new File(plugin.getDataFolder(), ConfigFiles.moduleFile(m));
            if (modFile.exists()) {
                if (!YamlConfiguration.loadConfiguration(modFile).getBoolean("enabled", false)) {
                    allEnabled = false;
                    break;
                }
            } else if (plugin.modules() != null && !plugin.modules().isEnabled(m)) {
                allEnabled = false;
                break;
            }
        }

        boolean recent = !ConfigSearch.recent(player.getUniqueId()).isEmpty();
        // The search button and the actions count toward the page, so the hub keeps its footer on screen.
        int fixed = (recent ? 4 : 3) + 1;
        int perPage = DialogChrome.perPage(DialogChrome.pageSize(plugin) - fixed, fixed);
        int totalPages = Math.max(1, (ConfigFiles.MODULES.size() + perPage - 1) / perPage);
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        int from = safePage * perPage;
        int to = Math.min(from + perPage, ConfigFiles.MODULES.size());
        List<String> pageModules = ConfigFiles.MODULES.subList(from, to);

        Component title = Component.text(
            GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_CONFIG)) + " \u00b7 Guard" + (totalPages > 1 ? " (" + (safePage + 1) + "/" + totalPages + ")" : ""),
            GuardDialogStyles.PASTEL_GOLD,
            TextDecoration.BOLD
        );
        List<DialogBodyEntry> body = new ArrayList<>();
        body.add(DialogBodyEntry.text(Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.HUB_CONFIG_TIP)), GuardDialogStyles.SOFT_GRAY)));

        List<DialogButton> actions = new ArrayList<>();
        if (recent) {
            actions.add(new DialogButton(
                "config_recent",
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_SEARCH_RECENT)), GuardDialogStyles.SOFT_BLUE),
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_SEARCH_RECENT_TIP)), GuardDialogStyles.DARK_GRAY),
                p -> showSearch(plugin, p, "", 0, safeOrigin)
            ));
        }

        actions.add(new DialogButton(
            "cat_core",
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_GLOBAL_SETTINGS)), GuardDialogStyles.GOLD_ACCENT),
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_GLOBAL_SETTINGS_TIP)), GuardDialogStyles.DARK_GRAY),
            p -> {
                DialogNavigation.cameFrom(p, "module:core", () -> show(plugin, p, safeOrigin));
                showModule(plugin, p, "core", safeOrigin);
            }
        ));

        final boolean targetAllState = !allEnabled;
        String toggleLabel = allEnabled
            ? GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_TOGGLE_ALL_DISABLE))
            : GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_TOGGLE_ALL_ENABLE));
        actions.add(confirmed(plugin, p0 -> show(plugin, p0, safeOrigin, safePage), new DialogButton(
            "toggle_all",
            Component.text(
                toggleLabel,
                allEnabled ? GuardDialogStyles.PASTEL_CORAL : GuardDialogStyles.PASTEL_MINT
            ),
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_TOGGLE_ALL_TIP)), GuardDialogStyles.DARK_GRAY),
            p -> {
                if (!requireAdmin(plugin, p)) {
                    return;
                }
                for (String m : ConfigFiles.MODULES) {
                    if (!isToggleableModule(m)) continue;
                    File modFile = new File(plugin.getDataFolder(), ConfigFiles.moduleFile(m));
                    if (modFile.exists()) {
                        try {
                            YamlConfiguration cfg = YamlConfiguration.loadConfiguration(modFile);
                            cfg.set("enabled", targetAllState);
                            cfg.save(modFile);
                        } catch (IOException e) {
                            plugin.getLogger().log(java.util.logging.Level.WARNING, "Failed to toggle module " + m, e);
                        }
                    }
                }
                plugin.reloadAll();
                show(plugin, p, safeOrigin, safePage);
            }
        )));

        actions.add(confirmed(plugin, p0 -> show(plugin, p0, safeOrigin, safePage), new DialogButton(
            "apply_recommended",
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_APPLY_RECOMMENDED)), GuardDialogStyles.PASTEL_MINT),
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_APPLY_RECOMMENDED_TIP)), GuardDialogStyles.DARK_GRAY),
            p -> {
                if (!requireAdmin(plugin, p)) {
                    return;
                }
                RecommendedService.apply(plugin, "all", true);
                Messages.send(p, t, TranslationKey.CMD_RECOMMENDED_APPLIED, "all");
                plugin.reloadAll();
                show(plugin, p, safeOrigin, safePage);
            }
        )));

        for (String modId : pageModules) {
            boolean enabled = false;
            boolean toggleable = isToggleableModule(modId);
            File modFile = new File(plugin.getDataFolder(), ConfigFiles.moduleFile(modId));
            if (modFile.exists()) {
                enabled = YamlConfiguration.loadConfiguration(modFile).getBoolean("enabled", false);
            } else if (plugin.modules() != null) {
                enabled = plugin.modules().isEnabled(modId);
            }
            final String m = modId;
            String friendlyName = t.getModuleTitle(modId);
            String tipText = t.getModuleDescription(modId);

            boolean cb = plugin.guardConfig() != null && plugin.guardConfig().colorblindDefault();
            Component btnLabel = toggleable
                ? GuardDialogStyles.toggleButtonLabel(friendlyName, enabled, cb)
                : Component.text(friendlyName, GuardDialogStyles.GOLD_ACCENT);
            actions.add(new DialogButton(
                "mod_" + modId,
                btnLabel,
                Component.text(tipText, GuardDialogStyles.DARK_GRAY),
                p -> {
                    DialogNavigation.cameFrom(p, "module:" + m, () -> show(plugin, p, safeOrigin, safePage));
                    showModule(plugin, p, m, safeOrigin);
                }
            ));
        }

        if (totalPages > 1) {
            actions.addAll(DialogChrome.paginationRow(plugin, safePage, totalPages,
                p -> show(plugin, p, safeOrigin, safePage - 1),
                p -> show(plugin, p, safeOrigin, safePage + 1)));
        }

        DialogButton exit = DialogNavigation.backButton(plugin, safeOrigin, null);
        if (safePage > 0) {
            // Past the first page, Back returns to the previous page.
            exit = DialogNavigation.backButton(plugin, DialogOrigin.CONFIG, p -> show(plugin, p, safeOrigin, safePage - 1));
        }

        DialogChrome.Group[] moduleGroups = dev.zellys.guard.common.boot.ModuleGroups.ALL.stream()
            .map(g -> new DialogChrome.Group(g.title(), g.ids().stream().map(id -> "mod_" + id).collect(java.util.stream.Collectors.toSet())))
            .toArray(DialogChrome.Group[]::new);
        showSearchBox(plugin, player, bridge, title, body, "", DialogChrome.grouped(actions, t, moduleGroups), exit, safeOrigin);
        refreshWhenChanged(player, () -> show(plugin, player, safeOrigin, safePage));
    }

    /** An open mod screen redraws itself when settings change elsewhere; vanilla cannot tell whether it is open. */
    private static void refreshWhenChanged(Player player, Runnable redraw) {
        dev.zellys.guard.dialog.impl.ModDialogBridge.liveRefresh(player.getUniqueId(), redraw);
    }

    private static void showSearchBox(ZellysGuard plugin, Player player, DialogBridge bridge, Component title,
            List<DialogBodyEntry> body, String query, List<DialogButton> actions, DialogButton exit, DialogOrigin origin) {
        Translator t = plugin.translator();
        DialogTextField field = new DialogTextField("config_search",
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_SEARCH_FIELD)), NamedTextColor.WHITE),
            query, QUERY_LENGTH, SEARCH_WIDTH, GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_SEARCH_BUTTON)));
        Map<String, YamlConfiguration> loaded = new HashMap<>();
        List<LiveResult> live = new ArrayList<>();
        if (bridge instanceof dev.zellys.guard.dialog.impl.ModDialogBridge) {
            for (ConfigSearch.Option option : options(plugin, loaded)) {
                live.add(new LiveResult(resultButton(plugin, loaded, option, p -> showSearch(plugin, p, "", 0, origin)),
                    ConfigSearch.haystack(option)));
            }
        }
        bridge.showLiveSearch(player, title, body, field, actions, live,
            new LiveSearchOptions(minChars(plugin), searchPageSize(plugin),
                GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_SEARCH_EMPTY))),
            exit, COLUMNS, typed -> showSearch(plugin, player, typed, 0, origin));
    }

    private static int minChars(ZellysGuard plugin) {
        return Math.max(1, DialogWidth.setting(plugin, "config_search.min_chars", 2));
    }

    private static int searchPageSize(ZellysGuard plugin) {
        return Math.max(2, Math.min(48, DialogWidth.setting(plugin, "config_search.page_size", 12)));
    }

    /** Every editable setting of config.yml and the module files, in menu order. */
    public static @NotNull List<ConfigSearch.Option> options(@NotNull ZellysGuard plugin,
            @NotNull Map<String, YamlConfiguration> loaded) {
        List<ConfigSearch.Option> all = new ArrayList<>();
        List<String> modules = new ArrayList<>();
        modules.add("core");
        modules.addAll(ConfigFiles.MODULES);
        for (String module : modules) {
            for (String key : editableKeys(loaded.computeIfAbsent(module, m -> load(plugin, m)))) {
                all.add(new ConfigSearch.Option(module, key));
            }
        }
        return all;
    }

    /** Console form of {@code /zg config search}: "module.key" and its current value. */
    public static @NotNull List<Map.Entry<String, String>> searchValues(@NotNull ZellysGuard plugin, @NotNull String query) {
        Map<String, YamlConfiguration> loaded = new HashMap<>();
        return ConfigSearch.filter(options(plugin, loaded), query).stream()
            .map(o -> Map.entry(o.id(), secret(o.key()) ? HIDDEN : String.valueOf(loaded.get(o.module()).get(o.key()))))
            .toList();
    }

    public static void showSearch(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull String query, int page,
            @Nullable DialogOrigin backOrigin) {
        if (NexusLink.shouldSkipAuth(player)) {
            NexusLink.notifyAuthRequired(plugin, player);
            return;
        }
        if (!requireAdmin(plugin, player)) {
            return;
        }
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null) {
            DialogUnavailable.notify(plugin, player);
            return;
        }
        DialogOrigin origin = backOrigin != null ? backOrigin : DialogOrigin.NONE;
        Translator t = plugin.translator();
        String typed = query.trim();
        Map<String, YamlConfiguration> loaded = new HashMap<>();
        List<ConfigSearch.Option> all = options(plugin, loaded);
        List<ConfigSearch.Option> found;
        List<DialogBodyEntry> body = new ArrayList<>();
        if (typed.isEmpty()) {
            found = ConfigSearch.recent(player.getUniqueId()).stream().filter(all::contains).toList();
            body.add(line(t.get(found.isEmpty() ? TranslationKey.DIALOG_SEARCH_NO_RECENT : TranslationKey.DIALOG_SEARCH_RECENT)));
            body.add(line(t.get(TranslationKey.DIALOG_SEARCH_HINT)));
        } else if (typed.length() < minChars(plugin)) {
            found = List.of();
            body.add(line(t.get(TranslationKey.DIALOG_SEARCH_SHORT, minChars(plugin))));
        } else {
            found = ConfigSearch.filter(all, typed);
            body.add(line(found.isEmpty() ? t.get(TranslationKey.DIALOG_SEARCH_EMPTY)
                : t.get(TranslationKey.DIALOG_SEARCH_COUNT, found.size(), typed)));
        }
        int perPage = DialogChrome.perPage(searchPageSize(plugin), 1);
        int totalPages = Math.max(1, (found.size() + perPage - 1) / perPage);
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        if (totalPages > 1) {
            body.add(line(t.get(TranslationKey.DIALOG_PAGE, safePage + 1, totalPages)));
        }
        List<DialogButton> actions = new ArrayList<>();
        Consumer<Player> again = p -> showSearch(plugin, p, typed, safePage, origin);
        for (ConfigSearch.Option option : found.subList(safePage * perPage, Math.min(found.size(), (safePage + 1) * perPage))) {
            actions.add(resultButton(plugin, loaded, option, again));
        }
        if (totalPages > 1) {
            actions.addAll(DialogChrome.paginationRow(plugin, safePage, totalPages,
                p -> showSearch(plugin, p, typed, safePage - 1, origin),
                p -> showSearch(plugin, p, typed, safePage + 1, origin)));
        }
        Component title = Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_SEARCH_TITLE)),
            GuardDialogStyles.PASTEL_GOLD, TextDecoration.BOLD);
        DialogButton exit = DialogNavigation.backButton(plugin, DialogOrigin.CONFIG, p -> show(plugin, p, origin));
        if (safePage > 0) {
            // Past the first page, Back returns to the previous page.
            exit = DialogNavigation.backButton(plugin, DialogOrigin.CONFIG, p -> showSearch(plugin, p, typed, safePage - 1, origin));
        }
        showSearchBox(plugin, player, bridge, title, body, typed, actions, exit, origin);
        refreshWhenChanged(player, () -> again.accept(player));
    }

    private static DialogBodyEntry line(String text) {
        return DialogBodyEntry.text(Component.text(GuardDialogStyles.stripColor(text), GuardDialogStyles.SOFT_GRAY));
    }

    /** One search result: the setting's own button; its tooltip also names the module. */
    private static DialogButton resultButton(ZellysGuard plugin, Map<String, YamlConfiguration> loaded,
            ConfigSearch.Option option, Consumer<Player> again) {
        Translator t = plugin.translator();
        String module = option.module();
        String moduleName = "core".equals(module)
            ? t.get(TranslationKey.DIALOG_GLOBAL_SETTINGS) : t.getModuleTitle(module);
        DialogButton plain = optionButton(plugin, t, module, option.key(), loaded.get(module),
            schemaEntries(plugin, module).get(option.key()), again);
        Component tip = Component.text(GuardDialogStyles.stripColor(moduleName), GuardDialogStyles.GOLD_ACCENT)
            .appendNewline().append(plain.tooltip());
        return new DialogButton("result_" + option.id(), plain.label(), tip, plain.onClick());
    }

    public static void showModule(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull String module, @Nullable DialogOrigin backOrigin) {
        showModule(plugin, player, module, backOrigin, 0);
    }

    public static void showModule(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull String module, @Nullable DialogOrigin backOrigin, int page) {
        showModule(plugin, player, module, backOrigin, null, page);
    }

    public static void showModule(@NotNull ZellysGuard plugin, @NotNull Player player, @NotNull String module, @Nullable DialogOrigin backOrigin, @Nullable String section, int page) {
        if (NexusLink.shouldSkipAuth(player)) {
            NexusLink.notifyAuthRequired(plugin, player);
            return;
        }
        if (!requireAdmin(plugin, player)) {
            return;
        }
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null) {
            DialogUnavailable.notify(plugin, player);
            return;
        }
        DialogOrigin safeOrigin = backOrigin != null ? backOrigin : DialogOrigin.NONE;
        boolean core = "core".equalsIgnoreCase(module);

        Translator t = plugin.translator();
        String moduleTitle = core
            ? GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_GLOBAL_SETTINGS))
            : GuardDialogStyles.stripColor(t.getModuleTitle(module));

        String id = core ? "core" : module;
        YamlConfiguration yaml = load(plugin, id);
        List<String> keys = editableKeys(yaml);
        Map<String, ConfigEntry> schemaEntries = schemaEntries(plugin, id);

        // Group by first path segment so large modules open on a section list like BlockProt Reloaded.
        Map<String, List<String>> sections = new java.util.LinkedHashMap<>();
        for (String k : keys) {
            int dot = k.indexOf('.');
            sections.computeIfAbsent(dot < 0 ? "" : k.substring(0, dot), s -> new ArrayList<>()).add(k);
        }
        int wanted = DialogChrome.pageSize(plugin);
        boolean sectioned = sections.size() > 1 && keys.size() > wanted;
        String activeSection = sectioned ? section : null;
        boolean pickSection = sectioned && activeSection == null;
        List<String> shown = activeSection != null ? sections.getOrDefault(activeSection, List.of()) : keys;

        // Apply recommended and, for modules, "What is this?" and toggle all sit on every page outside a section.
        int bulk = activeSection != null ? 0 : core ? 1 : keys.stream().anyMatch(yaml::isBoolean) ? 3 : 2;
        List<Boolean> inForm = pickSection ? List.of() : shown.stream()
            .map(k -> formField(yaml, k, "", schemaEntries.get(k)) != null).toList();
        List<ModulePage> pages = pickSection ? List.of(new ModulePage(0, 0, false)) : modulePages(inForm, wanted, bulk);
        int totalPages = pages.size();
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        ModulePage current = pages.get(safePage);
        List<String> pageKeys = shown.subList(current.from(), current.to());

        String titleText = moduleTitle;
        if (activeSection != null) {
            titleText += " > " + (activeSection.isEmpty() ? GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_SECTION_GENERAL)) : sectionName(t, activeSection));
        }
        if (totalPages > 1) {
            titleText += " (" + (safePage + 1) + "/" + totalPages + ")";
        }
        Component title = Component.text(titleText + " \u00b7 Guard", GuardDialogStyles.PASTEL_GOLD, TextDecoration.BOLD);

        List<DialogBodyEntry> body = new ArrayList<>();
        body.add(DialogBodyEntry.text(Component.text(
            pickSection ? GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_SECTIONS_HINT))
                : core ? GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_GLOBAL_SETTINGS_TIP))
                : t.getModuleDescription(module),
            GuardDialogStyles.SOFT_GRAY
        )));
        body.add(DialogChrome.breadcrumb(t, TranslationKey.HUB_CONFIG));

        final String sec = activeSection;
        final int pg = safePage;
        List<DialogButton> actions = new ArrayList<>();

        // Bulk actions come first, before the individual options (no filler buttons by design).
        if (activeSection == null) {
            actions.add(sectionLabel(GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_SECTION_ACTIONS)), "actions"));
            String scope = core ? "core" : module;
            if (!core) {
                actions.add(new DialogButton(
                    "module_help",
                    Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_MODULE_HELP)), GuardDialogStyles.SOFT_BLUE),
                    Component.text(t.getModuleDescription(module), GuardDialogStyles.DARK_GRAY),
                    p -> showModuleHelp(plugin, p, module, back -> showModule(plugin, back, module, safeOrigin, sec, pg))
                ));
            }
            actions.add(confirmed(plugin, p0 -> showModule(plugin, p0, module, safeOrigin, sec, pg), new DialogButton(
                "apply_recommended_module",
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_APPLY_RECOMMENDED)), GuardDialogStyles.PASTEL_MINT),
                Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_APPLY_RECOMMENDED_TIP)), GuardDialogStyles.DARK_GRAY),
                p -> {
                    if (!requireAdmin(plugin, p)) {
                        return;
                    }
                    RecommendedService.apply(plugin, scope, true);
                    Messages.send(p, t, TranslationKey.CMD_RECOMMENDED_APPLIED, scope);
                    plugin.reloadAll();
                    showModule(plugin, p, module, safeOrigin, sec, pg);
                }
            )));
            List<String> moduleBools = keys.stream().filter(yaml::isBoolean).toList();
            if (!core && !moduleBools.isEmpty()) {
                boolean allOn = moduleBools.stream().allMatch(yaml::getBoolean);
                actions.add(confirmed(plugin, p0 -> showModule(plugin, p0, module, safeOrigin, sec, pg), new DialogButton(
                    "toggle_module_bools",
                    Component.text(
                        GuardDialogStyles.stripColor(t.get(allOn ? TranslationKey.DIALOG_TOGGLE_ALL_DISABLE : TranslationKey.DIALOG_TOGGLE_ALL_ENABLE)),
                        allOn ? GuardDialogStyles.PASTEL_CORAL : GuardDialogStyles.PASTEL_MINT
                    ),
                    Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_TOGGLE_ALL_TIP)), GuardDialogStyles.DARK_GRAY),
                    p -> {
                        if (!requireAdmin(plugin, p)) {
                            return;
                        }
                        Map<String, Object> changes = new LinkedHashMap<>();
                        for (String k : moduleBools) {
                            changes.put(k, !allOn);
                        }
                        apply(plugin, p, id, changes);
                        showModule(plugin, p, module, safeOrigin, sec, pg);
                    }
                )));
            }
        }

        if (pickSection) {
            actions.add(sectionLabel(GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_SECTION_OPTIONS)), "options"));
            for (Map.Entry<String, List<String>> e : sections.entrySet()) {
                String secKey = e.getKey();
                String secName = secKey.isEmpty() ? GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_SECTION_GENERAL)) : sectionName(t, secKey);
                actions.add(new DialogButton(
                    "sec_" + secKey,
                    Component.text(secName, GuardDialogStyles.GOLD_ACCENT)
                        .append(Component.text(" (" + e.getValue().size() + ")", GuardDialogStyles.DARK_GRAY)),
                    Component.text(String.format(GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_SECTION_COUNT)), e.getValue().size()), GuardDialogStyles.DARK_GRAY),
                    p -> showModule(plugin, p, module, safeOrigin, secKey, 0)
                ));
            }
        } else {
            actions.add(sectionLabel(GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_SECTION_OPTIONS)), "options"));
            Consumer<Player> again = p -> showModule(plugin, p, module, safeOrigin, sec, pg);
            for (String key : pageKeys) {
                actions.add(optionButton(plugin, t, id, key, yaml, schemaEntries.get(key), again));
            }
            if (current.form()) {
                List<String> formKeys = pageKeys.stream()
                    .filter(k -> formField(yaml, k, "", schemaEntries.get(k)) != null).toList();
                actions.add(new DialogButton(
                    "form_edit",
                    Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_FORM_EDIT)), GuardDialogStyles.PASTEL_MINT),
                    Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_FORM_EDIT_TIP)), GuardDialogStyles.DARK_GRAY),
                    p -> showForm(plugin, p, id, formKeys, title, again)
                ));
            }
        }
        if (totalPages > 1) {
            actions.addAll(DialogChrome.paginationRow(plugin, safePage, totalPages,
                p -> showModule(plugin, p, module, safeOrigin, sec, pg - 1),
                p -> showModule(plugin, p, module, safeOrigin, sec, pg + 1)));
        }

        DialogButton back = activeSection != null
            ? DialogNavigation.backButton(plugin, DialogOrigin.CONFIG, p -> showModule(plugin, p, module, safeOrigin, null, 0))
            : DialogNavigation.backButton(plugin, DialogOrigin.CONFIG,
                DialogNavigation.returning("module:" + module, p -> show(plugin, p, safeOrigin)));
        if (pg > 0) {
            // Past the first page, Back returns to the previous page.
            back = DialogNavigation.backButton(plugin, DialogOrigin.CONFIG, p -> showModule(plugin, p, module, safeOrigin, sec, pg - 1));
        }

        bridge.showMultiAction(player, title, body, actions, back, COLUMNS);
        refreshWhenChanged(player, () -> showModule(plugin, player, module, safeOrigin, sec, pg));
    }

    private static void showModuleHelp(ZellysGuard plugin, Player player, String module, Consumer<Player> back) {
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null) {
            DialogUnavailable.notify(plugin, player);
            return;
        }
        Translator t = plugin.translator();
        List<DialogBodyEntry> body = new ArrayList<>();
        for (String text : moduleHelp(t, module)) {
            body.add(line(text));
        }
        bridge.showMultiAction(player, Component.text(t.getModuleTitle(module), GuardDialogStyles.PASTEL_GOLD, TextDecoration.BOLD),
            body, List.of(),
            DialogNavigation.backButton(plugin, DialogOrigin.CONFIG, back::accept), 1);
    }

    public static List<String> moduleHelp(Translator t, String module) {
        return List.of(
            t.getModuleDescription(module),
            t.raw("module." + module + ".what"),
            t.get(TranslationKey.CMD_USAGE, t.raw("module." + module + ".usage")),
            t.raw("help.example_label").replace("%s", t.raw("module." + module + ".example")));
    }

    record ModulePage(int from, int to, boolean form) {
    }

    /** Splits the settings so every page but the last fills its rows, counting the form button where it shows. */
    static List<ModulePage> modulePages(List<Boolean> inForm, int wanted, int bulk) {
        List<ModulePage> pages = new ArrayList<>();
        int from = 0;
        do {
            int to = Math.min(inForm.size(), from + DialogChrome.perPage(wanted, bulk + 1));
            boolean form = inForm.subList(from, to).stream().filter(Boolean::booleanValue).count() > 1;
            if (!form) {
                to = Math.min(inForm.size(), from + DialogChrome.perPage(wanted, bulk));
            }
            pages.add(new ModulePage(from, to, form));
            from = to;
        } while (from < inForm.size());
        return pages;
    }

    /** The module's file as it is on disk now, with the shipped defaults behind it. */
    public static YamlConfiguration load(ZellysGuard plugin, String module) {
        String relativePath = path(module);
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(ensureFile(plugin, relativePath));
        try (InputStream stream = plugin.getResource(relativePath)) {
            if (stream != null) {
                try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                    yaml.setDefaults(YamlConfiguration.loadConfiguration(reader));
                }
            }
        } catch (IOException | RuntimeException e) {
            if (plugin.getLogger() != null) {
                plugin.getLogger().log(java.util.logging.Level.FINE, "No embedded defaults for " + relativePath, e);
            }
        }
        return yaml;
    }

    private static String path(String module) {
        return "core".equalsIgnoreCase(module) ? "config.yml" : ConfigFiles.moduleFile(module);
    }

    public static List<String> editableKeys(YamlConfiguration yaml) {
        return yaml.getKeys(true).stream()
            .filter(k -> !yaml.isConfigurationSection(k))
            .filter(k -> !"config-version".equals(k) && !"config_version".equals(k))
            .toList();
    }

    public static Map<String, ConfigEntry> schemaEntries(ZellysGuard plugin, String module) {
        Map<String, ConfigEntry> entries = new HashMap<>();
        if (plugin.schema() != null) {
            for (ConfigEntry entry : plugin.schema().forFile(path(module))) {
                entries.put(entry.path(), entry);
            }
        }
        return entries;
    }

    /** Writes the changes over the file as it is now, applies them to the running server and remembers them. */
    private static void apply(ZellysGuard plugin, Player player, String module, Map<String, Object> changes) {
        if (changes.isEmpty() || !requireAdmin(plugin, player)) {
            return;
        }
        int remembered = DialogWidth.setting(plugin, "config_search.recent_size", 6);
        changes.keySet().forEach(key ->
            ConfigSearch.remember(player.getUniqueId(), new ConfigSearch.Option(module, key), remembered));
        write(plugin, module, changes);
    }

    public static void write(ZellysGuard plugin, String module, Map<String, Object> changes) {
        YamlConfiguration yaml = load(plugin, module);
        changes.forEach(yaml::set);
        saveYaml(plugin, yaml, ensureFile(plugin, path(module)));
    }

    /** The form input of a switch, a choice or a small whole number; null for settings with their own editor. */
    static @Nullable DialogFormField formField(YamlConfiguration yaml, String key, String label, @Nullable ConfigEntry schema) {
        Component name = Component.text(label, NamedTextColor.WHITE);
        String input = key.replaceAll("[^a-zA-Z0-9_]", "_");
        if (schema != null && schema.type() == ConfigType.ENUM && schema.options().contains(yaml.getString(key))) {
            return new DialogFormField.Dropdown(input, name, schema.options().stream()
                .map(choice -> new DialogFormField.Option(choice, Component.text(choice))).toList(), yaml.getString(key));
        }
        if (yaml.isBoolean(key)) {
            return new DialogFormField.Toggle(input, name, yaml.getBoolean(key));
        }
        if (yaml.isInt(key) && Math.abs((long) yaml.getInt(key)) <= SLIDER_LIMIT) {
            int now = yaml.getInt(key);
            int fallback = yaml.getDefaults() != null ? yaml.getDefaults().getInt(key, now) : now;
            int min = Math.min(0, Math.min(now, fallback));
            int max = Math.max(100, 2 * Math.max(Math.abs(now), Math.abs(fallback)));
            if (schema != null && (schema.min() != 0 || schema.max() != 0)) {
                min = (int) Math.min(schema.min(), now);
                max = (int) Math.max(Math.min(schema.max(), SLIDER_LIMIT), now);
            }
            return new DialogFormField.Slider(input, name, min, max, 1, now);
        }
        return null;
    }

    private static void showForm(ZellysGuard plugin, Player player, String module, List<String> keys, Component title,
            Consumer<Player> back) {
        if (!requireAdmin(plugin, player)) {
            return;
        }
        DialogBridge bridge = DialogBridgeFactory.getBridge(plugin, player);
        if (bridge == null) {
            DialogUnavailable.notify(plugin, player);
            return;
        }
        Translator t = plugin.translator();
        YamlConfiguration yaml = load(plugin, module);
        Map<String, ConfigEntry> schema = schemaEntries(plugin, module);
        Map<String, DialogFormField> fields = new LinkedHashMap<>();
        for (String key : keys) {
            DialogFormField field = formField(yaml, key, optionLabel(t, module, key), schema.get(key));
            if (field != null) {
                fields.put(key, field);
            }
        }
        bridge.showForm(player, title, List.of(line(t.get(TranslationKey.DIALOG_FORM_BODY))), List.copyOf(fields.values()),
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_SAVE)), GuardDialogStyles.PASTEL_MINT),
            values -> {
                Map<String, Object> changes = new LinkedHashMap<>();
                fields.forEach((key, field) -> {
                    Object now = switch (field) {
                        case DialogFormField.Toggle toggle -> values.toggle(toggle.key());
                        case DialogFormField.Slider slider -> Math.round(values.number(slider.key()));
                        case DialogFormField.Dropdown dropdown -> values.choice(dropdown.key());
                        case DialogFormField.Text text -> values.text(text.key());
                    };
                    Object before = switch (field) {
                        case DialogFormField.Toggle toggle -> toggle.initial();
                        case DialogFormField.Slider slider -> Math.round(slider.initial());
                        case DialogFormField.Dropdown dropdown -> dropdown.initialId();
                        case DialogFormField.Text text -> text.initial();
                    };
                    if (!java.util.Objects.equals(now, before)) {
                        changes.put(key, now);
                    }
                });
                apply(plugin, player, module, changes);
                back.accept(player);
            },
            DialogNavigation.backButton(plugin, DialogOrigin.CONFIG, back::accept));
    }

    /** Rendered preview of a value: MiniMessage tags are applied, colour names and hex codes show in that colour. */
    static Component previewValue(String raw) {
        String v = raw.trim();
        net.kyori.adventure.text.format.TextColor colour = null;
        if (v.matches("#?[0-9A-Fa-f]{6}")) {
            colour = net.kyori.adventure.text.format.TextColor.fromHexString(v.startsWith("#") ? v : "#" + v);
        } else {
            colour = net.kyori.adventure.text.format.NamedTextColor.NAMES.value(v.toLowerCase(java.util.Locale.ROOT));
        }
        if (colour != null) {
            return Component.text(v, colour);
        }
        if (v.contains("<") && v.contains(">")) {
            try {
                return net.kyori.adventure.text.minimessage.MiniMessage.miniMessage().deserialize(v);
            } catch (RuntimeException e) {
                // falls through to the plain text below
            }
        }
        return Component.text(raw, GuardDialogStyles.textColor());
    }

    private static DialogButton sectionLabel(String text, String id) {
        return new DialogButton("section_" + id, Component.text(text, GuardDialogStyles.GOLD_ACCENT), Component.empty(), p -> {});
    }

    public static final List<String> LANGUAGES = List.of("en", "es");

    private static final String HIDDEN = "\u2022\u2022\u2022\u2022";

    /** Values never shown: buttons, tooltips, input boxes and console search print dots. */
    public static boolean secret(String key) {
        return key.endsWith("password");
    }

    /** One button per config key: translated label, coloured value, tooltip with description and unit, never the raw path. */
    private static DialogButton optionButton(ZellysGuard plugin, Translator t, String module, String key,
                                             YamlConfiguration yaml, @Nullable ConfigEntry schema, Consumer<Player> again) {
        String label = optionLabel(t, module, key);
        boolean cb = plugin.guardConfig() != null && plugin.guardConfig().colorblindDefault();
        Component tip = optionTooltip(t, module, key, yaml, schema);
        java.util.function.BiConsumer<Player, Object> save = (p, val) -> {
            apply(plugin, p, module, Map.of(key, val));
            again.accept(p);
        };
        boolean isList = yaml.isList(key);
        ConfigType type = schema != null ? schema.type()
            : yaml.isBoolean(key) ? ConfigType.BOOLEAN
            : yaml.isInt(key) ? ConfigType.INT
            : yaml.isDouble(key) ? ConfigType.DOUBLE
            : ConfigType.STRING;
        double min = schema != null ? schema.min() : 0;
        double max = schema != null ? schema.max() : 0;
        Object def = schema != null ? schema.def() : null;
        if (type == ConfigType.BOOLEAN) {
            boolean cur = yaml.getBoolean(key, def instanceof Boolean b && b);
            return new DialogButton(key, GuardDialogStyles.toggleButtonLabel(label, cur, cb), tip, p -> save.accept(p, !cur));
        }
        Component name = Component.text(label + ": ", NamedTextColor.WHITE);
        if (type == ConfigType.INT) {
            int cur = yaml.getInt(key, def instanceof Number n ? n.intValue() : 0);
            return new DialogButton(key, name.append(Component.text(String.valueOf(cur), GuardDialogStyles.numberColor())), tip, p ->
                ConfigValueDialog.openInt(plugin, p, key, label, cur, (int) min, (int) max, v -> save.accept(p, v), () -> again.accept(p)));
        }
        if (type == ConfigType.DOUBLE) {
            double cur = yaml.getDouble(key, def instanceof Number n ? n.doubleValue() : 0.0);
            return new DialogButton(key, name.append(Component.text(String.valueOf(cur), GuardDialogStyles.numberColor())), tip, p ->
                ConfigValueDialog.openDouble(plugin, p, key, label, cur, min, max, v -> save.accept(p, v), () -> again.accept(p)));
        }
        String cur = isList ? String.join(", ", yaml.getStringList(key))
            : yaml.getString(key, def == null ? "" : String.valueOf(def));
        boolean hidden = secret(key);
        Component shown = cur.isBlank()
            ? Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_EMPTY_VALUE)), GuardDialogStyles.DARK_GRAY)
            : hidden ? Component.text(HIDDEN, GuardDialogStyles.textColor()) : previewValue(cur);
        Component full = name.append(shown);
        if (!DialogWidth.fits(full, DialogWidth.maxRow(plugin))) {
            // A long value is never cut: the button says what it holds and the tooltip shows it whole.
            String summary = isList ? t.get(TranslationKey.DIALOG_VALUE_ENTRIES, yaml.getStringList(key).size())
                : t.get(TranslationKey.DIALOG_VALUE_LONG);
            full = name.append(Component.text(GuardDialogStyles.stripColor(summary), GuardDialogStyles.textColor()));
            if (!hidden) {
                tip = Component.text(cur, GuardDialogStyles.textColor()).appendNewline().append(tip);
            }
        }
        if (key.equals("language") || key.equals("language_file")) {
            return new DialogButton(key, full, tip, p -> ConfigValueDialog.openChoice(plugin, p, key, label, cur,
                LanguageMenuDialog.available(plugin), v -> save.accept(p, v), () -> again.accept(p)));
        }
        if (type == ConfigType.ENUM && schema != null) {
            return new DialogButton(key, full, tip, p ->
                ConfigValueDialog.openChoice(plugin, p, key, label, cur, schema.options(), v -> save.accept(p, v), () -> again.accept(p)));
        }
        String initial = hidden ? "" : cur;
        return new DialogButton(key, full, tip, p ->
            ConfigValueDialog.openText(plugin, p, key, label, initial, input -> null,
                v -> {
                    // A hidden value opens an empty box: saving it empty keeps the stored one.
                    if (hidden && v.isEmpty()) {
                        again.accept(p);
                    } else {
                        save.accept(p, isList ? parseList(v) : v);
                    }
                }, () -> again.accept(p)));
    }

    /** Translated label (config_keys.path.label) or the last path segment in title case. */
    static String sectionName(Translator t, String secKey) {
        String lang = t.raw("config_sections." + secKey);
        if (lang != null && !lang.isBlank() && !lang.equals(t.raw("config_keys.__missing__"))) {
            return GuardDialogStyles.stripColor(lang);
        }
        return formatKeyTitle(secKey);
    }

    /** The setting's name; settings of a world profile or stone tier start with its name. */
    static String optionLabel(Translator t, String module, String key) {
        String found = phrase(t, module, key, ".label");
        String label = found != null ? found : formatKeyTitle(key.substring(key.lastIndexOf('.') + 1));
        String owner = ConfigSearch.owner(key);
        return owner != null ? owner + ": " + label : label;
    }

    private static @Nullable String phrase(Translator t, String module, String key, String part) {
        for (String prefix : ConfigSearch.words(module, key)) {
            String text = t.raw(prefix + part);
            if (text != null && !text.isBlank() && !text.equals(t.raw("config_keys.__missing__"))) {
                return GuardDialogStyles.stripColor(text);
            }
        }
        return null;
    }

    private static Component optionTooltip(Translator t, String module, String key, YamlConfiguration yaml, @Nullable ConfigEntry schema) {
        List<Component> lines = new ArrayList<>();
        String desc = phrase(t, module, key, ".description");
        if (desc == null) {
            desc = "";
            if (yaml.getDefaults() instanceof YamlConfiguration defaults) {
                for (String c : defaults.getComments(key)) {
                    if (c == null || c.isBlank() || c.trim().startsWith("Type:") || c.trim().startsWith("Route:")) {
                        continue;
                    }
                    desc = desc.isEmpty() ? c.trim() : desc + " " + c.trim();
                }
            }
        }
        if (!desc.isBlank()) {
            lines.add(Component.text(GuardDialogStyles.stripColor(desc), GuardDialogStyles.SOFT_GRAY));
        }
        String leaf = key.substring(key.lastIndexOf('.') + 1);
        for (String unit : UNITS) {
            if (leaf.endsWith("_" + unit) || leaf.endsWith("-" + unit)) {
                lines.add(Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.valueOf("DIALOG_UNIT_" + unit.toUpperCase(java.util.Locale.ROOT)))), GuardDialogStyles.GOLD_ACCENT));
                break;
            }
        }
        if (schema != null && (schema.min() != 0 || schema.max() != 0)
            && (schema.type() == ConfigType.INT || schema.type() == ConfigType.DOUBLE)) {
            lines.add(Component.text(String.format(GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_VALUE_RANGE)),
                trimNumber(schema.min()), trimNumber(schema.max())), GuardDialogStyles.DARK_GRAY));
        }
        lines.add(Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_CLICK_TO_EDIT)), GuardDialogStyles.DARK_GRAY));
        return Component.join(net.kyori.adventure.text.JoinConfiguration.newlines(), lines);
    }

    private static final List<String> UNITS = List.of("seconds", "minutes", "hours", "days", "ticks", "blocks", "ms", "percent");

    private static String trimNumber(double d) {
        return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
    }

    /** Bulk changes ask first: the same button, but the click opens a yes/no screen. */
    static DialogButton confirmed(ZellysGuard plugin, java.util.function.Consumer<Player> onCancel, DialogButton action) {
        Translator t = plugin.translator();
        return new DialogButton(action.id(), action.label(), action.tooltip(), p -> {
            if (!requireAdmin(plugin, p)) {
                return;
            }
            DialogNavigation.confirm(
            plugin, p, Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_CONFIRM_TITLE)), GuardDialogStyles.PASTEL_GOLD, TextDecoration.BOLD),
            t.get(TranslationKey.DIALOG_CONFIRM_BULK), action.onClick(), onCancel::accept);
        });
    }

    private static boolean isToggleableModule(String module) {
        return !"database".equalsIgnoreCase(module) && !"worlds".equalsIgnoreCase(module) && !"core".equalsIgnoreCase(module);
    }

    private static List<String> parseList(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return List.of();
        }
        String[] parts = raw.split(",");
        List<String> list = new ArrayList<>();
        for (String part : parts) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                list.add(trimmed);
            }
        }
        return list;
    }

    private static File ensureFile(ZellysGuard plugin, String relativePath) {
        File file = new File(plugin.getDataFolder(), relativePath);
        if (!file.exists()) {
            File parent = file.getParentFile();
            if (parent != null) {
                dev.zellys.guard.storage.Dirs.ensure(parent);
            }
            if (plugin.getResource(relativePath) != null) {
                plugin.saveResource(relativePath, false);
            } else {
                try {
                    file.createNewFile();
                } catch (IOException e) {
            plugin.getLogger().log(java.util.logging.Level.FINE, "No embedded defaults for " + relativePath, e);
        }
            }
        }
        return file;
    }

    private static boolean requireAdmin(ZellysGuard plugin, Player player) {
        if (NexusLink.shouldSkipAuth(player)) {
            NexusLink.notifyAuthRequired(plugin, player);
            return false;
        }
        if (Permissions.ADMIN.has(player, plugin)) {
            return true;
        }
        Messages.send(player, plugin.translator(), TranslationKey.CMD_NO_PERMISSION);
        return false;
    }

    private static void saveYaml(ZellysGuard plugin, YamlConfiguration yaml, File file) {
        try {
            yaml.save(file);
            plugin.reloadAll();
        } catch (IOException e) {
            plugin.getLogger().warning(ConsoleLines.of(plugin, TranslationKey.CONSOLE_SAVE_FAILED, file.getName(), e.getMessage()));
        }
    }

    public static String formatKeyTitle(String key) {
        if (key == null || key.isEmpty()) return "";
        String[] parts = key.split("\\.");
        StringBuilder sb = new StringBuilder();
        for (int p = 0; p < parts.length; p++) {
            if (p > 0) sb.append(" > ");
            String[] words = parts[p].replace('-', '_').split("_");
            for (int w = 0; w < words.length; w++) {
                if (words[w].isEmpty()) continue;
                if (w > 0) sb.append(" ");
                sb.append(Character.toUpperCase(words[w].charAt(0)));
                if (words[w].length() > 1) {
                    sb.append(words[w].substring(1).toLowerCase(java.util.Locale.ROOT));
                }
            }
        }
        return sb.toString();
    }
}
