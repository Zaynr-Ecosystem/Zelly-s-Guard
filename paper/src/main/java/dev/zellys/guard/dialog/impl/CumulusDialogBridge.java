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

import dev.zellys.guard.dialog.DialogActionGuard;
import dev.zellys.guard.dialog.DialogBodyEntry;
import dev.zellys.guard.dialog.DialogBridge;
import dev.zellys.guard.dialog.DialogButton;
import dev.zellys.guard.dialog.DialogChrome;
import dev.zellys.guard.dialog.DialogFormAction;
import dev.zellys.guard.dialog.DialogFormField;
import dev.zellys.guard.dialog.DialogFormValues;
import dev.zellys.guard.dialog.DialogSelect;
import dev.zellys.guard.dialog.DialogTextField;
import dev.zellys.guard.platform.BedrockFormSender;
import dev.zellys.guard.thread.ThreadRouter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;
import org.geysermc.cumulus.form.CustomForm;
import org.geysermc.cumulus.form.Form;
import org.geysermc.cumulus.form.ModalForm;
import org.geysermc.cumulus.form.SimpleForm;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Renders the dialog screens as Cumulus forms for Bedrock players. Every method
 * falls back to the Java bridge when the form cannot be built or Floodgate
 * refuses to show it.
 *
 * <p>Cumulus labels are plain text, so Adventure components are flattened with
 * {@link PlainTextComponentSerializer}. A CustomForm has no buttons, so Back and
 * Exit are represented as toggles that are read first on submit.</p>
 */
public final class CumulusDialogBridge implements DialogBridge {
    private static final String ACTION_LABEL = "Action";

    private final Plugin plugin;
    private final BedrockFormSender sender;
    private final DialogBridge fallback;

    public CumulusDialogBridge(
        @NotNull Plugin plugin,
        @NotNull BedrockFormSender sender,
        @NotNull DialogBridge fallback
    ) {
        this.plugin = plugin;
        this.sender = sender;
        this.fallback = fallback;
    }

    @Override
    public void closeDialog(@NotNull Player player) {
        boolean closed;
        try {
            closed = sender.closeForm(player);
        } catch (LinkageError | RuntimeException failure) {
            dev.zellys.guard.link.ApiDrift.record("CumulusDialogBridge.closeDialog", failure);
            closed = false;
        }
        if (!closed) {
            fallback.closeDialog(player);
        }
    }

    @Override
    public void showNotice(
        @NotNull Player player,
        @NotNull Component title,
        @NotNull List<Component> body,
        @Nullable DialogButton ok
    ) {
        if (ok == null) {
            fallback.showNotice(player, title, body, null);
            return;
        }
        SimpleForm form;
        AtomicBoolean okGate = DialogActionGuard.isDestructiveAction(ok.id()) ? new AtomicBoolean(false) : null;
        try {
            form = SimpleForm.builder()
                .title(plain(title))
                .content(textBody(body))
                .button(buttonText(ok, "OK"))
                .validResultHandler(response -> run(player, ok, okGate))
                .build();
        } catch (LinkageError | RuntimeException failure) {
            dev.zellys.guard.link.ApiDrift.record("CumulusDialogBridge.showNotice", failure);
            fallback.showNotice(player, title, body, ok);
            return;
        }
        if (!send(player, form)) {
            fallback.showNotice(player, title, body, ok);
        }
    }

    @Override
    public void showConfirmation(
        @NotNull Player player,
        @NotNull Component title,
        @NotNull List<Component> body,
        @NotNull DialogButton yes,
        @NotNull DialogButton no
    ) {
        ModalForm form;
        AtomicBoolean yesGate = new AtomicBoolean(false);
        AtomicBoolean noGate = DialogActionGuard.isDestructiveAction(no.id()) ? new AtomicBoolean(false) : null;
        try {
            form = ModalForm.builder()
                .title(plain(title))
                .content(textBody(body))
                .button1(buttonText(yes, "Yes"))
                .button2(buttonText(no, "No"))
                .validResultHandler(response -> {
                    if (response.clickedFirst()) {
                        run(player, yes, yesGate);
                    } else {
                        run(player, no, noGate);
                    }
                })
                .build();
        } catch (LinkageError | RuntimeException failure) {
            dev.zellys.guard.link.ApiDrift.record("CumulusDialogBridge.showConfirmation", failure);
            fallback.showConfirmation(player, title, body, yes, no);
            return;
        }
        if (!send(player, form)) {
            fallback.showConfirmation(player, title, body, yes, no);
        }
    }

