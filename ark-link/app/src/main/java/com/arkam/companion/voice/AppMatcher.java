package com.arkam.companion.voice;

import java.util.List;
import java.util.Locale;

/** Picks the installed app whose name best matches a spoken one. */
final class AppMatcher {
    private AppMatcher() {
    }

    /** Refuse ambiguous launcher labels instead of opening whichever app Android listed first. */
    static int best(String spoken, List<String> labels) {
        String query = key(spoken);
        String joinedQuery = query.replace(" ", "");
        if (joinedQuery.length() < 2) {
            return -1;
        }

        int bestIndex = -1;
        int bestScore = 0;
        for (int i = 0; i < labels.size(); i++) {
            String label = key(labels.get(i));
            String joinedLabel = label.replace(" ", "");
            if (joinedLabel.isEmpty()) {
                continue;
            }

            int score;
            if (joinedLabel.equals(joinedQuery)) {
                score = 3;  // "you tube" and "YouTube"
            } else if (label.startsWith(query + " ") || label.equals("google " + query)
                    || query.equals("google " + label)) {
                score = 2;  // "maps" and "Google Maps"
            } else if (joinedQuery.length() >= 4 && joinedLabel.startsWith(joinedQuery)) {
                score = 1;  // "calc" and "Calculator"
            } else {
                continue;
            }

            if (score > bestScore) {
                bestIndex = i;
                bestScore = score;
            } else if (score == bestScore) {
                bestIndex = -1;
            }
        }
        return bestIndex;
    }

    private static String key(String text) {
        return text.toLowerCase(Locale.ROOT)
                .replace("'", "")
                .replaceAll("[^\\p{L}\\p{N}]+", " ")
                .trim();
    }
}
