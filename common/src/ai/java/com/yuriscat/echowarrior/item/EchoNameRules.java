package com.yuriscat.echowarrior.item;

/** Names are counted in code points, independently of the packet's UTF-16 limit. */
public final class EchoNameRules {
    public static final int MAX_CHARS = 32;
    private EchoNameRules() {}

    public static boolean valid(String name) {
        return withinLimit(name) && allowedCharacters(name);
    }

    /** Null rejects the edit. An empty string deliberately clears a name. */
    public static String normalizeSubmission(String text) {
        if (!allowedCharacters(text)) return null;
        String name = text.strip();
        return withinLimit(name) ? name : null;
    }

    private static boolean withinLimit(String name) {
        return name.codePointCount(0, name.length()) <= MAX_CHARS;
    }

    private static boolean allowedCharacters(String name) {
        return name.codePoints().noneMatch(c -> c == 167 || Character.isISOControl(c)
                || c >= 0xd800 && c <= 0xdfff || c >= 0x2028 && c <= 0x202e || c >= 0x2066 && c <= 0x2069);
    }
}
