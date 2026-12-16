package com.arkam.companion.voice;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class PhoneNumberTest {
    @Test public void keepsInternationalPrefixAndStripsFormatting() {
        assertEquals("+15551234567", PhoneNumber.clean("+1 (555) 123-4567"));
        assertEquals("0123456", PhoneNumber.clean("012.3456"));
    }

    @Test public void rejectsCodesUrisAndMultipleRecipients() {
        assertNull(PhoneNumber.clean(null));
        for (String input : new String[] {"", "+", "12", "*123#", "1234,12", "1234;7654",
                "tel:1234", "12+345", "123?body=text", "12345678901234567890123456789012"}) {
            assertNull(input, PhoneNumber.clean(input));
        }
    }
}
