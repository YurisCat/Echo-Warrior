package com.yuriscat.echowarrior.compat.item;

import com.yuriscat.echowarrior.config.TunerSchema;

/** Server-owned level cap, with an override for the current remote connection. */
public final class EchoProgressionConfig1211 {
    private static final TunerSchema.Field LEVEL = TunerSchema.field("maxLevel");
    public static final int DEFAULT_MAX_LEVEL = (int)LEVEL.start();
    // Keeps fixed-point menu attributes and per-level XP representable as signed ints.
    public static final int HIGHEST_SUPPORTED_LEVEL = (int)LEVEL.max();
    private static volatile int localMaximum = DEFAULT_MAX_LEVEL;
    private static volatile int effectiveMaximum = DEFAULT_MAX_LEVEL;
    private EchoProgressionConfig1211() {}

    public static void applyLocalMaximum(int maximum) {
        receiveServerMaximum(maximum);
        localMaximum = maximum;
    }
    public static int maxLevel() { return effectiveMaximum; }
    public static int serverMaxLevel() { return localMaximum; }
    public static void receiveServerMaximum(int maximum) {
        if (maximum < LEVEL.min() || maximum > HIGHEST_SUPPORTED_LEVEL)
            throw new IllegalArgumentException("Invalid Echo progression maximum: " + maximum);
        effectiveMaximum = maximum;
    }
    public static void resetConnection() { effectiveMaximum = localMaximum; }
}
