package com.yuriscat.echowarrior.item;

import com.yuriscat.echowarrior.config.TunerJson;
import com.yuriscat.echowarrior.config.TunerSchema;
import java.math.BigDecimal;
import java.util.Map;

/** Percentages use the tuner's 0..1000 units. A menu sends the effective values, never a client draft. */
public final class EchoGearConfig {
    private EchoGearConfig() {}

    public static final class Settings {
        public final double armorInheritance, weaponDamageInheritance, weaponSpeedInheritance, accessoryEffect;
        public final String weaponAreaEffectMode;
        public final boolean equipmentEnchantments, modSpecialEffects;
        private final int combRegular, combLazy;

        public Settings(Map<String, Double> confirmed) {
            armorInheritance = value(confirmed, "armorInheritance");
            weaponDamageInheritance = value(confirmed, "weaponDamageInheritance");
            weaponSpeedInheritance = value(confirmed, "weaponSpeedInheritance");
            accessoryEffect = value(confirmed, "accessoryEffect");
            combRegular = discounted(100);
            combLazy = discounted(85);
            weaponAreaEffectMode = TunerJson.choice("weaponAreaEffectMode", (int)value(confirmed, "weaponAreaEffectMode"));
            equipmentEnchantments = value(confirmed, "equipmentEnchantments") == 1;
            modSpecialEffects = value(confirmed, "modSpecialEffects") == 1;
        }

        private static double value(Map<String, Double> settings, String id) {
            return settings.getOrDefault(id, TunerSchema.field(id).start());
        }

        public double armor() { return armorInheritance / 100; }
        public double weapon() { return weaponDamageInheritance / 100; }
        public double accessories() { return accessoryEffect / 100; }
        // Round down once after applying the exact decimal setting. A 300% comb costs 40%, not 39%.
        private int discounted(int base) {
            return Math.max(0, BigDecimal.valueOf(500).subtract(BigDecimal.valueOf(accessoryEffect))
                    .multiply(BigDecimal.valueOf(base)).divideToIntegralValue(BigDecimal.valueOf(500)).intValue());
        }
        public int combCostPercent(int base) {
            return base == 100 ? combRegular : base == 85 ? combLazy : discounted(base);
        }
        public double speed(double weaponRate) {
            // Extremely high configured penalties must not divide by zero or overflow an attack timer.
            return Math.max(0.05, 1 + (weaponRate / 1.6 - 1) * weaponSpeedInheritance / 100);
        }
    }

    private static volatile Settings local = new Settings(Map.of());
    private static volatile Settings remote;
    public static Settings get() {
        var connection = remote;
        return connection == null ? local : connection;
    }
    public static void applyLocal(Settings settings) { local = settings; }
    public static void applyRemote(Settings settings) { remote = settings; }
    public static void resetConnection() { remote = null; }
}
