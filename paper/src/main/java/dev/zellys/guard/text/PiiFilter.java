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
package dev.zellys.guard.text;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jetbrains.annotations.NotNull;

/** Finds e-mail addresses and phone numbers in free text typed by players. The input is never logged or stored here. */
public final class PiiFilter {
    public enum Mode {
        OFF, MASK, BLOCK;

        public static @NotNull Mode parse(String value) {
            try {
                return valueOf(value == null ? "BLOCK" : value.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException unknown) {
                return BLOCK;
            }
        }
    }

    /** {@code found} is true when something personal was seen; {@code text} is the input with it replaced by stars. */
    public record Result(boolean found, @NotNull String text) {}

    public static final String MASK = "***";
    private static final Pattern EMAIL = Pattern.compile(
        "[\\w.+-]+\\s*(?:@|\\(at\\)|\\[at\\])\\s*[\\w-]+(?:\\s*(?:\\.|\\(dot\\)|\\[dot\\])\\s*[\\w-]+)+", Pattern.CASE_INSENSITIVE);
    /** A space before a minus ends the number, so coordinates such as "120 64 -300" are not read as a phone number. */
    private static final Pattern PHONE = Pattern.compile("\\+?\\d(?:[\\d().\\-]|\\s(?!-)){4,}\\d");

    private PiiFilter() {}

    public static @NotNull Result check(String input, @NotNull Mode mode, int minPhoneDigits) {
        String text = input == null ? "" : input;
        if (mode == Mode.OFF) {
            return new Result(false, text);
        }
        boolean found = false;
        Matcher email = EMAIL.matcher(text);
        if (email.find()) {
            found = true;
            text = email.replaceAll(MASK);
        }
        Matcher phone = PHONE.matcher(text);
        StringBuilder out = new StringBuilder();
        while (phone.find()) {
            long digits = phone.group().chars().filter(Character::isDigit).count();
            if (digits >= minPhoneDigits) {
                found = true;
                phone.appendReplacement(out, Matcher.quoteReplacement(MASK));
            } else {
                phone.appendReplacement(out, Matcher.quoteReplacement(phone.group()));
            }
        }
        phone.appendTail(out);
        return new Result(found, out.toString());
    }
}
