package com.yuriscat.echowarrior.compat.item;

import com.yuriscat.echowarrior.config.TunerConfig;

/** Shared by authoritative combat and current-value tooltips. No artificial level cap. */
public final class EchoSkillScaling1201 {
    private EchoSkillScaling1201() { }

    public static double radius(double blocks) { return blocks * TunerConfig.value("skillReach"); }
    public static double legionArmor(int level) { return 12.0 + level * 0.1; }
    public static double legionRelease(int level) { return 1.0 + level / 100.0; }
    public static double cursePerEffect(int level) { return 1.0 + level / 100.0; }
    public static float bleedingDamage(double attack) { return (float)(1.0 + Math.max(0.0, attack) * 0.1); }
    public static double conePenetration(int level) { return 0.35 + level * 0.005; }
    public static double conePierceChance(int level) { return 0.25 + level * 0.005; }
    public static double remainingArmor(double penetration) { return Math.max(0.0, 1.0 - penetration); }
    public static double penetrationDamage(double penetration) { return 1.0 + Math.max(0.0, penetration - 1.0); }

    public static double vikingPlunderChance(double attack) { return 0.03 + 0.06 * attack / (attack + 14.0); }
    public static double vikingPlunderChance(double attack, boolean previouslyPlundered) {
        double chance = vikingPlunderChance(attack);
        return previouslyPlundered ? chance / 8 : chance;
    }
    public static int vikingArmorBreak(double attack) { return net.minecraft.util.Mth.clamp((int)Math.floor(2.0 + attack * 0.30), 2, 255); }
    public static float vikingLeapDamage(double attack) { return (float)(attack * 1.25); }
    public static final int VIKING_RUSH_DURATION_TICKS = 40;
    public static double vikingRushSpeedBonus(long ticksRemaining) {
        double fraction = net.minecraft.util.Mth.clamp(ticksRemaining, 0, VIKING_RUSH_DURATION_TICKS) / (double)VIKING_RUSH_DURATION_TICKS;
        return 0.8 * fraction * fraction;
    }
    public static float vikingHookDamage(double attack) { return (float)(attack * 0.75); }
    public static float vikingSweepDamage(double attack) { return (float)(attack * 0.35); }
}
