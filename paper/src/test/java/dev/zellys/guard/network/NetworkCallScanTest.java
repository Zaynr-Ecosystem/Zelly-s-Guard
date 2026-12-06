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
package dev.zellys.guard.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Fails when source code uses a network API in a file that is not listed here, so a new outgoing call
 * cannot ship without an entry in {@link NetworkCall}, a switch, texts in both languages and a line in
 * {@code legal/PRIVACY.md}.
 */
class NetworkCallScanTest {
    private static final Pattern NETWORK_API = Pattern.compile(
            "java\\.net\\.http|HttpClient|HttpURLConnection|URLConnection|\\.openConnection\\(|\\.openStream\\(|"
                    + "new\\s+Socket\\(|new\\s+ServerSocket\\(|DatagramSocket|SocketChannel|WebSocket|"
                    + "DriverManager|jdbc:|HikariDataSource|org\\.bstats\\.bukkit\\.Metrics|new\\s+Metrics\\(|"
                    + "InetAddress\\.getBy|MavenLibraryResolver|RemoteRepository");

    /** The only files allowed to reach the network, each with the call that covers it. */
    private static final Map<String, NetworkCall> ALLOWED = Map.of(
            "common/update/UpdateChecker.java", NetworkCall.UPDATER,
            "metrics/PluginMetrics.java", NetworkCall.METRICS,
            "storage/Database.java", NetworkCall.DATABASE,
            "GuardLoader.java", NetworkCall.LIBRARIES);

    private static final Path MAIN = Path.of("src/main/java");
    private static final Path COMMON = Path.of("..", "common", "src", "main", "java");
    private static final Path PRIVACY = Path.of("..", "legal", "PRIVACY.md");

    @Test
    void everyNetworkApiUseIsListed() throws IOException {
        Map<String, NetworkCall> found = new TreeMap<>();
        List<String> unlisted = new ArrayList<>();
        for (Path root : List.of(MAIN, COMMON)) {
            try (Stream<Path> files = Files.walk(root)) {
                for (Path file : (Iterable<Path>) files.filter(f -> f.toString().endsWith(".java"))::iterator) {
                    if (!NETWORK_API.matcher(Files.readString(file, StandardCharsets.UTF_8)).find()) {
                        continue;
                    }
                    String rel = root.relativize(file).toString().replace('\\', '/').replaceFirst("^dev/zellys/guard/", "");
                    NetworkCall call = ALLOWED.get(rel);
                    if (call == null) {
                        unlisted.add(rel);
                    } else {
                        found.put(rel, call);
                    }
                }
            }
        }
        assertTrue(unlisted.isEmpty(), "Network API used without an entry in NetworkCall and legal/PRIVACY.md: " + unlisted);
        assertEquals(ALLOWED.keySet(), found.keySet(), "A listed file no longer uses the network: remove it from ALLOWED");
        assertEquals(NetworkCall.values().length, ALLOWED.size(), "Every NetworkCall needs one source file in ALLOWED");
    }

    @Test
    void everySwitchIsInTheShippedConfig() throws IOException {
        String config = Files.readString(Path.of("src", "main", "resources", "config.yml"), StandardCharsets.UTF_8);
        for (String key : List.of("update_checks", "metrics_enabled")) {
            assertTrue(config.contains("  " + key + ": true"), "config.yml misses the default-on switch network." + key);
        }
        for (NetworkCall call : NetworkCall.values()) {
            if (call.configKey() != null && call.configKey().startsWith("network.")) {
                assertTrue(config.contains("  " + call.configKey().substring("network.".length()) + ": true"), call.toString());
            }
        }
    }

    @Test
    void privacyFileListsExactlyTheseCalls() throws IOException {
        String privacy = Files.readString(PRIVACY, StandardCharsets.UTF_8);
        for (NetworkCall call : NetworkCall.values()) {
            assertTrue(privacy.contains("`" + call.host() + "`"), "legal/PRIVACY.md misses host " + call.host());
            if (call.configKey() != null) {
                assertTrue(privacy.contains("`" + call.configKey() + "`"), "legal/PRIVACY.md misses switch " + call.configKey());
            }
        }
    }

    @Test
    void everyCallHasTextsInBothLanguages() {
        for (String language : List.of("en", "es")) {
            Map<String, String> texts = Translator.bundled(language);
            for (NetworkCall call : NetworkCall.values()) {
                for (String part : List.of("name", "sends")) {
                    String key = "network.call." + call.id() + "." + part;
                    assertTrue(texts.containsKey(key) && !texts.get(key).isBlank(), language + " misses " + key);
                }
            }
            assertTrue(texts.containsKey(TranslationKey.NETWORK_LINE.key()), language);
        }
    }
}
