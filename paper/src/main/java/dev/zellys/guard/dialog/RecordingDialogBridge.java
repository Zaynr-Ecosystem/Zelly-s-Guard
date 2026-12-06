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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class RecordingDialogBridge implements DialogBridge {

    public static final class Invocation {
        private final String type;
        private final Component title;
        private final List<Component> textBody;
        private final List<DialogBodyEntry> entryBody;
        private final List<DialogButton> actions;
        private final DialogButton exitButton;
        private final DialogTextField textField;
        private final int columns;

        public Invocation(
            String type,
            Component title,
            List<Component> textBody,
            List<DialogBodyEntry> entryBody,
            List<DialogButton> actions,
            DialogButton exitButton,
            DialogTextField textField,
            int columns
        ) {
            this.type = type;
            this.title = title;
            this.textBody = textBody != null ? List.copyOf(textBody) : List.of();
            this.entryBody = entryBody != null ? List.copyOf(entryBody) : List.of();
            this.actions = actions != null ? List.copyOf(actions) : List.of();
            this.exitButton = exitButton;
            this.textField = textField;
            this.columns = columns;
        }

        public String type() {
            return type;
        }

        public Component title() {
            return title;
        }

        public List<Component> textBody() {
            return textBody;
        }

        public List<DialogBodyEntry> entryBody() {
            return entryBody;
        }

        public List<DialogButton> actions() {
            return actions;
        }

        public DialogButton exitButton() {
            return exitButton;
        }

        public DialogTextField textField() {
            return textField;
        }

        public int columns() {
            return columns;
        }
    }

    private final List<Invocation> invocations = new ArrayList<>();
    private boolean closed = false;

    public void clear() {
        invocations.clear();
        closed = false;
    }

    public List<Invocation> invocations() {
        return Collections.unmodifiableList(invocations);
    }

    public Invocation lastInvocation() {
        return invocations.isEmpty() ? null : invocations.get(invocations.size() - 1);
    }

    public boolean wasClosed() {
        return closed;
    }

    @Override
    public void closeDialog(@NotNull Player player) {
        this.closed = true;
    }

    @Override
    public void showNotice(
        @NotNull Player player,
        @NotNull Component title,
        @NotNull List<Component> body,
        @Nullable DialogButton ok
    ) {
        invocations.add(new Invocation("notice", title, body, null, ok != null ? List.of(ok) : List.of(), ok, null, 1));
    }

    @Override
    public void showConfirmation(
        @NotNull Player player,
        @NotNull Component title,
        @NotNull List<Component> body,
        @NotNull DialogButton yes,
        @NotNull DialogButton no
    ) {
        invocations.add(new Invocation("confirmation", title, body, null, List.of(yes, no), no, null, 2));
    }

    @Override
    public void showMultiAction(
        @NotNull Player player,
        @NotNull Component title,
        @NotNull List<Component> body,
        @NotNull List<DialogButton> actions
    ) {
        invocations.add(new Invocation("multi_action", title, body, null, actions, null, null, 1));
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
        invocations.add(new Invocation("multi_action_entries", title, null, body, actions, exit, null, columns));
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
        lastValueSubmit = onSubmit;
        invocations.add(new Invocation("value_input", title, null, body, List.of(), back, field, 1));
    }

    private Consumer<String> lastValueSubmit;

    public void submitValue(String value) {
        lastValueSubmit.accept(value);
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
        invocations.add(new Invocation("search", title, null, body, actions, exit, field, columns));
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
        lastSelects = List.copyOf(selects);
        lastFormActions = List.copyOf(actions);
        List<DialogButton> buttons = actions.stream().map(a -> new DialogButton(a.id(), a.label(), a.tooltip(), p -> {
            java.util.Map<String, String> values = new java.util.LinkedHashMap<>();
            selects.forEach(sel -> values.put(sel.key(), sel.initial()));
            a.onSubmit().handle(p, values);
        })).toList();
        invocations.add(new Invocation("select_form", title, null, body, buttons, back, null, 1));
    }

    private List<DialogSelect> lastSelects = List.of();
    private List<DialogFormAction> lastFormActions = List.of();

    public List<DialogSelect> lastSelects() {
        return lastSelects;
    }

    public List<DialogFormAction> lastFormActions() {
        return lastFormActions;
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
        invocations.add(new Invocation("form", title, null, body, List.of(), back, null, 1));
        lastFormFields = List.copyOf(fields);
        lastFormSubmit = onSubmit;
    }

    private List<DialogFormField> lastFormFields = List.of();
    private Consumer<DialogFormValues> lastFormSubmit;

    public List<DialogFormField> lastFormFields() {
        return lastFormFields;
    }

    public Consumer<DialogFormValues> lastFormSubmit() {
        return lastFormSubmit;
    }
}
