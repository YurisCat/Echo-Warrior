package com.yuriscat.echowarrior.config;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** Run against the actual packaged reader and the Gson supplied by each game version. */
public final class TunerJsonEdgeTest {
    private static final String DEFAULTS = TunerJson.exportSettings(Map.of());
    private static int checks;

    private static void check(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
        checks++;
    }

    private static String replace(String key, String before, String after) {
        String token = "\"" + key + "\": " + before;
        if (DEFAULTS.indexOf(token) < 0 || DEFAULTS.indexOf(token) != DEFAULTS.lastIndexOf(token))
            throw new AssertionError("Fixture does not contain one " + token);
        return DEFAULTS.replace(token, "\"" + key + "\": " + after);
    }

    private static void rejected(String json, String label) {
        try {
            TunerJson.importSettings(json);
        } catch (IllegalArgumentException expected) {
            checks++;
            return;
        }
        throw new AssertionError("Accepted malformed JSON: " + label);
    }

    private static void keywords(String key, String before, String keyword) {
        TunerJson.importSettings(replace(key, before, keyword));
        checks++;
        for (int mask = 1; mask < (1 << keyword.length()); mask++) {
            char[] letters = keyword.toCharArray();
            for (int i = 0; i < letters.length; i++)
                if ((mask & (1 << i)) != 0) letters[i] = Character.toUpperCase(letters[i]);
            String invalid = new String(letters);
            rejected(replace(key, before, invalid), invalid);
        }
    }

    public static void main(String[] args) {
        keywords("assistXP", "false", "true");
        keywords("assistXP", "false", "false");
        keywords("roman_legionary.attack", "null", "null");
        for (String bad : new String[]{"\"true\"", "0", "[]", "null", "{}", "true/*ignored*/", "true//ignored\n"})
            rejected(replace("assistXP", "false", bad), "boolean " + bad);
        for (String bad : new String[]{"\"Brief\"", "\"BRIEF\"", "\"party\"", "\"brief\\'\"", "1", "brief"})
            rejected(replace("pvpStyle", "\"brief\"", bad), "option " + bad);
        check(TunerJson.importSettings(replace("pvpStyle", "\"brief\"", "\"bri\\u0065f\"")).isEmpty(), "Unicode escape");
        check(TunerJson.importSettings("\ufeff" + DEFAULTS).isEmpty(), "UTF-8 BOM");
        check(TunerJson.importSettings(DEFAULTS.replace("\"attack\": 1", "\"\\u0061ttack\": 1")).isEmpty(), "escaped key");
        rejected(replace("attack", "1", "1, \"\\u0061ttack\": 2"), "duplicate escaped key");
        rejected(replace("maxLevel", "100", "101, \"maxLevel\": 100"), "duplicate field");
        rejected(DEFAULTS + DEFAULTS, "multiple documents");
        rejected(DEFAULTS.stripTrailing().replace("\n}", ",\n}"), "trailing comma");
        rejected(DEFAULTS.replace("\"assistXP\"", "'assistXP'"), "single quotes");
        for (String invalid : new String[]{"\\'", "\\\n", "\\x31", "\\u000G", "\\u42", "\\U0045", "\\0"})
            invalidString(invalid, "invalid escape " + invalid);
        for (int i = 0; i < 32; i++) invalidString(Character.toString(i), "raw control " + i);
        var valid = TunerJson.parseObject("{\"name\":\"TRUE E \\\\ \\\" \\t \\b \\f \\/ \\n \\r \\u0000 说明\"}");
        check(valid.get("name").getAsString().equals("TRUE E \\ \" \t \b \f / \n \r \0 说明"), "valid quoted text and escapes");

        for (String number : new String[]{"1e2", "1E+2", "1000.0E-1", "100.00000000", "0.01E4"})
            check(TunerJson.importSettings(replace("maxLevel", "100", number)).isEmpty(), "valid exponent " + number);
        for (String number : new String[]{"1e", "1E+", "1.e2", "+100", "0100", "0x64", "100.", ".1", "100_000",
                "NaN", "-Infinity", "Infinity", "\"100\"", "-1", "0", "1.01", "1000001", "1e309", "1E-500",
                "1E2147483648", "1000000.00000000000001", "0.9999999999999999999999"})
            rejected(replace("maxLevel", "100", number), "integer " + number);
        for (String number : new String[]{"1e-5", "0.00009", "0.000100000000000000000001", "0.12345", "100.0001"})
            rejected(replace("attack", "1", number), "multiplier " + number);
        for (String number : new String[]{"0.0001", "1E-4", "0.0001000000000"})
            check(TunerJson.importSettings(replace("attack", "1", number)).equals(Map.of("attack", .0001)), "minimum " + number);
        for (String number : new String[]{"1e-500", "1000.00000000000000000001", "42.000000000000000001"})
            rejected(replace("armorInheritance", "50", number), "percentage " + number);
        var values = new HashMap<String, Double>();
        for (var key : TunerSchema.KEYS) values.put(key.name(), key.field().max());
        values.put("attack", .0001);
        values.put("roman_legionary.attack", 1.0);
        values.put("armorInheritance", 42.123456789);
        check(TunerJson.importSettings(TunerJson.exportSettings(values)).equals(TunerSchema.normalize(values)),
                "maximum values, pinned hero and legacy percentage precision");
        int space = TunerJson.MAX_BYTES - DEFAULTS.getBytes(StandardCharsets.UTF_8).length;
        check(TunerJson.importSettings(" ".repeat(space) + DEFAULTS).isEmpty(), "maximum file");
        rejected(" ".repeat(space + 1) + DEFAULTS, "oversized file");
        System.out.println("TUNER JSON EDGES PASSED checks=" + checks);
    }

    private static void invalidString(String content, String label) {
        // Parse as a free-form string. A schema/choice rejection would hide a permissive tokenizer.
        try {
            TunerJson.parseObject("{\"memo\":\"" + content + "\"}");
        } catch (IllegalArgumentException expected) {
            checks++;
            return;
        }
        throw new AssertionError("Accepted " + label);
    }
}
