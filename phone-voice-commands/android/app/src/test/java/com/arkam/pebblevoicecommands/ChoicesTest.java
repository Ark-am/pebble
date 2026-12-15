package com.arkam.pebblevoicecommands;

import org.junit.Test;
import static org.junit.Assert.*;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class ChoicesTest {
    @Test public void keepsShortListsWhole() {
        assertEquals(Arrays.asList("Sam Lee", "Sam Park"), Choices.fit(Arrays.asList("Sam Lee", "Sam Park")));
    }

    @Test public void listsAtMostSix() {
        List<String> names = new ArrayList<>();
        for (int i = 1; i <= 9; i++) {
            names.add("John " + i);
        }
        assertEquals(names.subList(0, Choices.MAX), Choices.fit(names));
    }

    @Test public void shortensLongNamesAndKeepsOneLineEach() {
        String longName = String.join("", Collections.nCopies(60, "a"));
        List<String> fitted = Choices.fit(Arrays.asList(longName, "Sam\nLee"));
        assertEquals(Choices.MAX_NAME_BYTES, fitted.get(0).length());
        assertEquals("Sam Lee", fitted.get(1));
    }

    @Test public void fitsTheWatchBuffer() {
        // Six 40-byte names of 2-byte letters would need 245 bytes plus breaks.
        String wide = String.join("", Collections.nCopies(30, "é"));
        List<String> names = Collections.nCopies(6, wide);
        String joined = String.join("\n", Choices.fit(names));
        assertTrue(joined.getBytes(StandardCharsets.UTF_8).length <= WatchText.MAX_TRANSCRIPT_BYTES);
        assertEquals(6, Choices.fit(names).size());

        String wider = String.join("", Collections.nCopies(40, "€"));
        List<String> fitted = Choices.fit(Collections.nCopies(6, wider));
        assertTrue(String.join("\n", fitted).getBytes(StandardCharsets.UTF_8).length
                <= WatchText.MAX_TRANSCRIPT_BYTES);
        assertEquals(6, fitted.size());
    }

    @Test public void describesTheFirstThree() {
        assertEquals("Sam Lee or Sam Park", Choices.describe(Arrays.asList("Sam Lee", "Sam Park")));
        assertEquals("A, B or C", Choices.describe(Arrays.asList("A", "B", "C", "D")));
    }
}
