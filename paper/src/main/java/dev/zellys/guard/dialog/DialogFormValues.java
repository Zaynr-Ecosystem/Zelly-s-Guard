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

import io.papermc.paper.dialog.DialogResponseView;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.geysermc.cumulus.response.CustomFormResponse;
import org.jetbrains.annotations.NotNull;

public final class DialogFormValues {
    private final Map<String, Object> values;

    private DialogFormValues(Map<String, Object> values) {
        this.values = Map.copyOf(values);
    }

    public static @NotNull DialogFormValues of(@NotNull Map<String, Object> values) {
        return new DialogFormValues(values);
    }

    public static @NotNull DialogFormValues initial(@NotNull List<DialogFormField> fields) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (DialogFormField field : fields) {
            out.put(field.key(), initialOf(field));
        }
        return new DialogFormValues(out);
    }

    public static @NotNull DialogFormValues fromPaper(@NotNull List<DialogFormField> fields, @NotNull DialogResponseView view) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (DialogFormField field : fields) {
            Object value = switch (field) {
                case DialogFormField.Text text -> {
                    String entered = view.getText(text.key());
                    yield entered != null ? entered : text.initial();
                }
                case DialogFormField.Toggle toggle -> {
                    Boolean on = view.getBoolean(toggle.key());
                    yield on != null ? on : toggle.initial();
                }
                case DialogFormField.Slider slider -> {
                    Float number = view.getFloat(slider.key());
                    yield number != null ? slider.clampValue(number) : slider.initial();
                }
                case DialogFormField.Dropdown dropdown -> {
                    String id = view.getText(dropdown.key());
                    yield id != null && dropdown.hasOption(id) ? id : dropdown.initialId();
                }
            };
            out.put(field.key(), value);
        }
        return new DialogFormValues(out);
    }

    public static @NotNull DialogFormValues fromCumulus(@NotNull List<DialogFormField> fields, @NotNull CustomFormResponse response) {
        Map<String, Object> out = new LinkedHashMap<>();
        for (DialogFormField field : fields) {
            Object value = switch (field) {
                case DialogFormField.Text text -> {
                    String entered = response.asInput();
                    yield entered != null ? entered : text.initial();
                }
                case DialogFormField.Toggle toggle -> response.asToggle();
                case DialogFormField.Slider slider -> slider.clampValue(response.asSlider());
                case DialogFormField.Dropdown dropdown -> {
                    int index = response.asDropdown();
                    yield index >= 0 && index < dropdown.options().size()
                            ? dropdown.options().get(index).id()
                            : dropdown.initialId();
                }
            };
            out.put(field.key(), value);
        }
        return new DialogFormValues(out);
    }

    private static Object initialOf(DialogFormField field) {
        return switch (field) {
            case DialogFormField.Text text -> text.initial();
            case DialogFormField.Toggle toggle -> toggle.initial();
            case DialogFormField.Slider slider -> slider.initial();
            case DialogFormField.Dropdown dropdown -> dropdown.initialId();
        };
    }

    public @NotNull String text(@NotNull String key) {
        return values.get(key) instanceof String s ? s : "";
    }

    public boolean toggle(@NotNull String key) {
        return values.get(key) instanceof Boolean b && b;
    }

    public float number(@NotNull String key) {
        return values.get(key) instanceof Float f ? f : 0f;
    }

    public @NotNull String choice(@NotNull String key) {
        return text(key);
    }

    public @NotNull Map<String, Object> asMap() {
        return values;
    }
}
