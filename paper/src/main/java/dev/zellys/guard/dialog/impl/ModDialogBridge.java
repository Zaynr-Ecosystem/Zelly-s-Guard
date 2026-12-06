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
package dev.zellys.guard.dialog.impl;

import com.google.gson.Gson;
import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.dialog.DialogActionGuard;
import dev.zellys.guard.dialog.DialogBodyEntry;
import dev.zellys.guard.dialog.DialogBridge;
import dev.zellys.guard.dialog.DialogButton;
import dev.zellys.guard.dialog.DialogChrome;
import dev.zellys.guard.dialog.DialogFormAction;
import dev.zellys.guard.dialog.DialogFormField;
import dev.zellys.guard.dialog.DialogFormValues;
import dev.zellys.guard.dialog.DialogIcons;
import dev.zellys.guard.dialog.LiveResult;
import dev.zellys.guard.dialog.LiveSearchOptions;
import dev.zellys.guard.dialog.DialogSelect;
import dev.zellys.guard.dialog.DialogTextField;
import dev.zellys.guard.dialog.DialogUnavailable;
import dev.zellys.guard.link.NexusLink;
import dev.zellys.guard.thread.ThreadRouter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class ModDialogBridge implements DialogBridge {
    private static final Gson GSON = new Gson();
    private static final int COLUMNS = 9;
    private static final int MAX_ITEMS = 54;
    /** Largest menu the mod accepts, below the plugin message limit. */
    static final int MAX_PAYLOAD = 260_000;
    private static final Map<UUID, Refresh> REFRESH = new ConcurrentHashMap<>();
    private static final String MENU_PREFIX = "gd-";
    private static final String EXIT_ACTION = "__exit";
    private static final String SUBMIT_INPUT_ACTION = "submit_input";
    private static final String SUBMIT_FORM_ACTION = "submit_form";
    static String roleFor(DialogButton button) {
        String id = button.id();
        if (id.startsWith("prev")) {
            return "prev";
        }
        if (id.startsWith("next")) {
            return "next";
        }
        if (DialogChrome.HOME_ID.equals(id)) {
            return "home";
        }
        if (id.startsWith("section_")) {
            return "section";
        }
        if (DialogChrome.BULK_IDS.contains(id)) {
            return "bulk";
        }
        return DialogChrome.isDanger(id) ? "danger" : "";
    }
    private static final Map<UUID, Pending> PENDING = new ConcurrentHashMap<>();
    private static final Map<UUID, String> ACTIVE_MENUS = new ConcurrentHashMap<>();
    private static final AtomicLong MENU_IDS = new AtomicLong();

    private final ZellysGuard plugin;
    private final @Nullable DialogBridge delegate;
    private final PayloadSender payloadSender;

    @FunctionalInterface
    public interface PayloadSender {
        void send(@NotNull Player player, @NotNull String payloadType, @NotNull String jsonData);
    }

    public ModDialogBridge(@NotNull ZellysGuard plugin, @Nullable DialogBridge delegate) {
        this(plugin, delegate, NexusLink::openModDialog);
    }

    public ModDialogBridge(
        @NotNull ZellysGuard plugin,
        @Nullable DialogBridge delegate,
        @NotNull PayloadSender payloadSender
    ) {
        this.plugin = plugin;
        this.delegate = delegate;
        this.payloadSender = payloadSender;
    }

    public static void onAction(@NotNull ZellysGuard plugin, @NotNull Player player, @Nullable String data) {
        if (data == null) {
            return;
        }
        Map<?, ?> map;
        try {
            map = GSON.fromJson(data, Map.class);
        } catch (RuntimeException e) {
            return;
        }
        if (map == null || !(map.get("menuId") instanceof String menuId) || !(map.get("actionId") instanceof String actionId)) {
            return;
        }
        Pending pending = PENDING.get(player.getUniqueId());
        if (pending == null || !pending.menuId().equals(menuId)) {
            return;
        }
        PENDING.remove(player.getUniqueId(), pending);

        if (SUBMIT_INPUT_ACTION.equals(actionId) && pending.onInput() != null) {
            String value = extractInputValue(map);
            ThreadRouter.owner(plugin, player, () -> {
                if (player.isOnline()) {
                    pending.onInput().accept(value);
                }
            });
            return;
        }

        if (SUBMIT_FORM_ACTION.equals(actionId) && pending.onForm() != null && pending.fields() != null) {
            DialogFormValues submitted = formValues(pending.fields(), map.get("values") instanceof Map<?, ?> m ? m : Map.of());
            ThreadRouter.owner(plugin, player, () -> {
                if (player.isOnline()) {
                    pending.onForm().accept(submitted);
                }
            });
            return;
        }

        DialogFormAction formAction = pending.formActions().get(actionId);
        if (formAction != null) {
            Map<String, String> values = new LinkedHashMap<>();
            Map<?, ?> raw = map.get("values") instanceof Map<?, ?> m ? m : Map.of();
            for (DialogSelect select : pending.selects()) {
                Object value = raw.get(select.key());
                values.put(select.key(), select.valid(value == null ? null : String.valueOf(value)));
            }
            DialogActionGuard.dispatchGuarded(plugin, player, "form:" + formAction.id(), null, () -> {
                if (player.isOnline()) {
                    formAction.onSubmit().handle(player, values);
                }
            });
            return;
        }
        DialogButton button = EXIT_ACTION.equals(actionId) ? pending.exit() : pending.actions().get(actionId);
        if (button == null || button.onClick() == null) {
            ACTIVE_MENUS.remove(player.getUniqueId(), menuId);
            ThreadRouter.owner(plugin, player, () -> {
                if (player.isOnline()) {
                    pending.sender().send(player, "close", "{}");
                }
            });
            return;
        }
        DialogActionGuard.dispatchGuarded(plugin, player, button.id(), null, () -> {
            if (player.isOnline()) {
                button.onClick().handle(player);
            }
        });
    }

    /** Values the mod sent, checked like the Paper path: sliders are clamped, an unknown dropdown id falls back to the initial one. */
    static DialogFormValues formValues(List<DialogFormField> fields, Map<?, ?> raw) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (DialogFormField field : fields) {
            Object sent = raw.get(field.key());
            String value = sent == null ? null : String.valueOf(sent);
            Object checked = switch (field) {
                case DialogFormField.Text text -> value == null ? text.initial()
                    : value.length() > text.maxLength() ? value.substring(0, text.maxLength()) : value;
                case DialogFormField.Toggle toggle -> value == null ? toggle.initial() : "true".equalsIgnoreCase(value);
                case DialogFormField.Slider slider -> {
                    float number;
                    try {
                        number = value == null ? slider.initial() : Float.parseFloat(value);
                    } catch (NumberFormatException e) {
                        number = slider.initial();
                    }
                    yield Float.isFinite(number) ? slider.clampValue(number) : slider.initial();
                }
                case DialogFormField.Dropdown dropdown -> value != null && dropdown.hasOption(value) ? value : dropdown.initialId();
            };
            out.put(field.key(), checked);
        }
        return DialogFormValues.of(out);
    }

    /** The {@code fields} property of a mod form: one JSON object per field, in the protocol the mod renders. */
    static List<Map<String, Object>> fieldModel(List<DialogFormField> fields) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (DialogFormField field : fields) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("key", field.key());
            m.put("label", text(field.label()));
            switch (field) {
                case DialogFormField.Text text -> {
                    m.put("type", "text");
                    m.put("initial", text.initial());
                    m.put("maxLength", text.maxLength());
                }
                case DialogFormField.Toggle toggle -> {
                    m.put("type", "toggle");
                    m.put("initial", String.valueOf(toggle.initial()));
                }
                case DialogFormField.Slider slider -> {
                    m.put("type", "slider");
                    m.put("min", slider.min());
                    m.put("max", slider.max());
                    m.put("step", slider.step());
                    m.put("initial", slider.initial());
                }
                case DialogFormField.Dropdown dropdown -> {
                    m.put("type", "dropdown");
                    m.put("initial", dropdown.initialId());
                    List<Map<String, Object>> options = new ArrayList<>();
                    for (DialogFormField.Option option : dropdown.options()) {
                        options.add(Map.of("id", option.id(), "label", text(option.label())));
                    }
                    m.put("options", options);
                }
            }
            out.add(m);
        }
        return out;
    }

    public static void onClose(@NotNull UUID playerId) {
        PENDING.remove(playerId);
        ACTIVE_MENUS.remove(playerId);
        REFRESH.remove(playerId);
    }

    public static void clearAll() {
        PENDING.clear();
        ACTIVE_MENUS.clear();
        REFRESH.clear();
    }

    /** Remembers how to draw the open mod screen again, so it shows new settings as soon as they change. */
    public static void liveRefresh(@NotNull UUID player, @NotNull Runnable redraw) {
        Pending pending = PENDING.get(player);
        if (pending != null) {
            REFRESH.put(player, new Refresh(pending, redraw));
        }
    }

    /** Redraws, on each player's thread, every mod screen still showing what {@link #liveRefresh} registered. */
    public static void refreshOpen(@NotNull ZellysGuard plugin) {
        for (Map.Entry<UUID, Refresh> entry : List.copyOf(REFRESH.entrySet())) {
            Player player = org.bukkit.Bukkit.getPlayer(entry.getKey());
            if (REFRESH.remove(entry.getKey(), entry.getValue()) && player != null) {
                ThreadRouter.owner(plugin, player, () -> {
                    if (PENDING.get(entry.getKey()) == entry.getValue().shown()) {
                        entry.getValue().redraw().run();
                    }
                });
            }
        }
    }

    private record Refresh(Pending shown, Runnable redraw) {
    }

    @Override
    public void closeDialog(@NotNull Player player) {
        onClose(player.getUniqueId());
        payloadSender.send(player, "close", "{}");
    }

    @Override
    public void showNotice(
        @NotNull Player player,
        @NotNull Component title,
        @NotNull List<Component> body,
        @Nullable DialogButton ok
    ) {
        List<DialogButton> actions = new ArrayList<>();
        if (ok != null) {
            actions.add(ok);
        }
        send(player, title, plain(body), actions, null, Map.of(), null);
    }

    @Override
    public void showConfirmation(
        @NotNull Player player,
        @NotNull Component title,
        @NotNull List<Component> body,
        @NotNull DialogButton yes,
        @NotNull DialogButton no
    ) {
        send(player, title, plain(body), List.of(yes, no), null, Map.of(), null);
    }

    @Override
    public void showMultiAction(
        @NotNull Player player,
        @NotNull Component title,
        @NotNull List<Component> body,
        @NotNull List<DialogButton> actions
    ) {
        send(player, title, plain(body), actions, null, Map.of(), null);
    }

    @Override
    public void showMultiAction(
        @NotNull Player player,
        @NotNull Component title,
        @NotNull List<DialogBodyEntry> body,
        @NotNull List<DialogButton> actions,
        @Nullable DialogButton exit,
        int columns
    ) {
        send(player, title, bodyLines(body), actions, exit, Map.of(), null);
    }

    @Override
    public void showValueInput(
        @NotNull Player player,
        @NotNull Component title,
        @NotNull List<DialogBodyEntry> body,
        @NotNull DialogTextField field,
        @NotNull Consumer<String> onSubmit,
        @Nullable DialogButton back
    ) {
        if (shouldUseDelegate(player)) {
            if (delegate == null) {
                DialogUnavailable.notify(plugin, player);
                return;
            }
            onClose(player.getUniqueId());
            delegate.showValueInput(player, title, body, field, onSubmit, back);
            return;
        }
        send(player, title, bodyLines(body), List.of(), back, inputProperties(field), onSubmit);
    }

    @Override
    public void showForm(
        @NotNull Player player,
        @NotNull Component title,
        @NotNull List<DialogBodyEntry> body,
        @NotNull List<DialogFormField> fields,
        @NotNull Component submitLabel,
        @NotNull Consumer<DialogFormValues> onSubmit,
        @Nullable DialogButton back
    ) {
        if (shouldUseDelegate(player)) {
            if (delegate == null) {
                DialogUnavailable.notify(plugin, player);
                return;
            }
            onClose(player.getUniqueId());
            delegate.showForm(player, title, body, fields, submitLabel, onSubmit, back);
            return;
        }
        Map<String, String> properties = new LinkedHashMap<>();
        properties.put("fields", GSON.toJson(fieldModel(fields)));
        properties.put("inputConfirmLabel", text(submitLabel));
        send(player, title, bodyLines(body), List.of(), back, properties, null);
        PENDING.computeIfPresent(player.getUniqueId(), (id, p) -> new Pending(p.menuId(), p.actions(), p.exit(), null, p.sender(),
            Map.of(), List.of(), List.copyOf(fields), onSubmit));
    }

    @Override
    public void showLiveSearch(
        @NotNull Player player,
        @NotNull Component title,
        @NotNull List<DialogBodyEntry> body,
        @NotNull DialogTextField field,
        @NotNull List<DialogButton> actions,
        @NotNull List<LiveResult> results,
        @NotNull LiveSearchOptions options,
        @Nullable DialogButton exit,
        int columns,
        @NotNull Consumer<String> onSearch
    ) {
        if (shouldUseDelegate(player)) {
            showSearchDialog(player, title, body, field, actions, exit, columns, onSearch);
            return;
        }
        Map<String, String> properties = inputProperties(field);
        properties.put("liveSearch", "true");
        properties.put("liveMinChars", String.valueOf(options.minChars()));
        properties.put("livePageSize", String.valueOf(options.pageSize()));
        properties.put("liveEmpty", options.emptyText());
        send(player, title, bodyLines(body), actions, results, exit, properties, onSearch);
    }

    @Override
    public void showSearchDialog(
        @NotNull Player player,
        @NotNull Component title,
        @NotNull List<DialogBodyEntry> body,
        @NotNull DialogTextField field,
        @NotNull List<DialogButton> actions,
        @Nullable DialogButton exit,
        int columns,
        @NotNull Consumer<String> onSearch
    ) {
        if (shouldUseDelegate(player)) {
            if (delegate == null) {
                DialogUnavailable.notify(plugin, player);
                return;
            }
            onClose(player.getUniqueId());
            delegate.showSearchDialog(player, title, body, field, actions, exit, columns, onSearch);
            return;
        }
        send(player, title, bodyLines(body), actions, exit, inputProperties(field), onSearch);
    }

    private boolean shouldUseDelegate(Player player) {
        return NexusLink.api() != null && !NexusLink.prefersModMenus(player);
    }

    private void send(
        Player player,
        Component title,
        List<String> body,
        List<DialogButton> buttons,
        @Nullable DialogButton exit,
        Map<String, String> properties,
        @Nullable Consumer<String> onInput
    ) {
        send(player, title, body, buttons, List.of(), exit, properties, onInput);
    }

    private void send(
        Player player,
        Component title,
        List<String> body,
        List<DialogButton> buttons,
        List<LiveResult> results,
        @Nullable DialogButton exit,
        Map<String, String> properties,
        @Nullable Consumer<String> onInput
    ) {
        String existingMenuId = ACTIVE_MENUS.get(player.getUniqueId());
        String menuId;
        String payloadType;
        if (existingMenuId != null) {
            menuId = existingMenuId;
            payloadType = "update";
        } else {
            menuId = MENU_PREFIX + MENU_IDS.incrementAndGet();
            ACTIVE_MENUS.put(player.getUniqueId(), menuId);
            payloadType = "open";
        }

        Map<String, DialogButton> actions = new LinkedHashMap<>();
        List<Map<String, Object>> items = new ArrayList<>();
        int slot = 0;
        for (DialogButton button : DialogChrome.arrange(DialogChrome.withoutIdlePaging(buttons))) {
            if (slot >= MAX_ITEMS) {
                break;
            }
            String actionId = "a" + slot;
            actions.put(actionId, button);
            items.add(item(button, slot, actionId));
            slot++;
        }
        // Hidden results the mod filters while the player types.
        List<Map<String, Object>> live = new ArrayList<>();
        int hidden = slot;
        for (LiveResult result : results) {
            String actionId = "a" + hidden;
            actions.put(actionId, result.button());
            Map<String, Object> item = item(result.button(), hidden, actionId);
            item.remove("label");
            item.remove("tooltip");
            item.put("properties", Map.of("live", result.haystack()));
            live.add(item);
            hidden++;
        }
        items.addAll(live);
        int rows = Math.max(1, Math.min(6, (slot + COLUMNS - 1) / COLUMNS));
        Map<String, Object> model = new LinkedHashMap<>();
        model.put("menuId", menuId);
        model.put("title", text(title));
        model.put("body", body);
        model.put("rows", rows);
        model.put("items", items);
        model.put("backActionId", EXIT_ACTION);
        if (plugin.translator() != null) {
            model.put("vanillaLabel", plugin.translator().get(dev.zellys.guard.common.translation.TranslationKey.DIALOG_VANILLA_MENU));
        }
        if (exit != null) {
            model.put("backLabel", text(exit.label()));
            model.put("backTooltip", exit.tooltip() == null ? "" : text(exit.tooltip()));
        }
        if (properties != null && !properties.isEmpty()) {
            model.put("properties", properties);
        }
        PENDING.put(player.getUniqueId(), new Pending(menuId, actions, exit, onInput, payloadSender, Map.of(), List.of(), null, null));
        String json = GSON.toJson(model);
        if (json.length() > MAX_PAYLOAD && !live.isEmpty()) {
            // Too many settings to explain each one: first without explanations, then search on submit only.
            live.forEach(item -> item.remove("lore"));
            json = GSON.toJson(model);
            if (json.length() > MAX_PAYLOAD) {
                items.removeAll(live);
                Map<String, String> plain = new LinkedHashMap<>(properties);
                plain.keySet().removeIf(key -> key.startsWith("live"));
                model.put("properties", plain);
                json = GSON.toJson(model);
            }
        }
        payloadSender.send(player, payloadType, json);
    }

    private static Map<String, Object> item(DialogButton button, int slot, String actionId) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("slot", slot);
        item.put("id", DialogIcons.of(button));
        String role = roleFor(button);
        Map<String, String> itemProps = new LinkedHashMap<>();
        if (!role.isEmpty()) {
            itemProps.put("role", role);
        }
        if (button.id().endsWith("_disabled")) {
            itemProps.put("disabled", "true");
        }
        if (!itemProps.isEmpty()) {
            item.put("properties", itemProps);
        }
        // Section-sign colours survive in the mod's literal text, so state and value colours are kept.
        String styled = net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection()
                .serialize(button.label());
        item.put("title", text(button.label()));
        item.put("label", styled);
        item.put("tooltip", button.tooltip() == null ? "" : text(button.tooltip()));
        item.put("lore", button.tooltip() == null ? List.of() : List.of(text(button.tooltip())));
        item.put("count", 1);
        item.put("actionId", actionId);
        return item;
    }

    private static String extractInputValue(Map<?, ?> map) {
        if (map.get("values") instanceof Map<?, ?> rawValues) {
            Object value = rawValues.get("value");
            if (value != null) {
                return String.valueOf(value);
            }
        }
        return "";
    }

    private static Map<String, String> inputProperties(DialogTextField field) {
        Map<String, String> properties = new LinkedHashMap<>();
        properties.put("inputKey", field.key());
        properties.put("inputLabel", text(field.label()));
        properties.put("inputInitialValue", field.initialValue());
        properties.put("inputConfirmLabel", field.confirmLabel());
        properties.put("inputMaxLength", String.valueOf(field.maxLength()));
        if (field.lines() > 1) {
            properties.put("inputLines", String.valueOf(field.lines()));
        }
        return properties;
    }

    private static List<String> bodyLines(List<DialogBodyEntry> body) {
        List<String> lines = new ArrayList<>();
        for (DialogBodyEntry entry : body) {
            if (entry.text() != null) {
                lines.add(bodyText(entry.text()));
            }
        }
        return lines;
    }

    /**
     * Text that only uses the sixteen named colours keeps its colours and bold as section codes, so on and off stay
     * distinct in the mod. Pastel hex colours would be rounded to the wrong named colour, so those lines stay plain.
     */
    private static String bodyText(Component component) {
        boolean named = true;
        for (Component part : component.iterable(net.kyori.adventure.text.ComponentIteratorType.DEPTH_FIRST)) {
            net.kyori.adventure.text.format.TextColor color = part.style().color();
            if (color != null && !(color instanceof net.kyori.adventure.text.format.NamedTextColor)) {
                named = false;
            }
        }
        return named ? net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().serialize(component) : text(component);
    }

    private static List<String> plain(List<Component> components) {
        List<String> lines = new ArrayList<>();
        for (Component component : components) {
            lines.add(text(component));
        }
        return lines;
    }

    private static String text(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    private record Pending(
        String menuId,
        Map<String, DialogButton> actions,
        @Nullable DialogButton exit,
        @Nullable Consumer<String> onInput,
        PayloadSender sender,
        Map<String, DialogFormAction> formActions,
        List<DialogSelect> selects,
        @Nullable List<DialogFormField> fields,
        @Nullable Consumer<DialogFormValues> onForm
    ) {
    }

    @Override
    public void showSelectForm(
        @NotNull Player player,
        @NotNull Component title,
        @NotNull List<DialogBodyEntry> body,
        @NotNull List<DialogSelect> selects,
        @NotNull List<DialogFormAction> actions,
        @Nullable DialogButton back
    ) {
        if (shouldUseDelegate(player)) {
            if (delegate == null) {
                DialogUnavailable.notify(plugin, player);
                return;
            }
            onClose(player.getUniqueId());
            delegate.showSelectForm(player, title, body, selects, actions, back);
            return;
        }
        List<DialogButton> buttons = actions.stream().map(a -> new DialogButton(a.id(), a.label(), a.tooltip(), null)).toList();
        send(player, title, bodyLines(body), buttons, back, selectProperties(selects), null);
        Pending sent = PENDING.get(player.getUniqueId());
        if (sent != null) {
            Map<String, DialogFormAction> byAction = new LinkedHashMap<>();
            int index = 0;
            for (DialogFormAction action : actions) {
                byAction.put("a" + index++, action);
            }
            PENDING.put(player.getUniqueId(), new Pending(sent.menuId(), sent.actions(), sent.exit(), null, sent.sender(),
                    byAction, List.copyOf(selects), null, null));
        }
    }

    static Map<String, String> selectProperties(List<DialogSelect> selects) {
        Map<String, String> properties = new LinkedHashMap<>();
        properties.put("selectKeys", String.join(",", selects.stream().map(DialogSelect::key).toList()));
        for (DialogSelect select : selects) {
            List<Map<String, String>> options = new ArrayList<>();
            for (DialogSelect.Option option : select.options()) {
                options.add(Map.of("id", option.id(), "label", text(option.label())));
            }
            properties.put("select." + select.key() + ".label", text(select.label()));
            properties.put("select." + select.key() + ".options", GSON.toJson(options));
            properties.put("select." + select.key() + ".initial", select.initial());
        }
        return properties;
    }
}
