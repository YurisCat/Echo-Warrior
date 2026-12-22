package com.yuriscat.echowarrior.item;

import com.yuriscat.echowarrior.ModItems;
import com.yuriscat.echowarrior.config.TunerConfig;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Runs against registered game items and the real transformed attribute classes. */
public final class EchoProgressionSelfTest {
    public static void run(ServerLevel level) {
        TunerConfig.withTestValues(Map.of(), () -> runDefaults(level));
    }

    private static void runDefaults(ServerLevel level) {
        com.yuriscat.echowarrior.menu.GrowthMenuSelfTest.run();
        int original = EchoProgressionConfig.maxLevel();
        try {
            EchoProgressionConfig.receiveServerMaximum(100);
            ItemStack relic = new ItemStack(ModItems.ROMAN_LEGIONARY_RELIC);
            check(EchoRelicProgress.level(relic) == 1, "initial level");
            EchoRelicProgress.addExperience(relic, 1304);
            check(EchoRelicProgress.level(relic) == 29 && EchoRelicProgress.experience(relic) == 72, "level 29 boundary");
            EchoRelicProgress.addExperience(relic, 1);
            check(EchoRelicProgress.level(relic) == 30 && EchoRelicProgress.experienceNeeded(30) == 75, "level 30 is not a cap");
            EchoRelicProgress.addExperience(relic, 75);
            check(EchoRelicProgress.level(relic) == 31, "continuous curve after 30");
            EchoRelicProgress.addExperience(relic, 10005);
            check(EchoRelicProgress.level(relic) == 100 && EchoRelicProgress.experience(relic) == 0, "11385 total XP to 100");
            net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, relic, tag -> { tag.putInt("EchoWarriorLevel", 100); tag.putInt("EchoWarriorExperience", 42); });
            EchoProgressionConfig.receiveServerMaximum(30);
            check(EchoRelicProgress.level(relic) == 30 && EchoRelicProgress.storedLevel(relic) == 100, "effective cap preserves cultivation");
            EchoRelicProgress.addExperience(relic, Integer.MAX_VALUE);
            EchoProgressionConfig.receiveServerMaximum(101);
            check(EchoRelicProgress.level(relic) == 100 && EchoRelicProgress.experience(relic) == 42, "lowered cap preserves within-level XP");
            for (int maximum : new int[]{1, 30, 100, 1000, 5000}) {
                EchoProgressionConfig.receiveServerMaximum(maximum);
                ItemStack fresh = new ItemStack(ModItems.ROMAN_LEGIONARY_RELIC);
                EchoRelicProgress.addExperience(fresh, 16);
                EchoRelicProgress.addExperience(fresh, Integer.MAX_VALUE);
                check(EchoRelicProgress.level(fresh) == maximum && EchoRelicProgress.experience(fresh) == 0, "overflow-safe XP at " + maximum);
            }
            EchoProgressionConfig.receiveServerMaximum(5000);
            for (var type : EchoHeroType.values()) {
                double health = type.baseMaximumHealth();
                double damage = type.baseAttackDamage();
                for (int value : new int[]{1, 30, 50, 70, 100, 1000, 5000}) {
                    check(Math.abs(EchoRelicProgress.maximumHealth(type, value) / health - (1 + (value - 1) / 29.0)) < 1e-8, "health curve");
                    check(Math.abs(EchoRelicProgress.attackDamage(type, value) / damage - (1 + (value - 1) / 29.0)) < 1e-8, "damage curve");
                }
            }
            var entity = com.yuriscat.echowarrior.ModEntities.ROMAN_LEGIONARY_ECHO.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            check(entity != null, "registered entity factory");
            entity.getAttribute(Attributes.MAX_HEALTH).setBaseValue(10000);
            entity.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(5000);
            check(entity.getMaxHealth() == 10000 && entity.getAttributeValue(Attributes.ATTACK_DAMAGE) == 5000, "Echo attributes exceed vanilla cap");
            entity.setHealth(7);
            entity.applyRelicState(relic, true);
            EchoProgressionConfig.receiveServerMaximum(30);
            entity.applyRelicState(relic, true);
            EchoProgressionConfig.receiveServerMaximum(5000);
            entity.applyRelicState(relic, true);
            check(entity.getHealth() == 7, "config decrease/increase and re-equip do not heal");
            checkTuner(level);
            // Non-Echo attribute instances retain their vanilla clamp.
            var ordinary = new net.minecraft.world.entity.ai.attributes.AttributeInstance(Attributes.MAX_HEALTH, ignored -> {});
            ordinary.setBaseValue(10000);
            check(ordinary.getValue() == 1024, "ordinary mob range unchanged");
            com.yuriscat.echowarrior.entity.behavior.EchoFollowSafetySelfTest.run(level);
            com.yuriscat.echowarrior.entity.SkillUpdateSelfTest.run(level);
            AccessoryGrowthSelfTest.run(level);
            org.slf4j.LoggerFactory.getLogger("echo_warrior").info("[EchoProgressionSelfTest] PASS cap, save preservation, XP overflow, six hero curves, tuner overrides and isolated attribute range");
        } finally { EchoProgressionConfig.receiveServerMaximum(original); }
    }

    private static void checkTuner(ServerLevel level) {
        int previousCap = EchoProgressionConfig.maxLevel();
        try {
            EchoProgressionConfig.receiveServerMaximum(1_000_000);
            var roman = EchoHeroType.ROMAN_LEGIONARY;
            var relic = new ItemStack(ModItems.ROMAN_LEGIONARY_RELIC);
            EchoRelicProgress.addExperience(relic, 16);
            TunerConfig.withTestValues(Map.ofEntries(
                    Map.entry("attack", 1.5), Map.entry("roman_legionary.attack", 2.0),
                    Map.entry("attackGrowth", 0.5), Map.entry("health", 0.5), Map.entry("hpGrowth", 2.0),
                    Map.entry("armor", 2.0), Map.entry("armorGrowth", 0.25), Map.entry("resist", 1.5),
                    Map.entry("attackSpeed", 2.0), Map.entry("move", 0.1234), Map.entry("reach", 1.3),
                    Map.entry("sight", 0.75), Map.entry("skillReach", 1.25), Map.entry("xpNeed", 0.5)), () -> {
                check(EchoRelicProgress.attackDamage(roman, 1) == 12.0, "hero override replaces shared value");
                check(EchoRelicProgress.attackDamage(EchoHeroType.AZTEC_WARRIOR, 1) == 12.0, "shared fallback");
                check(EchoRelicProgress.attackDamage(roman, 30) == 18.0, "damage growth excludes level one");
                check(EchoRelicProgress.maximumHealth(roman, 30) == 45.0, "health growth excludes level one");
                check(EchoRelicProgress.armor(roman, 30) == 23.25, "flat armor growth");
                check(EchoRelicProgress.armor(EchoHeroType.EGYPTIAN_ARCHER, 1) == 0.0, "zero armor baseline");
                check(EchoRelicState.attackIntervalTicks(relic) == 10, "attack cadence");
                check(roman.attackReach(10) == 13 && roman.attackReachSquared(10) == 169, "basic reach");
                check(roman.baseSight() == 12 && EchoHeroType.EGYPTIAN_ARCHER.baseSight() == 18, "sight");
                check(EchoSkillScaling.radius(4) == 5, "skill radius independent from basic reach");
                var entity = com.yuriscat.echowarrior.ModEntities.ROMAN_LEGIONARY_ECHO.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                check(entity != null, "tuned entity factory");
                entity.applyRelicState(relic, true);
                check(entity.getMaxHealth() == 15 && entity.getAttributeValue(Attributes.ATTACK_DAMAGE) == 12
                        && entity.getAttributeValue(Attributes.ARMOR) == 16, "live base attributes");
                check(Math.abs(entity.getAttributeValue(Attributes.MOVEMENT_SPEED) - 0.28 * 0.1234) < 1e-8,
                        "four-place movement multiplier");
                check(Math.abs(entity.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) - 0.45) < 1e-8,
                        "knockback resistance");
                check(EchoRelicProgress.experienceNeeded(1) == 9 && EchoRelicProgress.experience(relic) == 16,
                        "price change preserves earned XP and rounds half up");
                EchoRelicProgress.addExperience(relic, 1);
                check(EchoRelicProgress.level(relic) == 2 && EchoRelicProgress.experience(relic) == 8,
                        "surplus XP carries on the next award");
            });
            TunerConfig.withTestValues(Map.of("xpNeed", 0.0001), () ->
                    check(EchoRelicProgress.experienceNeeded(1) == 1, "nonzero XP floor"));
            TunerConfig.withTestValues(Map.of("xpNeed", 100.0, "hpGrowth", 100.0, "health", 100.0), () -> {
                check(EchoRelicProgress.experienceNeeded(999_999) == 200_001_300, "large XP price");
                check(EchoRelicProgress.maximumHealth(roman, 1_000_000) > Integer.MAX_VALUE, "large health");
            });
            check(EchoRelicProgress.experienceNeeded(1) == 17 && roman.attackReach(2.0) == 2.0,
                    "test settings restored");
        } finally {
            EchoProgressionConfig.receiveServerMaximum(previousCap);
        }
    }
    private static void check(boolean condition, String message) {
        if (!condition) throw new IllegalStateException("Echo progression: " + message);
    }
}
