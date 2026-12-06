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
package dev.zellys.guard;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** The translator formats with {@code String.format}, so a MessageFormat style placeholder would reach players as raw text. */
class LangPlaceholderTest {
    private static final Pattern BRACE_INDEX = Pattern.compile("\\{\\d\\}");

    @Test
    void noLanguageFileUsesBraceIndexPlaceholders() throws IOException {
        for (String language : List.of("en", "es")) {
            Path file = Path.of("..", "common", "src", "main", "resources", "lang", "translations_" + language + ".yml");
            List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            for (int i = 0; i < lines.size(); i++) {
                assertTrue(!BRACE_INDEX.matcher(lines.get(i)).find(), language + " line " + (i + 1) + " uses a brace index: " + lines.get(i));
            }
        }
    }
}
