package com.arkam.companion.dialer;

/** The manual watch keypad's wire format. Never accept a URI or arbitrary intent. */
final class DialNumber {
    static final int MAX_LENGTH = 31;

    private DialNumber() { }

    /** Contacts may include display formatting. Never turn a URI or a
     * post-dial sequence into a different phone number by stripping it. */
    static String fromContact(String raw) {
        if (raw == null) {
            return null;
        }
        StringBuilder number = new StringBuilder();
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (Character.isSpaceChar(c) || c == '-' || c == '(' || c == ')' || c == '.') {
                continue;
            }
            int digit = Character.digit(c, 10);
            number.append(digit >= 0 ? (char) ('0' + digit) : c);
        }
        String dialable = number.toString();
        return isValid(dialable) ? dialable : null;
    }

    static boolean isValid(String number) {
        if (number == null || number.isEmpty() || number.length() > MAX_LENGTH) {
            return false;
        }
        boolean digit = false;
        for (int i = 0; i < number.length(); i++) {
            char c = number.charAt(i);
            if (c >= '0' && c <= '9') {
                digit = true;
            } else if (c != '*' && c != '#' && !(c == '+' && i == 0)) {
                return false;
            }
        }
        return digit;
    }
}
