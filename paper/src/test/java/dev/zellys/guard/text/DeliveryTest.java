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

import dev.zellys.guard.text.Delivery.Channel;
import dev.zellys.guard.text.Delivery.Kind;
import dev.zellys.guard.common.translation.TranslationKey;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DeliveryTest {
    private static final Pattern SEND = Pattern.compile("(?:Messages\\.send|Messages\\.deliver|\\bsend|\\btell|\\bprotectedNotice)\\(");
    private static final Pattern KEY = Pattern.compile("TranslationKey\\.([A-Z0-9_]+)");

    @Test
    void everyCataloguedMessageKeepsItsReviewedKind() {
        List<String> changed = new ArrayList<>();
        Delivery.catalogue().forEach((key, kind) -> {
            if (Delivery.kindOf(key) != kind) {
                changed.add(key.key() + " reviewed=" + kind + " computed=" + Delivery.kindOf(key));
            }
        });
        assertEquals(List.of(), changed);
    }

    @Test
    void everyMessageSentByThePluginIsCatalogued() throws IOException {
        Set<String> missing = new TreeSet<>();
        List<Path> sources;
        try (Stream<Path> walk = Files.walk(Path.of("src", "main", "java"))) {
            sources = walk.filter(p -> p.toString().endsWith(".java")).toList();
        }
        int calls = 0;
        for (Path source : sources) {
            String code = Files.readString(source, StandardCharsets.UTF_8);
            Matcher send = SEND.matcher(code);
            while (send.find()) {
                Matcher key = KEY.matcher(keyArgument(arguments(code, send.end())));
                while (key.find()) {
                    calls++;
                    TranslationKey found = TranslationKey.valueOf(key.group(1));
                    if (!Delivery.catalogue().containsKey(found)) {
                        missing.add(found.key() + "=" + Delivery.kindOf(found).id());
                    }
                }
            }
        }
        assertTrue(calls > 200, "source scan found only " + calls);
        assertEquals("", String.join("\n", missing), "add these lines to message-kinds.txt");
    }

    @Test
    void shortRepeatedNoticesDefaultToTheActionBar() {
        for (TranslationKey key : List.of(TranslationKey.CMD_NO_PERMISSION, TranslationKey.REGION_DENIED,
                TranslationKey.CLAIM_ENTRY_DENIED, TranslationKey.REGION_PROTECTED_BLOCKS_PLACE_DENIED,
                TranslationKey.PVP_DISABLED, TranslationKey.PVP_NEWBIE_TARGET, TranslationKey.PVP_NEWBIE_SELF,
                TranslationKey.COMBAT_BLOCKED, TranslationKey.BLACKLIST_DENIED, TranslationKey.STONE_CANNOT_CRAFT,
                TranslationKey.GRAVE_NOT_OWNER, TranslationKey.GRAVE_TELEPORT_COOLDOWN, TranslationKey.COMBAT_TAGGED,
                TranslationKey.CLAIM_GREETING_MESSAGE, TranslationKey.CLAIM_FAREWELL_MESSAGE)) {
            assertEquals(Channel.ACTIONBAR, Delivery.kindOf(key).recommended(), key.key());
            assertTrue(Delivery.catalogue().containsKey(key), key.key());
        }
    }

    @Test
    void namedExamplesLandOnTheirKinds() {
        assertEquals(Kind.DENIED, Delivery.kindOf(TranslationKey.CMD_NO_PERMISSION));
        assertEquals(Kind.COOLDOWN, Delivery.kindOf(TranslationKey.GRAVE_TELEPORT_COOLDOWN));
        assertEquals(Kind.NOTICE, Delivery.kindOf(TranslationKey.COMBAT_TAGGED));
        assertEquals(Kind.RESULT, Delivery.kindOf(TranslationKey.CLAIM_CREATED));
        assertEquals(Kind.ERROR, Delivery.kindOf(TranslationKey.CLAIM_OVERLAP));
    }

    @Test
    void overrideBeatsKindAndMultiLineStaysInChat() {
        assertEquals(Channel.ACTIONBAR, Delivery.resolve(Kind.DENIED, null, null, "no"));
        assertEquals(Channel.TITLE, Delivery.resolve(Kind.DENIED, null, Channel.TITLE, "no"));
        assertEquals(Channel.NONE, Delivery.resolve(Kind.DENIED, Channel.NONE, Channel.TITLE, "no"));
        assertEquals(Channel.CHAT, Delivery.resolve(Kind.DENIED, Channel.TITLE, null, "one\ntwo"));
        assertEquals(Channel.NONE, Delivery.resolve(Kind.INFO, Channel.NONE, null, "one\ntwo"));
    }

    @Test
    void throttleDropsOnlyTheSameNoticeInsideTheWindow() {
        long[] now = {1000};
        Delivery.Throttle throttle = new Delivery.Throttle(() -> now[0]);
        UUID first = UUID.randomUUID();
        assertTrue(throttle.allow(first, "a", 1500));
        assertFalse(throttle.allow(first, "a", 1500));
        assertTrue(throttle.allow(first, "b", 1500));
        assertTrue(throttle.allow(UUID.randomUUID(), "a", 1500));
        now[0] += 1500;
        assertTrue(throttle.allow(first, "a", 1500));
        assertTrue(throttle.allow(first, "a", 0));
    }

    private static String keyArgument(String arguments) {
        int depth = 0;
        int start = 0;
        for (int i = 0; i < arguments.length(); i++) {
            char c = arguments.charAt(i);
            if (c == '(' || c == '{') {
                depth++;
            } else if (c == ')' || c == '}') {
                depth--;
            }
            if (c == ',' && depth == 0 || i == arguments.length() - 1) {
                String argument = arguments.substring(start, i + 1);
                if (argument.contains("TranslationKey.")) {
                    return argument;
                }
                start = i + 1;
            }
        }
        return "";
    }

    private static String arguments(String code, int from) {
        int depth = 1;
        int i = from;
        while (i < code.length() && depth > 0) {
            char c = code.charAt(i);
            if (c == '"' || c == '\'') {
                for (i++; code.charAt(i) != c; i++) {
                    if (code.charAt(i) == '\\') {
                        i++;
                    }
                }
            } else if (c == '(') {
                depth++;
            } else if (c == ')') {
                depth--;
            }
            i++;
        }
        return code.substring(from, i);
    }
}