    @Override
    public void showMultiAction(
        @NotNull Player player,
        @NotNull Component title,
        @NotNull List<Component> body,
        @NotNull List<DialogButton> actions
    ) {
        List<DialogButton> visible = filterDisplayButtons(actions);
        if (visible.isEmpty()) {
            fallback.showMultiAction(player, title, body, actions);
            return;
        }
        SimpleForm form;
        Map<Integer, AtomicBoolean> gates = new ConcurrentHashMap<>();
        try {
            SimpleForm.Builder builder = SimpleForm.builder()
                .title(plain(title))
                .content(textBody(body));
            for (DialogButton action : visible) {
                builder.button(buttonText(action, "Action"));
            }
            form = builder.validResultHandler(response -> {
                int index = response.clickedButtonId();
                if (index >= 0 && index < visible.size()) {
                    DialogButton clicked = visible.get(index);
                    AtomicBoolean gate = DialogActionGuard.isDestructiveAction(clicked.id())
                        ? gates.computeIfAbsent(index, k -> new AtomicBoolean(false))
                        : null;
                    run(player, clicked, gate);
                }
            }).build();
        } catch (LinkageError | RuntimeException failure) {
            dev.zellys.guard.link.ApiDrift.record("CumulusDialogBridge.showMultiAction", failure);
            fallback.showMultiAction(player, title, body, actions);
            return;
        }
        if (!send(player, form)) {
            fallback.showMultiAction(player, title, body, actions);
        }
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
        List<DialogButton> buttons = new ArrayList<>(filterDisplayButtons(
            DialogChrome.arrange(actions).stream().filter(b -> !DialogChrome.isSection(b.id())).toList()));
        if (exit != null) {
            buttons.add(exit);
        }
        if (buttons.isEmpty()) {
            fallback.showMultiAction(player, title, body, actions, exit, columns);
            return;
        }
        SimpleForm form;
        Map<Integer, AtomicBoolean> gates = new ConcurrentHashMap<>();
        try {
            SimpleForm.Builder builder = SimpleForm.builder()
                .title(plain(title))
                .content(entryBody(body));
            for (DialogButton button : buttons) {
                builder.button(buttonText(button, "Action"));
            }
            form = builder.validResultHandler(response -> {
                int index = response.clickedButtonId();
                if (index >= 0 && index < buttons.size()) {
                    DialogButton clicked = buttons.get(index);
                    AtomicBoolean gate = DialogActionGuard.isDestructiveAction(clicked.id())
                        ? gates.computeIfAbsent(index, k -> new AtomicBoolean(false))
                        : null;
                    run(player, clicked.id().endsWith("_disabled")
                        ? new DialogButton(clicked.id(), clicked.label(), clicked.tooltip(),
                            p -> showMultiAction(p, title, body, actions, exit, columns))
                        : clicked, gate);
                }
            }).build();
        } catch (LinkageError | RuntimeException failure) {
            dev.zellys.guard.link.ApiDrift.record("CumulusDialogBridge.showMultiAction", failure);
            fallback.showMultiAction(player, title, body, actions, exit, columns);
            return;
        }
        if (!send(player, form)) {
            fallback.showMultiAction(player, title, body, actions, exit, columns);
        }
    }

