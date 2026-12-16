package com.arkam.companion.dialer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class DialerDataTest {
    @Test public void retainsOnlyTheLastFiftyDialsWithUniqueIds() {
        List<RecentCalls.Entry> recent = new ArrayList<>();
        for (int dial = 1; dial <= 53; dial++) {
            RecentCalls.prepend(recent, 1000L - dial, "555" + dial);
        }
        assertEquals(50, recent.size());
        for (int i = 0; i < recent.size(); i++) {
            assertEquals("555" + (53 - i), recent.get(i).number);
            assertEquals(999L + 52 - i, recent.get(i).id);
        }
    }

    @Test public void recentRowsKeepStableIdsInInsertionOrderWhenTheClockMovesBack() {
        Map<String, String> records = new HashMap<>();
        records.put("1800000000000", "1800000000000:+12025550123");
        records.put("1800000000001", "1700000000000:012345");
        List<RecentCalls.Entry> recent = RecentCalls.decode(records);
        assertEquals(2, recent.size());
        assertEquals(1800000000001L, recent.get(0).id);
        assertEquals(1700000000000L, recent.get(0).timestamp);
        assertEquals("012345", recent.get(0).number);
        assertEquals("+12025550123", recent.get(1).number);
    }

    @Test public void malformedHistoryCannotBecomeDialTargets() {
        Map<String, Object> records = new HashMap<>();
        records.put("1", "1234:tel:1234");
        records.put("2", "1234:");
        records.put("3", "bad:1234");
        records.put("4", 45);
        records.put("5", "1234:1\n2");
        records.put("not a row", "1234:1");
        records.put("0", "1234:123");
        records.put("6", "123");
        assertEquals(0, RecentCalls.decode(records).size());
    }

    @Test public void watchFieldsCannotInjectRowsOrSplitUtf8Characters() {
        assertEquals("A B C D", DialerHandler.field("A\u001eB\u001fC\nD"));
        String twentyEight = "1234567890123456789012345678";
        assertEquals(twentyEight, DialerHandler.field(twentyEight + "🙂"));
        assertEquals(twentyEight + "ঈ", DialerHandler.field(twentyEight + "ঈx"));
    }
}
