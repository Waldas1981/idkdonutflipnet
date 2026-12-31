/*
 * Adapted from ControlF SearchQuery, Copyright (c) 2026 ItMeCasey.
 * SPDX-License-Identifier: MIT
 * See META-INF/licenses/ControlF-MIT.txt.
 */
package com.donutsmp.client;

import java.util.List;
import java.util.Locale;

/** Matches local module metadata; does not query inventories, the game world, or the network. */
record ModuleQuery(List<String> terms) {
    static ModuleQuery parse(String query) {
        String text = query == null || query.isBlank() ? "" : query.strip().toLowerCase(Locale.ROOT);
        return new ModuleQuery(text.isEmpty() ? List.of() : List.of(text.split("(?U)\\s+")));
    }

    boolean isEmpty() { return terms.isEmpty(); }

    boolean matches(Module module, boolean enabled) {
        String display = (module.title + " " + module.description + " " + module.group.name + " " + module.name().replace('_', ' ')).toLowerCase(Locale.ROOT);
        for (String term : terms) {
            if (term.startsWith("@")) {
                String category = term.substring(1);
                if (category.isEmpty() || !module.group.name.toLowerCase(Locale.ROOT).startsWith(category)) return false;
            } else if (term.startsWith("#")) {
                if (!switch (term) {
                    case "#enabled" -> enabled;
                    case "#disabled" -> !enabled;
                    case "#new" -> module.fresh;
                    default -> false;
                }) return false;
            } else if (!display.contains(term)) {
                return false;
            }
        }
        return true;
    }
}
