package com.arkam.companion;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

/** A snapshot of Android's paired list, used only while choosing a device. */
final class PairedWatches {
    // Match renamed watches too, but don't suggest accessories such as Soundcore headphones.
    static final Pattern WATCH_NAME = Pattern.compile("(?i).*(pebble|\\bcore).*");
    private final List<String> names = new ArrayList<>();
    private final List<String> addresses = new ArrayList<>();
    private int matches;

    void add(String name, String address) {
        String label = name == null ? "" : name.trim();
        int index = names.size();
        if (WATCH_NAME.matcher(label).matches()) index = matches++;
        names.add(index, label.isEmpty() ? address : label);
        addresses.add(index, address);
    }

    String suggestedAddress() {
        return matches == 1 ? addresses.get(0) : null;
    }

    String[] labels() {
        String[] labels = names.toArray(new String[0]);
        for (int i = 0; i < labels.length; i++) {
            if (Collections.frequency(names, labels[i]) > 1) labels[i] += " · " + address(i);
        }
        return labels;
    }

    String address(int index) {
        return addresses.get(index);
    }
}
