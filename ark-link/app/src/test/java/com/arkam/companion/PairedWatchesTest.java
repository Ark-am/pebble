package com.arkam.companion;

import org.junit.Test;
import static org.junit.Assert.*;

public class PairedWatchesTest {
    @Test public void oneWatchGoesStraightToAndroidConfirmationByAddress() {
        PairedWatches watches = new PairedWatches();
        watches.add("Soundcore headphones", "00:00:00:00:00:01");
        watches.add("My PEBBLE Time", "00:00:00:00:00:02");
        assertEquals("00:00:00:00:00:02", watches.suggestedAddress());
    }

    @Test public void customPrefixDoesNotHideAPebbleFromDiscovery() {
        PairedWatches watches = new PairedWatches();
        watches.add("MyPebble-2", "00:00:00:00:00:01");
        assertEquals("00:00:00:00:00:01", watches.suggestedAddress());
    }

    @Test public void severalWatchesComeFirstAndKeepTheirOwnAddresses() {
        PairedWatches watches = new PairedWatches();
        watches.add("Car", "00:00:00:00:00:01");
        watches.add("core 2 Duo", "00:00:00:00:00:02");
        watches.add("Pebble-1234", "00:00:00:00:00:03");
        assertNull(watches.suggestedAddress());
        assertArrayEquals(new String[]{"core 2 Duo", "Pebble-1234", "Car"}, watches.labels());
        assertEquals("00:00:00:00:00:02", watches.address(0));
        assertEquals("00:00:00:00:00:03", watches.address(1));
        assertEquals("00:00:00:00:00:01", watches.address(2));
    }

    @Test public void renamedAndUnnamedDevicesRemainAvailableForManualSelection() {
        PairedWatches watches = new PairedWatches();
        assertNull(watches.suggestedAddress());
        watches.add("Weekend", "00:00:00:00:00:01");
        assertNull(watches.suggestedAddress());
        watches.add(null, "00:00:00:00:00:02");
        watches.add(" ", "00:00:00:00:00:03");
        assertArrayEquals(new String[]{"Weekend", "00:00:00:00:00:02", "00:00:00:00:00:03"}, watches.labels());
    }

    @Test public void identicalWatchNamesCanBeDistinguished() {
        PairedWatches watches = new PairedWatches();
        watches.add("Pebble", "00:00:00:00:00:01");
        watches.add("Pebble", "00:00:00:00:00:02");
        assertNull(watches.suggestedAddress());
        String[] labels = watches.labels();
        assertNotEquals(labels[0], labels[1]);
        assertTrue(labels[1].contains("00:02"));
    }
}
