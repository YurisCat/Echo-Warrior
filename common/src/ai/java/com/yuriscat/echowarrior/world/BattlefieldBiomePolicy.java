package com.yuriscat.echowarrior.world;

/** Fallback for biome mods that do not supply our explicit battlefield tag. */
public final class BattlefieldBiomePolicy {
    private BattlefieldBiomePolicy() {}

    public static boolean additionalLand(String namespace, boolean overworld, boolean ocean, boolean river) {
        return !namespace.equals("minecraft") && overworld && !ocean && !river;
    }
}
