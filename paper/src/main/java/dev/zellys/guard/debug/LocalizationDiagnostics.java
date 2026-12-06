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
package dev.zellys.guard.debug;

import dev.zellys.guard.ZellysGuard;
import dev.zellys.guard.common.debug.DiagnosticResult;
import dev.zellys.guard.common.translation.TranslationKey;
import dev.zellys.guard.common.translation.Translator;
import java.util.ArrayList;
import java.util.List;

public final class LocalizationDiagnostics implements DiagnosticGroup {
    @Override
    public String id() {
        return "localization";
    }

    @Override
    public List<DiagnosticResult> run(ZellysGuard plugin) {
        List<DiagnosticResult> r = new ArrayList<>();
        Translator t = plugin.translator();
        if (t == null) {
            r.add(DiagnosticResult.fail(id(), "translator_present", "Translator is null"));
            return r;
        }
        r.add(DiagnosticResult.pass(id(), "translator_present"));

        int missing = 0;
        for (TranslationKey key : TranslationKey.values()) {
            String val = t.get(key);
            if (val == null || val.isBlank()) {
                missing++;
            }
        }
        if (missing == 0) {
            r.add(DiagnosticResult.pass(id(), "all_keys_resolved"));
        } else {
            r.add(DiagnosticResult.fail(id(), "all_keys_resolved", missing + " keys empty"));
        }
        return r;
    }
}