    public static List<DialogButton> filterDisplayButtons(@NotNull List<DialogButton> buttons) {
        List<DialogButton> filtered = new ArrayList<>(buttons.size());
        for (DialogButton button : buttons) {
            if (button != null && !button.id().startsWith("spacer_")) {
                filtered.add(button);
            }
        }
        return filtered;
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
        CustomForm form;
        try {
            CustomForm.Builder builder = CustomForm.builder()
                .title(plain(title));
            for (String line : entryTexts(body)) {
                builder.label(line);
            }
            builder.input(fieldText(field), "", field.initialValue());
            if (back != null) {
                builder.toggle(buttonText(back, "Back"), false);
            }
            form = builder.validResultHandler(response -> {
                String value = response.asInput();
                if (back != null && response.asToggle()) {
                    run(player, back, null);
                    return;
                }
                String entered = value != null ? value : "";
                DialogActionGuard.dispatchGuarded(plugin, player, "input:" + field.key(), null, () -> onSubmit.accept(entered));
            }).build();
        } catch (LinkageError | RuntimeException failure) {
            dev.zellys.guard.link.ApiDrift.record("CumulusDialogBridge.showValueInput", failure);
            fallback.showValueInput(player, title, body, field, onSubmit, back);
            return;
        }
        if (!send(player, form)) {
            fallback.showValueInput(player, title, body, field, onSubmit, back);
        }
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
        List<DialogButton> visible = filterDisplayButtons(actions);
        CustomForm form;
        try {
            CustomForm.Builder builder = CustomForm.builder()
                .title(plain(title));
            for (String line : entryTexts(body)) {
                builder.label(line);
            }
            builder.input(fieldText(field), "", field.initialValue());

            List<String> options = new ArrayList<>();
            options.add(confirmText(field));
            for (DialogButton action : visible) {
                options.add(buttonText(action, "Action"));
            }
            builder.dropdown(ACTION_LABEL, options);

            if (exit != null) {
                builder.toggle(buttonText(exit, "Back"), false);
            }
            Map<Integer, AtomicBoolean> gates = new ConcurrentHashMap<>();
            form = builder.validResultHandler(response -> {
                String value = response.asInput();
                int choice = response.asDropdown();
                boolean goBack = exit != null && response.asToggle();
                if (goBack) {
                    run(player, exit, null);
                    return;
                }
                if (choice <= 0) {
                    String term = value != null ? value : "";
                    DialogActionGuard.dispatchGuarded(plugin, player, "search:" + field.key(), null, () -> onSearch.accept(term));
                    return;
                }
                int index = choice - 1;
                if (index < visible.size()) {
                    DialogButton clicked = visible.get(index);
                    AtomicBoolean gate = DialogActionGuard.isDestructiveAction(clicked.id())
                        ? gates.computeIfAbsent(index, k -> new AtomicBoolean(false))
                        : null;
                    run(player, clicked, gate);
                }
            }).build();
        } catch (LinkageError | RuntimeException failure) {
            dev.zellys.guard.link.ApiDrift.record("CumulusDialogBridge.showSearchDialog", failure);
            fallback.showSearchDialog(player, title, body, field, actions, exit, columns, onSearch);
            return;
        }
        if (!send(player, form)) {
            fallback.showSearchDialog(player, title, body, field, actions, exit, columns, onSearch);
        }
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
        CustomForm form;
        try {
            CustomForm.Builder builder = CustomForm.builder().title(plain(title));
            for (String line : entryTexts(body)) {
                builder.label(line);
            }
            for (DialogFormField field : fields) {
                String label = plain(field.label());
                switch (field) {
                    case DialogFormField.Text text -> builder.input(label, "", text.initial());
                    case DialogFormField.Toggle toggle -> builder.toggle(label, toggle.initial());
                    case DialogFormField.Slider slider -> builder.slider(label, slider.min(), slider.max(), slider.step(), slider.initial());
                    case DialogFormField.Dropdown dropdown -> builder.dropdown(label,
                        dropdown.options().stream().map(option -> plain(option.label())).toList(),
                        dropdown.initialIndex());
                }
            }
            if (back != null) {
                builder.toggle(buttonText(back, back.id()), false);
            }
            form = builder.validResultHandler(response -> {
                DialogFormValues values = DialogFormValues.fromCumulus(fields, response);
                if (back != null && response.asToggle()) {
                    run(player, back, null);
                    return;
                }
                ThreadRouter.owner(plugin, player, () -> onSubmit.accept(values));
            }).build();
        } catch (LinkageError | RuntimeException failure) {
            dev.zellys.guard.link.ApiDrift.record("CumulusDialogBridge.showForm", failure);
            fallback.showForm(player, title, body, fields, submitLabel, onSubmit, back);
            return;
        }
        if (!send(player, form)) {
            fallback.showForm(player, title, body, fields, submitLabel, onSubmit, back);
        }
    }

