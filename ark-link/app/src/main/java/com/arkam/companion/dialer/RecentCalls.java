package com.arkam.companion.dialer;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Private history of numbers handed to Android by Phone Dialer. An entry means
 * dialing was requested, not that the other party answered. No contact names,
 * photos, incoming calls, Phone Voice Commands or system history are stored.
 * Clear from the phone UI with {@link #clear(Context)}.
 */
public final class RecentCalls {
    static final int MAX_CALLS = 50;
    private static final String STORE = "dialer_recent_calls";

    static final class Entry {
        final long id;
        final long timestamp;
        final String number;

        Entry(long id, long timestamp, String number) {
            this.id = id;
            this.timestamp = timestamp;
            this.number = number;
        }
    }

    private RecentCalls() { }

    private static SharedPreferences store(Context context) {
        return context.getSharedPreferences(STORE, Context.MODE_PRIVATE);
    }

    public static synchronized void clear(Context context) {
        store(context).edit().clear().apply();
    }

    static synchronized void record(Context context, String number) {
        SharedPreferences prefs = store(context);
        List<Entry> entries = decode(prefs.getAll());
        prepend(entries, System.currentTimeMillis(), number);
        SharedPreferences.Editor edit = prefs.edit().clear();
        for (Entry entry : entries) {
            edit.putString(Long.toString(entry.id), entry.timestamp + ":" + entry.number);
        }
        edit.apply();
    }

    static void prepend(List<Entry> entries, long now, String number) {
        // IDs are stable when a list moves. A stale selection of an evicted
        // row must never resolve to the new row in the same position.
        long id = entries.isEmpty() ? now : Math.max(now, entries.get(0).id + 1);
        entries.add(0, new Entry(id, now, number));
        if (entries.size() > MAX_CALLS) {
            entries.subList(MAX_CALLS, entries.size()).clear();
        }
    }

    static List<Entry> load(Context context) {
        return decode(store(context).getAll());
    }

    static String numberFor(Context context, long id) {
        for (Entry entry : load(context)) {
            if (entry.id == id) {
                return entry.number;
            }
        }
        return null;
    }

    static List<Entry> decode(Map<String, ?> records) {
        List<Entry> entries = new ArrayList<>();
        for (Map.Entry<String, ?> record : records.entrySet()) {
            if (!(record.getValue() instanceof String)) {
                continue;
            }
            String value = (String) record.getValue();
            int separator = value.indexOf(':');
            if (separator < 1) {
                continue;
            }
            try {
                long id = Long.parseLong(record.getKey());
                long time = Long.parseLong(value.substring(0, separator));
                String number = value.substring(separator + 1);
                if (id > 0 && time > 0 && DialNumber.isValid(number)) {
                    entries.add(new Entry(id, time, number));
                }
            } catch (NumberFormatException ignored) {
                // Skip a corrupt record rather than making a different number callable.
            }
        }
        entries.sort(Comparator.comparingLong((Entry row) -> row.id).reversed());
        return entries;
    }
}
