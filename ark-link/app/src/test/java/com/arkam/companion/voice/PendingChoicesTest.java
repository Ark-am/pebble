package com.arkam.companion.voice;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

public class PendingChoicesTest {
    private final PendingChoices choices = new PendingChoices();
    private final PendingChoices.Selection call = new PendingChoices.Selection(
            new Contact("Sam Smith", false, Collections.emptyList()), Contact.KIND_WORK, null);
    private final PendingChoices.Selection draft = new PendingChoices.Selection(
            new Contact("Sam Lee", false, Collections.emptyList()), Contact.KIND_ANY, "Hello");

    @Test public void selectionCannotBeReplayedOrTransferred() {
        choices.offer("one", Arrays.asList(call, draft), 0);
        assertNull(choices.take("two", 1, 1));
        assertSame(draft, choices.take("one", 1, 2));
        assertNull(choices.take("one", 1, 3));
    }

    @Test public void eachWatchHasItsOwnOffer() {
        choices.offer("one", Collections.singletonList(call), 0);
        choices.offer("two", Collections.singletonList(draft), 1);
        choices.discard("one");
        assertNull(choices.take("one", 0, 2));
        assertSame(draft, choices.take("two", 0, 3));
    }

    @Test public void expiredOrOutOfBoundsCannotRun() {
        choices.offer("one", Collections.singletonList(call), 0);
        assertNull(choices.take("one", 0, PendingChoices.TIMEOUT_MS));
        choices.offer("one", Collections.singletonList(call), 0);
        assertNull(choices.take("one", 1, 0));
        assertNull(choices.take("one", 0, 1));
    }

    @Test public void timersRespectNewerOffersAndShutdownInvalidatesAll() {
        choices.offer("one", Collections.singletonList(call), 0);
        choices.offer("one", Collections.singletonList(draft), 50);
        choices.expire(PendingChoices.TIMEOUT_MS);
        assertSame(draft, choices.take("one", 0, PendingChoices.TIMEOUT_MS + 10));
        choices.offer("one", Collections.singletonList(call), 0);
        choices.clear();
        assertNull(choices.take("one", 0, 1));
    }
}
