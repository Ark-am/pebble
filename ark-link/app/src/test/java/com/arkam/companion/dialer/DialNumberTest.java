package com.arkam.companion.dialer;

import org.junit.Test;
import static org.junit.Assert.*;

public class DialNumberTest {
    @Test public void acceptsLocalInternationalAndServiceNumbers() {
        for (String number : new String[] { "01712345678", "+8801712345678", "*123#", "1234567890123456789012345678901" }) {
            assertTrue(number, DialNumber.isValid(number));
        }
    }

    @Test public void rejectsEmptyMalformedAndOversizedRequests() {
        for (String number : new String[] { null, "", "+", "*#", "12+34", "++123", "tel:123",
                "123\n", "1;2", "123 abc", "١٢٣", "12345678901234567890123456789012" }) {
            assertFalse(number, DialNumber.isValid(number));
        }
    }

    @Test public void convertsOnlyDisplayFormattingForContacts() {
        assertEquals("+12025550123", DialNumber.fromContact("+1 (202) 555-0123"));
        assertEquals("+88017", DialNumber.fromContact("+৮৮০\u00a0১৭"));
        for (String number : new String[] {null, "tel:123", "+1 23 ext 4", "123,345",
                "234;1", "1\n2", "12+34", "12345678901234567890123456789012"}) {
            assertNull(number, DialNumber.fromContact(number));
        }
    }
}
