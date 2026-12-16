package com.arkam.companion.voice;

/** Only accept one ordinary number. Contact entries can contain service codes or post-dial digits. */
final class PhoneNumber {
    private PhoneNumber() { }

    static String clean(String number) {
        if (number == null) {
            return null;
        }
        String digits = number.replaceAll("[\\s().-]", "");
        return digits.matches("\\+?[0-9]{3,31}") ? digits : null;
    }
}
