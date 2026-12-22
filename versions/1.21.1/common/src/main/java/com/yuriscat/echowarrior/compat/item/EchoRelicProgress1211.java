package com.yuriscat.echowarrior.compat.item;

import com.yuriscat.echowarrior.compat.EchoHeroType1211;

import com.yuriscat.echowarrior.config.TunerConfig;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

public final class EchoRelicProgress1211 {
    public static int maxLevel() { return EchoProgressionConfig1211.maxLevel(); }
    private static final String LEVEL_KEY = "EchoWarriorLevel";
    private static final String EXPERIENCE_KEY = "EchoWarriorExperience";

    private EchoRelicProgress1211() {
    }

    public static void applyDeathPenalty(ItemStack relic, int mode) {
        if (mode == 0 || relic.isEmpty()) return;
        // Never replace a higher stored level with the current server's lower display cap.
        int level = storedLevel(relic);
        CustomData.update(DataComponents.CUSTOM_DATA, relic, tag -> {
            tag.putInt(EXPERIENCE_KEY, 0);
            if (mode == 2) tag.putInt(LEVEL_KEY, Math.max(1, level - 1));
        });
    }

    public static int storedLevel(ItemStack relic) {
        int stored = relic.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                .copyTag()
                .getInt(LEVEL_KEY);
        return Math.max(1, stored);
    }

    public static int level(ItemStack relic) {
        return Math.min(storedLevel(relic), maxLevel());
    }

    public static int experience(ItemStack relic) {
        if (level(relic) >= maxLevel()) {
            return 0;
        }
        // Lowering the XP price never deletes earned progress. The next award settles any surplus.
        return Math.max(0, relic.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                .copyTag().getInt(EXPERIENCE_KEY));
    }

    public static int experienceNeeded(int level) {
        return level >= maxLevel() ? 0 : experienceCost(Math.max(1, level), xpRate());
    }

    // Use fixed point for the tuner's four decimal places, including exact half-way values.
    private static long xpRate() { return Math.round(TunerConfig.value("xpNeed") * 10_000); }

    private static int experienceCost(int level, long rate) {
        return (int)Math.max(1L, ((15L + 2L * level) * rate + 5_000) / 10_000);
    }

    public static double maximumHealth(EchoHeroType1211 heroType, int level) {
        return heroType.baseMaximumHealth() * growthMultiplier(level, "hpGrowth") * TunerConfig.value(heroType, "health");
    }

    public static double attackDamage(EchoHeroType1211 heroType, int level) {
        return heroType.baseAttackDamage() * growthMultiplier(level, "attackGrowth") * TunerConfig.value(heroType, "attack");
    }

    public static double armor(EchoHeroType1211 heroType, int level) {
        return heroType.baseArmor() * TunerConfig.value(heroType, "armor")
                + (Math.min(maxLevel(), Math.max(level, 1)) - 1) * TunerConfig.value("armorGrowth");
    }

    private static double growthMultiplier(int level, String growth) {
        int clamped = Math.min(maxLevel(), Math.max(level, 1));
        return 1.0 + (clamped - 1.0) / 29.0 * TunerConfig.value(growth);
    }

    public static ProgressResult addExperience(ItemStack relic, int amount) {
        int oldLevel = level(relic);
        int oldExperience = experience(relic);
        if (amount <= 0 || oldLevel >= maxLevel()) {
            return new ProgressResult(oldLevel, oldLevel, oldExperience, oldExperience, 0);
        }

        int newLevel = oldLevel;
        long newExperience = (long) oldExperience + amount;
        int maximum = maxLevel();
        long rate = xpRate();
        while (newLevel < maximum) {
            int needed = experienceCost(newLevel, rate);
            if (newExperience < needed) {
                break;
            }
            newExperience -= needed;
            newLevel++;
        }
        if (newLevel >= maximum) {
            newLevel = maximum;
            newExperience = 0;
        }

        int finalLevel = newLevel;
        int finalExperience = (int) newExperience;
        CustomData.update(DataComponents.CUSTOM_DATA, relic, tag -> {
            tag.putInt(LEVEL_KEY, finalLevel);
            tag.putInt(EXPERIENCE_KEY, finalExperience);
        });
        return new ProgressResult(oldLevel, newLevel, oldExperience, finalExperience, newLevel - oldLevel);
    }

    public record ProgressResult(
            int oldLevel,
            int newLevel,
            int oldExperience,
            int newExperience,
            int levelsGained
    ) {
    }
}
