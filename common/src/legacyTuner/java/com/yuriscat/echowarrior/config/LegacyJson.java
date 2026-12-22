package com.yuriscat.echowarrior.config;

/** Gson 2.10 accepts mixed-case keywords, raw controls and two non-JSON escapes even in non-lenient mode. */
final class LegacyJson {
    private LegacyJson() {}

    static void requireStrict(String json) {
        boolean quoted = false;
        for (int i = 0; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c == '"') quoted = !quoted;
            else if (quoted && c == '\\') {
                if (++i == json.length() || "\"\\/bfnrtu".indexOf(json.charAt(i)) < 0)
                    throw new IllegalArgumentException("Invalid escape in JSON");
            } else if (quoted ? c < 0x20 : c >= 'A' && c <= 'Z'
                    && !(c == 'E' && i > 0 && Character.isDigit(json.charAt(i - 1)))) {
                throw new IllegalArgumentException("Invalid character in JSON");
            }
        }
    }
}
