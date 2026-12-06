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
package dev.zellys.guard.module;

import dev.zellys.guard.common.boot.BootReport;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

public final class ModuleRegistry {
    private final Consumer<String> warn;
    private final Translator translator;
    private final Map<String, GuardModule> modules = new LinkedHashMap<>();
    private final Map<String, Boolean> wanted = new LinkedHashMap<>();
    private final List<GuardModule> running = new ArrayList<>();

    public ModuleRegistry(Consumer<String> warn, Translator translator) {
        this.warn = warn;
        this.translator = translator;
    }

    public void add(GuardModule module, boolean enabled) {
        modules.put(module.id(), module);
        wanted.put(module.id(), enabled);
    }

    public List<BootReport.Module> enableAll() {
        List<BootReport.Module> report = new ArrayList<>();
        for (GuardModule module : modules.values()) {
            if (!wanted.get(module.id())) {
                report.add(new BootReport.Module(module.id(), BootReport.State.DISABLED, 0L));
                continue;
            }
            long start = System.nanoTime();
            try {
                module.enable();
                running.add(module);
                report.add(new BootReport.Module(module.id(), BootReport.State.LOADED, (System.nanoTime() - start) / 1_000_000));
            } catch (RuntimeException | LinkageError e) {
                warn.accept(translator.get(TranslationKey.BOOT_MODULE_FAILED, module.id()) + ": " + e);
                report.add(new BootReport.Module(module.id(), BootReport.State.FAILED, 0L));
            }
        }
        return report;
    }

    public void disableAll() {
        for (int i = running.size() - 1; i >= 0; i--) {
            try {
                running.get(i).disable();
            } catch (RuntimeException e) {
                warn.accept(running.get(i).id() + ": " + e);
            }
        }
        running.clear();
    }

    public void reloadAll() {
        for (GuardModule module : running) {
            try {
                module.reload();
            } catch (RuntimeException e) {
                warn.accept(module.id() + ": " + e);
            }
        }
    }

    public void syncWantedModules(Map<String, Boolean> newWanted) {
        if (newWanted == null) {
            return;
        }
        for (Map.Entry<String, Boolean> entry : newWanted.entrySet()) {
            String id = entry.getKey();
            boolean want = Boolean.TRUE.equals(entry.getValue());
            boolean isRunning = isEnabled(id);
            wanted.put(id, want);
            if (want && !isRunning) {
                GuardModule mod = modules.get(id);
                if (mod != null) {
                    try {
                        mod.enable();
                        running.add(mod);
                    } catch (RuntimeException | LinkageError e) {
                        warn.accept(translator.get(TranslationKey.BOOT_MODULE_FAILED, id) + ": " + e);
                    }
                }
            } else if (!want && isRunning) {
                GuardModule mod = modules.get(id);
                if (mod != null) {
                    try {
                        mod.disable();
                        running.remove(mod);
                    } catch (RuntimeException e) {
                        warn.accept(id + ": " + e);
                    }
                }
            } else if (want && isRunning) {
                GuardModule mod = modules.get(id);
                if (mod != null) {
                    try {
                        mod.reload();
                    } catch (RuntimeException e) {
                        warn.accept(id + ": " + e);
                    }
                }
            }
        }
    }

    public boolean isEnabled(String id) {
        return running.stream().anyMatch(m -> m.id().equals(id));
    }

    public List<String> loaded() {
        return new ArrayList<>(modules.keySet());
    }

    public Optional<GuardModule> get(String id) {
        return Optional.ofNullable(modules.get(id));
    }
}