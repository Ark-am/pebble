package com.arkam.companion.voice;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** A choice is valid once, only on the requesting watch, for five minutes. */
final class PendingChoices {
    static final long TIMEOUT_MS = 5 * 60 * 1000;

    static final class Selection {
        final Contact contact;
        final int kind;
        // For drafts only. Never retain an entire transcript or address book.
        final String draftBody;

        Selection(Contact contact, int kind, String draftBody) {
            this.contact = contact;
            this.kind = kind;
            this.draftBody = draftBody;
        }
    }

    private static final class Offer {
        final List<Selection> rows;
        final long expiresAt;

        Offer(List<Selection> rows, long now) {
            this.rows = rows;
            this.expiresAt = now + TIMEOUT_MS;
        }
    }

    private final Map<String, Offer> offers = new HashMap<>();

    synchronized void offer(String watch, List<Selection> rows, long now) {
        offers.put(watch, new Offer(rows, now));
    }

    synchronized Selection take(String watch, int index, long now) {
        Offer offer = offers.remove(watch);
        if (offer == null || now >= offer.expiresAt || index < 0 || index >= offer.rows.size()) {
            return null;
        }
        return offer.rows.get(index);
    }

    synchronized void discard(String watch) {
        offers.remove(watch);
    }

    synchronized void expire(long now) {
        offers.values().removeIf(offer -> now >= offer.expiresAt);
    }

    synchronized void clear() {
        offers.clear();
    }
}
