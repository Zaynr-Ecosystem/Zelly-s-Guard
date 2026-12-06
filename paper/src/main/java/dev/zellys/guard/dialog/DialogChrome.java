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

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class DialogChrome {
    public static final String HOME_ID = "nav_home";
    private static final String SEPARATOR = " > ";

    private DialogChrome() {}

    public static @NotNull DialogBodyEntry breadcrumb(@NotNull Translator t, @NotNull TranslationKey... path) {
        StringBuilder line = new StringBuilder(GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_HOME)));
        for (TranslationKey key : path) {
            line.append(SEPARATOR).append(GuardDialogStyles.stripColor(t.get(key)));
        }
        return DialogBodyEntry.text(Component.text(line.toString(), GuardDialogStyles.DARK_GRAY));
    }


    private static final java.util.Set<String> DANGER_WORDS = java.util.Set.of(
        "delete", "abandon", "purge", "remove", "clear", "disband", "reset", "unclaim", "wipe");

    private static final java.util.Set<String> DANGER_IDS = java.util.Set.of("player_data");

    /** True for buttons that destroy or discard data; they go last and render as danger. */
    public static boolean isDanger(@NotNull String id) {
        String lower = id.toLowerCase(java.util.Locale.ROOT);
        if (lower.startsWith("section_") || lower.equals("reset_defaults")) {
            return false;
        }
        if (DANGER_IDS.contains(lower)) {
            return true;
        }
        for (String word : DANGER_WORDS) {
            if (lower.contains(word)) {
                return !lower.endsWith("_disabled");
            }
        }
        return false;
    }

    public static final java.util.Set<String> BULK_IDS = java.util.Set.of(
        "config_recent", "form_edit", "apply_recommended", "apply_recommended_module", "toggle_all", "toggle_module_bools",
        "cat_core", "worlds_toggle", "worlds_reload", "give_all", "delivery_all_chat", "delivery_recommended");

    /** Inactive grid filler: keeps the footer on its own row in vanilla dialogs. */
    public static final String SPACER_ID = "spacer";
    /** The section title of the bulk actions: it stays above them. */
    static final String BULK_HEADING_ID = "section_actions";
    /** The section title of the destructive actions: it stays above them, in the danger colour. */
    static final String DANGER_HEADING_ID = "section_danger";

    /** A section header: a title the mod draws across the grid; vanilla dialogs drop it. */
    public static @NotNull DialogButton section(@NotNull Translator t, @NotNull TranslationKey title) {
        return new DialogButton("section_" + title.name().toLowerCase(java.util.Locale.ROOT),
            Component.text(GuardDialogStyles.stripColor(t.get(title)), GuardDialogStyles.GOLD_ACCENT), Component.empty(), p -> { });
    }

    /** One titled group of a screen: the ids of the buttons that belong under its header. */
    public record Group(@NotNull TranslationKey title, @NotNull java.util.Set<String> ids) {
        public static @NotNull Group of(@NotNull TranslationKey title, @NotNull String... ids) {
            return new Group(title, java.util.Set.copyOf(java.util.Arrays.asList(ids)));
        }

        /** An id matches exactly, or by prefix when the listed id ends with {@code *}. */
        boolean matches(@NotNull String id) {
            if (ids.contains(id)) {
                return true;
            }
            for (String listed : ids) {
                if (listed.endsWith("*") && id.startsWith(listed.substring(0, listed.length() - 1))) {
                    return true;
                }
            }
            return false;
        }
    }

    /**
     * Sorts a screen's buttons into titled groups, in the order given: each group has its header, a button that
     * names no group joins the last one, a group with no visible button gets no header, and destructive buttons go
     * last under a danger header. Bulk actions, settings and page navigation keep the place {@link #arrange} gives them.
     */
    public static @NotNull List<DialogButton> grouped(@NotNull List<DialogButton> actions, @NotNull Translator t, @NotNull Group... groups) {
        List<List<DialogButton>> members = new ArrayList<>();
        for (int i = 0; i < groups.length; i++) {
            members.add(new ArrayList<>());
        }
        List<DialogButton> rest = new ArrayList<>();
        List<DialogButton> bulk = new ArrayList<>();
        boolean danger = false;
        DialogButton settings = null;
        for (DialogButton b : actions) {
            String id = b.id();
            if (isSection(id)) {
                continue;
            }
            if ("module_settings".equals(id)) {
                settings = b;
                continue;
            }
            if (BULK_IDS.contains(id)) {
                bulk.add(b);
                continue;
            }
            if (isNav(id) || isInactive(id)) {
                rest.add(b);
                continue;
            }
            if (isDanger(id)) {
                danger = true;
                rest.add(b);
                continue;
            }
            int home = groups.length - 1;
            for (int i = 0; i < groups.length; i++) {
                if (groups[i].matches(id)) {
                    home = i;
                    break;
                }
            }
            members.get(home).add(b);
        }
        // The module settings button joins the Setup group when the screen has one, so the header is not repeated.
        boolean settingsPlaced = false;
        if (settings != null) {
            for (int i = 0; i < groups.length; i++) {
                if (groups[i].title() == TranslationKey.DIALOG_SECTION_SETUP) {
                    members.get(i).add(settings);
                    settingsPlaced = true;
                    break;
                }
            }
        }
        List<DialogButton> out = new ArrayList<>(bulk);
        for (int i = 0; i < groups.length; i++) {
            if (!members.get(i).isEmpty()) {
                out.add(section(t, groups[i].title()));
                out.addAll(members.get(i));
            }
        }
        if (settings != null && !settingsPlaced) {
            out.add(section(t, TranslationKey.DIALOG_SECTION_SETUP));
            out.add(settings);
        }
        out.addAll(rest);
        if (danger) {
            out.add(dangerSection(t));
        }
        return out;
    }

    /** The header of the destructive group. */
    public static @NotNull DialogButton dangerSection(@NotNull Translator t) {
        return new DialogButton(DANGER_HEADING_ID,
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_SECTION_DANGER)), GuardDialogStyles.PASTEL_CORAL),
            Component.empty(), p -> { });
    }

    /** Prev/Next placeholders and spacers: rendered grey, with no action. */
    public static boolean isInactive(@NotNull String id) {
        return SPACER_ID.equals(id) || id.equals("prev_disabled") || id.equals("next_disabled");
    }

    public static boolean isSection(@NotNull String id) {
        return id.startsWith("section_");
    }

    public static boolean isNav(@NotNull String id) {
        return HOME_ID.equals(id) || id.equals("prev") || id.equals("next") || id.equals("prev_disabled") || id.equals("next_disabled");
    }

    /**
     * The one screen layout: header is the body; then bulk actions, the items
     * (section markers keep their place), module settings, destructive actions, and the
     * footer Prev, Next, Home last. Every bridge (vanilla, Bedrock, mod) starts from this order.
     */
    public static @NotNull List<DialogButton> arrange(@NotNull List<DialogButton> actions) {
        List<DialogButton> bulk = new ArrayList<>();
        List<DialogButton> normal = new ArrayList<>();
        List<DialogButton> settings = new ArrayList<>();
        List<DialogButton> danger = new ArrayList<>();
        DialogButton prev = null;
        DialogButton next = null;
        DialogButton home = null;
        DialogButton bulkHeading = null;
        DialogButton dangerHeading = null;
        for (DialogButton b : actions) {
            String id = b.id();
            if (id.startsWith("prev")) {
                prev = b;
            } else if (id.startsWith("next")) {
                next = b;
            } else if (HOME_ID.equals(id)) {
                home = b;
            } else if (BULK_HEADING_ID.equals(id)) {
                bulkHeading = b;
            } else if (DANGER_HEADING_ID.equals(id)) {
                dangerHeading = b;
            } else if (BULK_IDS.contains(id)) {
                bulk.add(b);
            } else if (isDanger(id)) {
                danger.add(b);
            } else if ("module_settings".equals(id)) {
                settings.add(b);
            } else {
                normal.add(b);
            }
        }
        List<DialogButton> out = new ArrayList<>();
        if (bulkHeading != null && !bulk.isEmpty()) out.add(bulkHeading);
        out.addAll(bulk);
        out.addAll(normal);
        out.addAll(settings);
        if (dangerHeading != null && !danger.isEmpty()) out.add(dangerHeading);
        out.addAll(danger);
        dropEmptySections(out);
        if (prev != null) out.add(prev);
        if (next != null) out.add(next);
        if (home != null) out.add(home);
        return out;
    }

    /** A header with no button under it (filtered out by permission or module state) is removed. */
    private static void dropEmptySections(List<DialogButton> list) {
        for (int i = list.size() - 1; i >= 0; i--) {
            if (!isSection(list.get(i).id())) {
                continue;
            }
            boolean last = i == list.size() - 1;
            if (last || isSection(list.get(i + 1).id())) {
                list.remove(i);
            }
        }
    }

    public static boolean isPageNav(@NotNull String id) {
        return id.startsWith("prev") || id.startsWith("next");
    }

    /** Columns of a paged vanilla screen: the BPR model, Prev | Home | Next in one fixed row. */
    public static final int PAGED_COLUMNS = 3;

    /** Vanilla multi-action grid plus its out-of-grid bottom button and the column count to use. */
    public record VanillaLayout(@NotNull List<DialogButton> grid, @Nullable DialogButton bottom, int columns) {
    }

    private static DialogButton filler() {
        return new DialogButton(SPACER_ID, net.kyori.adventure.text.Component.empty(), null, null);
    }

    /**
     * Items per page for a paged screen that also shows {@code fixed} other buttons: at least {@code wanted}, and
     * enough to complete the last row, so only the last page may end short.
     */
    public static int fullRows(int wanted, int fixed) {
        return wanted + Math.floorMod(-(fixed + wanted), PAGED_COLUMNS);
    }

    /** A screen without pages and with this many buttons or fewer is a single column. */
    private static final int SINGLE_COLUMN_BUTTONS = 3;

    /** The actions without greyed Prev/Next placeholders when the screen has no other page. */
    public static @NotNull List<DialogButton> withoutIdlePaging(@NotNull List<DialogButton> actions) {
        boolean paged = actions.stream().anyMatch(b -> b.id().equals("prev") || b.id().equals("next"));
        return paged ? actions : actions.stream().filter(b -> !isPageNav(b.id())).toList();
    }

    public static @NotNull VanillaLayout vanillaLayout(@NotNull List<DialogButton> actions, @Nullable DialogButton exit, int columns) {
        return vanillaLayout(actions, exit, columns, null, false);
    }

    /**
     * Vanilla dialogs cannot draw headings between buttons, so section markers are dropped.
     * Without pages: one block of one column (few buttons) or two, and the exit (Back or Close) at the bottom.
     * Paged: 3 columns and one last row Prev | exit | Next (greyed when there is no page).
     * Blank buttons only complete the row above the footer, so that it stays a row.
     * {@code lead} is an extra first button, such as Search.
     */
    public static @NotNull VanillaLayout vanillaLayout(@NotNull List<DialogButton> actions, @Nullable DialogButton exit,
            int columns, @Nullable DialogButton lead) {
        return vanillaLayout(actions, exit, columns, lead, false);
    }

    /** {@code fixedSize}: the requested columns are kept however few buttons there are, so every screen has the same shape. */
    public static @NotNull VanillaLayout vanillaLayout(@NotNull List<DialogButton> actions, @Nullable DialogButton exit,
            int columns, @Nullable DialogButton lead, boolean fixedSize) {
        List<DialogButton> grid = new ArrayList<>();
        if (lead != null) {
            grid.add(lead);
        }
        DialogButton prev = null;
        DialogButton next = null;
        for (DialogButton b : arrange(withoutIdlePaging(actions))) {
            String id = b.id();
            if (id.startsWith("prev")) {
                prev = b;
            } else if (id.startsWith("next")) {
                next = b;
            } else if (!isSection(id)) {
                grid.add(b);
            }
        }
        if (prev == null && next == null) {
            // Footer rule (owner 2026-12-02): the exit is Back on a screen opened from another screen, Close on a top-level one.
            int fitted = !fixedSize && grid.size() <= SINGLE_COLUMN_BUTTONS ? 1 : Math.max(1, Math.min(2, columns));
            return new VanillaLayout(grid, exit, fitted);
        }
        while (grid.size() % PAGED_COLUMNS != 0) {
            grid.add(filler());
        }
        grid.add(prev != null ? prev : filler());
        grid.add(exit != null ? exit : filler());
        grid.add(next != null ? next : filler());
        return new VanillaLayout(grid, null, PAGED_COLUMNS);
    }

    /** Items per list page before rounding up to full rows ({@code dialog.page_size}). */
    public static int pageSize(@NotNull ZellysGuard plugin) {
        return Math.max(2, Math.min(48, DialogWidth.setting(plugin, "dialog.page_size", 12)));
    }

    /** Items per page so that, with {@code fixed} buttons on every page, each full page ends on a complete row. */
    public static int perPage(int wanted, int fixed) {
        int items = Math.max(1, wanted);
        while ((items + fixed) % PAGED_COLUMNS != 0) {
            items++;
        }
        return items;
    }

    /** Fixed navigation row: Prev (greyed on the first page) and Next (greyed on the last). */
    public static @NotNull List<DialogButton> paginationRow(@NotNull ZellysGuard plugin, int page, int totalPages,
                                                            @NotNull DialogButton.DialogClickHandler onPrev,
                                                            @NotNull DialogButton.DialogClickHandler onNext) {
        Translator t = plugin.translator();
        boolean hasPrev = page > 0;
        boolean hasNext = page < totalPages - 1;
        DialogButton prev = pageButton("prev", t.get(TranslationKey.DIALOG_PREVIOUS), hasPrev, page, totalPages,
            hasPrev ? page : 0, onPrev, t);
        return List.of(
            prev,
            pageButton("next", t.get(TranslationKey.DIALOG_NEXT), hasNext, page, totalPages, page + 2, onNext, t)
        );
    }

    private static DialogButton pageButton(String id, String label, boolean active, int page, int total, int target,
                                           DialogButton.DialogClickHandler handler, Translator t) {
        Component text = Component.text(GuardDialogStyles.stripColor(label), active ? GuardDialogStyles.SOFT_BLUE : GuardDialogStyles.DARK_GRAY);
        Component tip = active
            ? Component.text(String.format(GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_PAGE)), target, total), GuardDialogStyles.DARK_GRAY)
            : Component.text(String.format(GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_PAGE)), page + 1, total), GuardDialogStyles.DARK_GRAY);
        return new DialogButton(active ? id : id + "_disabled", text, tip, active ? handler : p -> {});
    }

    public static @NotNull DialogButton settingsButton(@NotNull ZellysGuard plugin, @NotNull String module, @NotNull DialogOrigin origin,
                                                       @NotNull Runnable reopen) {
        Translator t = plugin.translator();
        return new DialogButton(
            "module_settings",
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_MODULE_SETTINGS)), GuardDialogStyles.GOLD_ACCENT),
            Component.text(GuardDialogStyles.stripColor(t.get(TranslationKey.DIALOG_MODULE_SETTINGS_TIP)), GuardDialogStyles.DARK_GRAY),
            p -> {
                DialogNavigation.cameFrom(p, "module:" + module, reopen);
                ConfigEditorDialog.showModule(plugin, p, module, origin);
            }
        );
    }
}
