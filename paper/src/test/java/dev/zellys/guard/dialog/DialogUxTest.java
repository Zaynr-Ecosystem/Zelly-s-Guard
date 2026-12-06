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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.zellys.guard.common.translation.Translator;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.kyori.adventure.text.Component;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

/** Pictures, label widths and the settings search of the dialog menus. */
class DialogUxTest {
    private static Component picture(String id) {
        return DialogSprites.sprite(DialogIcons.of(new DialogButton(id, Component.text("x"), null, null)), -1);
    }

    private static List<ConfigSearch.Option> shippedOptions(boolean switches) throws IOException {
        List<ConfigSearch.Option> options = new ArrayList<>();
        List<String> modules = new ArrayList<>(dev.zellys.guard.config.ConfigFiles.MODULES);
        modules.add("core");
        for (String module : modules) {
            String path = module.equals("core") ? "/config.yml" : "/" + dev.zellys.guard.config.ConfigFiles.moduleFile(module);
            try (var in = DialogUxTest.class.getResourceAsStream(path)) {
                if (in == null) {
                    continue;
                }
                YamlConfiguration yaml = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
                yaml.getKeys(true).stream().filter(k -> !yaml.isConfigurationSection(k) && !k.startsWith("config-") && !k.equals("config_version") && (switches || !yaml.isBoolean(k)))
                    .forEach(k -> options.add(new ConfigSearch.Option(module, k)));
            }
        }
        return options;
    }

    @Test
    void everyMenuButtonHasItsOwnPicture() throws IOException {
        Pattern literal = Pattern.compile("(?:new DialogButton|\\b[bB]utton|new DialogFormAction)\\(\\s*\"([A-Za-z0-9_:.\\-]+)\"");
        List<String> missing = new ArrayList<>();
        try (Stream<Path> files = Files.walk(Path.of("src/main/java/dev/zellys/guard"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                Matcher found = literal.matcher(Files.readString(file));
                while (found.find()) {
                    String id = found.group(1);
                    boolean inactive = DialogChrome.isInactive(id) || id.startsWith("prev") || id.startsWith("next") || id.endsWith("_");
                    if (!inactive && (DialogIcons.FALLBACK.equals(DialogIcons.of(new DialogButton(id, Component.text("x"), null, null)))
                            || picture(id) == null)) {
                        missing.add(id);
                    }
                }
            }
        }
        assertEquals(List.of(), missing.stream().distinct().filter(id -> !id.equals("section_connected")).toList());
    }

    @Test
    void everyShippedSettingHasAPictureOfItsOwnSubject() throws IOException {
        List<String> missing = new ArrayList<>();
        for (ConfigSearch.Option option : shippedOptions(false)) {
            if (DialogIcons.FALLBACK.equals(DialogIcons.of(new DialogButton(option.key(), Component.text("x: y"), null, null)))
                    || picture(option.key()) == null) {
                missing.add(option.id());
            }
        }
        assertEquals(List.of(), missing);
    }

    @Test
    void everySettingNameFitsAPagedButtonInBothLanguages() throws IOException {
        List<String> cut = new ArrayList<>();
        for (String code : List.of("en", "es")) {
            Map<String, String> words = Translator.bundled(code);
            for (ConfigSearch.Option option : shippedOptions(true)) {
                String label = ConfigSearch.words(option.module(), option.key()).stream()
                    .map(path -> words.get(path + ".label")).filter(java.util.Objects::nonNull).findFirst().orElse(null);
                String owner = ConfigSearch.owner(option.key());
                if (label == null) {
                    cut.add(code + " has no name: " + option.id());
                } else if (!DialogWidth.fits(Component.text("\u2714 " + (owner != null ? owner + ": " : "") + label),
                        DialogWidth.DEFAULT_MAX_ROW)) {
                    cut.add(code + " too long: " + label);
                }
            }
        }
        assertEquals(List.of(), cut);
    }

    @Test
    void navigationButtonsHaveTheirOwnPictures() {
        for (String id : List.of("back", "close", "prev", "next", "prev_disabled", "next_disabled", DialogChrome.HOME_ID)) {
            assertNotNull(picture(id), id);
            assertTrue(!DialogIcons.FALLBACK.equals(DialogIcons.of(new DialogButton(id, Component.text("x"), null, null))), id);
        }
    }

    @Test
    void everyMessageGroupAndModuleHasANameAndAPicture() throws IOException {
        List<String> missing = new ArrayList<>();
        List<String> groups = Files.readAllLines(Path.of("src/main/resources/message-kinds.txt")).stream()
            .filter(line -> line.contains("=") && !line.startsWith("#") && line.indexOf('.') > 0)
            .map(line -> line.substring(0, line.indexOf('.'))).distinct().toList();
        List<String> ids = new ArrayList<>();
        groups.forEach(group -> {
            ids.add("delivery_group_" + group);
            for (String code : List.of("en", "es")) {
                if (!Translator.bundled(code).containsKey("delivery.group." + group)) {
                    missing.add(code + " group " + group);
                }
            }
        });
        dev.zellys.guard.config.ConfigFiles.MODULES.forEach(module -> ids.add("mod_" + module));
        ids.addAll(List.of("sec_", "world_0", "assign_0", "tier_small"));
        for (ConfigSearch.Option option : shippedOptions(true)) {
            int dot = option.key().indexOf('.');
            if (dot > 0) {
                String section = option.key().substring(0, dot);
                ids.add("sec_" + section);
                for (String code : List.of("en", "es")) {
                    if (!Translator.bundled(code).containsKey("config_sections." + section)) {
                        missing.add(code + " section " + section);
                    }
                }
            }
        }
        ids.stream().filter(id -> DialogIcons.FALLBACK.equals(DialogIcons.of(new DialogButton(id, Component.text("x"), null, null)))
            || picture(id) == null).forEach(missing::add);
        assertEquals(List.of(), missing.stream().distinct().toList());
    }

    @Test
    void searchFindsSettingsByKeyAndNameWithoutAccents() throws IOException {
        List<ConfigSearch.Option> all = shippedOptions(true);
        assertTrue(ConfigSearch.filter(all, "button width").stream().anyMatch(o -> o.key().equals("dialog.button_width")));
        assertTrue(ConfigSearch.filter(all, "ancho BOTON").stream().anyMatch(o -> o.key().equals("dialog.button_width")));
        assertTrue(ConfigSearch.filter(all, "zzzz-nothing").isEmpty());
        assertTrue(ConfigSearch.filter(all, "").isEmpty());
    }

    @Test
    void oldClientsGetNoPictureAndNewOnesTheRightAtlas() {
        assertNotNull(DialogSprites.sprite("minecraft:golden_shovel", 773));
        assertNull(DialogSprites.sprite("minecraft:not_an_item", -1));
        assertTrue(DialogSprites.decorated(Component.text().append(DialogSprites.sprite("minecraft:clock", -1)).build()));
    }
}
