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
package dev.zellys.guard.common.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class ConfigCheck {
    public record Problem(ConfigEntry entry, Object found, String reason) {
    }

    public record Resolved(Map<String, Object> values, List<Problem> problems) {
    }

    private ConfigCheck() {
    }

    public static List<ConfigEntry> missing(List<ConfigEntry> entries, Map<String, Object> flat) {
        return entries.stream().filter(e -> !flat.containsKey(e.path())).toList();
    }

    public static Resolved resolve(List<ConfigEntry> entries, Map<String, Object> flat) {
        Map<String, Object> values = new LinkedHashMap<>();
        List<Problem> problems = new ArrayList<>();
        for (ConfigEntry entry : entries) {
            Object raw = flat.get(entry.path());
            if (raw == null) {
                values.put(entry.path(), entry.def());
                continue;
            }
            Optional<String> reason = validate(entry, raw);
            if (reason.isPresent()) {
                problems.add(new Problem(entry, raw, reason.get()));
                values.put(entry.path(), entry.def());
            } else {
                values.put(entry.path(), coerce(entry, raw));
            }
        }
        return new Resolved(values, problems);
    }

    public static Optional<String> validate(ConfigEntry entry, Object raw) {
        return switch (entry.type()) {
            case BOOLEAN -> raw instanceof Boolean ? Optional.empty() : Optional.of("boolean");
            case INT -> raw instanceof Number n && n.doubleValue() == Math.rint(n.doubleValue())
                    ? range(entry, n.doubleValue()) : Optional.of("integer");
            case DOUBLE -> raw instanceof Number n ? range(entry, n.doubleValue()) : Optional.of("number");
            case STRING -> raw instanceof String ? Optional.empty() : Optional.of("text");
            case ENUM -> entry.options().contains(String.valueOf(raw)) ? Optional.empty() : Optional.of(String.join("|", entry.options()));
            case STRING_LIST -> raw instanceof List<?> ? Optional.empty() : Optional.of("list");
        };
    }

    public static Object coerce(ConfigEntry entry, Object raw) {
        return switch (entry.type()) {
            case INT -> ((Number) raw).intValue();
            case DOUBLE -> ((Number) raw).doubleValue();
            case ENUM -> String.valueOf(raw);
            case STRING_LIST -> ((List<?>) raw).stream().map(String::valueOf).toList();
            default -> raw;
        };
    }

    public static Object parse(ConfigEntry entry, String text) {
        String value = text.trim();
        Object parsed = switch (entry.type()) {
            case BOOLEAN -> {
                if (!value.equalsIgnoreCase("true") && !value.equalsIgnoreCase("false")) {
                    throw new IllegalArgumentException("boolean");
                }
                yield Boolean.parseBoolean(value);
            }
            case INT -> {
                try {
                    yield Integer.parseInt(value);
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("integer");
                }
            }
            case DOUBLE -> {
                try {
                    yield Double.parseDouble(value);
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("number");
                }
            }
            case STRING, ENUM -> value;
            case STRING_LIST -> value.isEmpty() ? List.of() : List.of(value.split("\\s*,\\s*"));
        };
        validate(entry, parsed).ifPresent(reason -> {
            throw new IllegalArgumentException(reason);
        });
        return parsed;
    }

    private static Optional<String> range(ConfigEntry entry, double value) {
        return value < entry.min() || value > entry.max()
                ? Optional.of(entry.min() + ".." + entry.max()) : Optional.empty();
    }
}