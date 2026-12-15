package com.arkam.pebblevoicecommands;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** The names offered on the watch's "Which one?" list. Plain Java, for unit tests. */
final class Choices {
    // Must match CHOICE_MAX in the watch app's main.c.
    static final int MAX = 6;
    // Two lines of a list row.
    static final int MAX_NAME_BYTES = 40;

    private Choices() {
    }

    /**
     * @return the first names, shortened to fit a row, as many as fit the
     *         watch's buffer when sent one per line
     */
    static List<String> fit(List<String> names) {
        List<String> fitted = new ArrayList<>();
        int bytes = 0;
        for (String name : names) {
            if (fitted.size() == MAX) {
                break;
            }
            String row = WatchText.fit(name, MAX_NAME_BYTES);
            // Each name after the first also needs its line break.
            int size = row.getBytes(StandardCharsets.UTF_8).length + (fitted.isEmpty() ? 0 : 1);
            if (row.isEmpty() || bytes + size > WatchText.MAX_TRANSCRIPT_BYTES) {
                break;
            }
            fitted.add(row);
            bytes += size;
        }
        return fitted;
    }

    /** "Sam Lee or Sam Park", or the first three of a longer list. */
    static String describe(List<String> names) {
        int shown = Math.min(3, names.size());
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < shown; i++) {
            text.append(i == 0 ? "" : i == shown - 1 ? " or " : ", ").append(names.get(i));
        }
        return text.toString();
    }
}