    private boolean send(@NotNull Player player, @NotNull Form form) {
        try {
            return sender.sendForm(player, form);
        } catch (LinkageError | RuntimeException failure) {
            dev.zellys.guard.link.ApiDrift.record("CumulusDialogBridge.send", failure);
            return false;
        }
    }

    private void run(@NotNull Player player, @Nullable DialogButton button, @Nullable AtomicBoolean singleExecutionGate) {
        if (button == null || button.onClick() == null) {
            return;
        }
        DialogButton.DialogClickHandler handler = button.onClick();
        DialogActionGuard.dispatchGuarded(plugin, player, button.id(), singleExecutionGate, () -> handler.handle(player));
    }

    private static @NotNull String textBody(@NotNull List<Component> body) {
        List<String> lines = new ArrayList<>(body.size());
        for (Component line : body) {
            lines.add(plain(line));
        }
        return String.join("\n", lines);
    }

    private static @NotNull String entryBody(@NotNull List<DialogBodyEntry> body) {
        return String.join("\n", entryTexts(body));
    }

    private static @NotNull List<String> entryTexts(@NotNull List<DialogBodyEntry> body) {
        List<String> lines = new ArrayList<>(body.size());
        for (DialogBodyEntry entry : body) {
            if (entry.icon() == null && entry.item() != null) {
                lines.add(itemText(entry.item()));
            } else if (entry.text() != null) {
                lines.add(plain(entry.text()));
            }
        }
        return lines;
    }

    private static @NotNull String itemText(@NotNull ItemStack item) {
        if (item.hasItemMeta()) {
            ItemMeta meta = item.getItemMeta();
            if (meta != null && meta.hasDisplayName()) {
                return plain(meta.displayName());
            }
        }
        return item.getType().name();
    }

    private static @NotNull String fieldText(@NotNull DialogTextField field) {
        String label = plain(field.label()).trim();
        return label.isEmpty() ? field.key() : label;
    }

    private static @NotNull String confirmText(@NotNull DialogTextField field) {
        String label = field.confirmLabel().trim();
        return label.isEmpty() ? "Search" : label;
    }

    private static @NotNull String buttonText(@NotNull DialogButton button, @NotNull String fallback) {
        String label = plain(button.label()).trim();
        if (!label.isEmpty()) {
            return label;
        }
        String id = button.id().trim();
        return id.isEmpty() ? fallback : id;
    }

    private static @NotNull String plain(@Nullable Component component) {
        return component == null ? "" : PlainTextComponentSerializer.plainText().serialize(component);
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
        CustomForm form;
        try {
            CustomForm.Builder builder = CustomForm.builder().title(plain(title));
            for (String line : entryTexts(body)) {
                builder.label(line);
            }
            for (DialogSelect select : selects) {
                builder.dropdown(plain(select.label()), select.options().stream().map(o -> plain(o.label())).toList(), select.initialIndex());
            }
            List<String> choices = new ArrayList<>(actions.stream().map(a -> plain(a.label())).toList());
            if (back != null) {
                choices.add(buttonText(back, "Back"));
            }
            builder.dropdown("", choices, 0);
            form = builder.validResultHandler(response -> {
                java.util.Map<String, String> values = new java.util.LinkedHashMap<>();
                for (DialogSelect select : selects) {
                    values.put(select.key(), select.idAt(response.asDropdown()));
                }
                int chosen = response.asDropdown();
                if (chosen >= actions.size()) {
                    run(player, back, null);
                    return;
                }
                DialogFormAction action = actions.get(chosen);
                DialogActionGuard.dispatchGuarded(plugin, player, "form:" + action.id(), null, () -> action.onSubmit().handle(player, values));
            }).build();
        } catch (LinkageError | RuntimeException failure) {
            dev.zellys.guard.link.ApiDrift.record("CumulusDialogBridge.showSelectForm", failure);
            fallback.showSelectForm(player, title, body, selects, actions, back);
            return;
        }
        if (!send(player, form)) {
            fallback.showSelectForm(player, title, body, selects, actions, back);
        }
    }
}
