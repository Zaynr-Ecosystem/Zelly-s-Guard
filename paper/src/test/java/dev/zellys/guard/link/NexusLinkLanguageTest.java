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
package dev.zellys.guard.link;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.zellys.guard.common.config.ConfigSchema;
import dev.zellys.guard.common.translation.Translator;
import dev.zellys.guard.config.ConfigFiles;
import dev.zellys.guard.config.CoreSchema;
import dev.zellys.guard.config.GuardConfig;
import dev.zellys.nexus.api.NexusApi;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NexusLinkLanguageTest {

    @TempDir
    Path tempDir;

    @Test
    void followsNexusLanguageOnlyWhenOnAndKnown() throws Exception {
        NexusApi prev = NexusLink.api();
        try {
            Path langDir = tempDir.resolve("lang");
            GuardConfig following = config("on", true);

            NexusLink.setApiForTest(null);
            assertEquals("es", NexusLink.language(null, following, langDir));

            NexusLink.setApiForTest(nexusSpeaking("EN"));
            assertEquals("en", NexusLink.language(null, following, langDir));
            assertEquals("es", NexusLink.language(null, config("off", false), langDir));

            NexusLink.setApiForTest(nexusSpeaking("fr"));
            assertEquals("es", NexusLink.language(null, following, langDir));
            Files.createDirectories(langDir);
            Files.writeString(langDir.resolve("translations_fr.yml"), "plugin:\n  disabled: 'Désactivé'\n");
            assertEquals("fr", NexusLink.language(null, following, langDir));
        } finally {
            NexusLink.setApiForTest(prev);
        }
    }

    private GuardConfig config(String dirName, boolean follow) throws Exception {
        Path dir = tempDir.resolve(dirName);
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("config.yml"),
                "language_file: es\nnexus:\n  follow_language: " + follow + "\n");
        ConfigSchema schema = new ConfigSchema();
        CoreSchema.register(schema);
        dev.zellys.guard.stones.StoneSchema.register(schema);
        dev.zellys.guard.blacklist.BlacklistSchema.register(schema);
        Translator translator = new Translator(dir.resolve("lang"), "en", "?");
        return GuardConfig.load(new ConfigFiles(dir, schema, msg -> {}, translator));
    }

    private static NexusApi nexusSpeaking(String language) {
        return (NexusApi) Proxy.newProxyInstance(
                NexusApi.class.getClassLoader(),
                new Class<?>[]{NexusApi.class},
                (proxy, method, args) -> "language".equals(method.getName()) ? language : null);
    }
}
