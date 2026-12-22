package com.yuriscat.echowarrior.compat.item;

import com.yuriscat.echowarrior.config.TunerConfig;
import java.util.Map;

import com.yuriscat.echowarrior.compat.ModContent1211;
import com.yuriscat.echowarrior.compat.EchoHeroType1211;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Runs against registered game items and the real transformed attribute classes. */
public final class EchoProgressionSelfTest1211 {
    public static void run(ServerLevel level) {
        TunerConfig.withTestValues(Map.of(), () -> runDefaults(level));
    }

    private static void runDefaults(ServerLevel level) {
        com.yuriscat.echowarrior.compat.menu.GrowthMenuSelfTest1211.run();
        int original = EchoProgressionConfig1211.maxLevel();
        try {
            checkTuner(level);
            EchoProgressionConfig1211.receiveServerMaximum(100);
            ItemStack relic = new ItemStack(ModContent1211.ROMAN_LEGIONARY_RELIC);
            check(EchoRelicProgress1211.level(relic) == 1, "initial level");
            EchoRelicProgress1211.addExperience(relic, 1304);
            check(EchoRelicProgress1211.level(relic) == 29 && EchoRelicProgress1211.experience(relic) == 72, "level 29 boundary");
            EchoRelicProgress1211.addExperience(relic, 1);
            check(EchoRelicProgress1211.level(relic) == 30 && EchoRelicProgress1211.experienceNeeded(30) == 75, "level 30 is not a cap");
            EchoRelicProgress1211.addExperience(relic, 75);
            check(EchoRelicProgress1211.level(relic) == 31, "continuous curve after 30");
            EchoRelicProgress1211.addExperience(relic, 10005);
            check(EchoRelicProgress1211.level(relic) == 100 && EchoRelicProgress1211.experience(relic) == 0, "11385 total XP to 100");
            net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, relic, tag -> { tag.putInt("EchoWarriorLevel", 100); tag.putInt("EchoWarriorExperience", 42); });
            EchoProgressionConfig1211.receiveServerMaximum(30);
            check(EchoRelicProgress1211.level(relic) == 30 && EchoRelicProgress1211.storedLevel(relic) == 100, "effective cap preserves cultivation");
            EchoRelicProgress1211.addExperience(relic, Integer.MAX_VALUE);
            EchoProgressionConfig1211.receiveServerMaximum(101);
            check(EchoRelicProgress1211.level(relic) == 100 && EchoRelicProgress1211.experience(relic) == 42, "lowered cap preserves within-level XP");
            for (int maximum : new int[]{1, 30, 100, 1000, 5000}) {
                EchoProgressionConfig1211.receiveServerMaximum(maximum);
                ItemStack fresh = new ItemStack(ModContent1211.ROMAN_LEGIONARY_RELIC);
                EchoRelicProgress1211.addExperience(fresh, 16);
                EchoRelicProgress1211.addExperience(fresh, Integer.MAX_VALUE);
                check(EchoRelicProgress1211.level(fresh) == maximum && EchoRelicProgress1211.experience(fresh) == 0, "overflow-safe XP at " + maximum);
            }
            EchoProgressionConfig1211.receiveServerMaximum(5000);
            for (var type : EchoHeroType1211.values()) {
                double health = type.maximumHealth();
                double damage = type.attackDamage();
                for (int value : new int[]{1, 30, 50, 70, 100, 1000, 5000}) {
                    check(Math.abs(EchoRelicProgress1211.maximumHealth(type, value) / health - (1 + (value - 1) / 29.0)) < 1e-8, "health curve");
                    check(Math.abs(EchoRelicProgress1211.attackDamage(type, value) / damage - (1 + (value - 1) / 29.0)) < 1e-8, "damage curve");
                }
            }
            var entity = ModContent1211.ROMAN_LEGIONARY_ECHO.create(level);
            check(entity != null, "registered entity factory");
            entity.getAttribute(Attributes.MAX_HEALTH).setBaseValue(10000);
            entity.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(5000);
            check(entity.getMaxHealth() == 10000 && entity.getAttributeValue(Attributes.ATTACK_DAMAGE) == 5000, "Echo attributes exceed vanilla cap");
            entity.setHealth(7);
            entity.applyRelicState(relic, true);
            EchoProgressionConfig1211.receiveServerMaximum(30);
            entity.applyRelicState(relic, true);
            EchoProgressionConfig1211.receiveServerMaximum(5000);
            entity.applyRelicState(relic, true);
            check(entity.getHealth() == 7, "config decrease/increase and re-equip do not heal");
            // Non-Echo attribute instances retain their vanilla clamp.
            var ordinary = new net.minecraft.world.entity.ai.attributes.AttributeInstance(Attributes.MAX_HEALTH, ignored -> {});
            ordinary.setBaseValue(10000);
            check(ordinary.getValue() == 1024, "ordinary mob range unchanged");
            com.yuriscat.echowarrior.compat.entity.behavior.EchoFollowSafetySelfTest1211.run(level);
            com.yuriscat.echowarrior.compat.entity.SkillUpdateSelfTest1211.run(level);
            AccessoryGrowthSelfTest1211.run(level);
            org.slf4j.LoggerFactory.getLogger("echo_warrior").info("[EchoProgressionSelfTest] PASS cap, save preservation, XP overflow, five hero curves and isolated attribute range");
        } finally { EchoProgressionConfig1211.receiveServerMaximum(original); }
    }
    private static void checkTuner(ServerLevel level) {
        int previousCap = EchoProgressionConfig1211.maxLevel();
        try {
            EchoProgressionConfig1211.receiveServerMaximum(1_000_000);
            var roman = EchoHeroType1211.ROMAN_LEGIONARY;
            var relic = new ItemStack(ModContent1211.ROMAN_LEGIONARY_RELIC);
            EchoRelicProgress1211.addExperience(relic, 16);
            TunerConfig.withTestValues(Map.ofEntries(
                    Map.entry("attack", 1.5), Map.entry("roman_legionary.attack", 2.0),
                    Map.entry("attackGrowth", 0.5), Map.entry("health", 0.5), Map.entry("hpGrowth", 2.0),
                    Map.entry("armor", 2.0), Map.entry("armorGrowth", 0.25), Map.entry("resist", 1.5),
                    Map.entry("attackSpeed", 2.0), Map.entry("move", 0.1234), Map.entry("reach", 1.3),
                    Map.entry("sight", 0.75), Map.entry("skillReach", 1.25), Map.entry("xpNeed", 0.5)), () -> {
                check(EchoRelicProgress1211.attackDamage(roman, 1) == 12.0, "hero override replaces shared value");
                check(EchoRelicProgress1211.attackDamage(EchoHeroType1211.AZTEC_WARRIOR, 1) == 12.0, "shared fallback");
                check(EchoRelicProgress1211.attackDamage(roman, 30) == 18.0, "damage growth excludes level one");
                check(EchoRelicProgress1211.maximumHealth(roman, 30) == 45.0, "health growth excludes level one");
                check(EchoRelicProgress1211.armor(roman, 30) == 23.25, "flat armor growth");
                check(EchoRelicProgress1211.armor(EchoHeroType1211.EGYPTIAN_ARCHER, 1) == 0.0, "zero armor baseline");
                check(EchoRelicState1211.attackIntervalTicks(relic) == 10, "attack cadence");
                check(roman.attackReach(10) == 13 && roman.attackReachSquared(10) == 169, "basic reach");
                check(roman.baseSight() == 12 && EchoHeroType1211.EGYPTIAN_ARCHER.baseSight() == 18, "sight");
                check(EchoSkillScaling1211.radius(4) == 5, "skill radius independent from basic reach");
                var entity = ModContent1211.ROMAN_LEGIONARY_ECHO.create(level);
                check(entity != null, "tuned entity factory");
                entity.applyRelicState(relic, true);
                check(entity.getMaxHealth() == 15 && entity.getAttributeValue(Attributes.ATTACK_DAMAGE) == 12
                        && entity.getAttributeValue(Attributes.ARMOR) == 16, "live base attributes");
                check(Math.abs(entity.getAttributeValue(Attributes.MOVEMENT_SPEED) - 0.28 * 0.1234) < 1e-8,
                        "four-place movement multiplier");
                check(Math.abs(entity.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) - 0.45) < 1e-8,
                        "knockback resistance");
                check(EchoRelicProgress1211.experienceNeeded(1) == 9 && EchoRelicProgress1211.experience(relic) == 16,
                        "price change preserves earned XP and rounds half up");
                EchoRelicProgress1211.addExperience(relic, 1);
                check(EchoRelicProgress1211.level(relic) == 2 && EchoRelicProgress1211.experience(relic) == 8,
                        "surplus XP carries on the next award");
            });
            TunerConfig.withTestValues(Map.of("attackSpeed", 100.0), () -> {
                var samurai = new ItemStack(ModContent1211.JAPANESE_SAMURAI_RELIC);
                check(EchoRelicState1211.attackIntervalTicks(samurai) == 24, "samurai action speed cap");
                check(EchoRelicState1211.attackIntervalTicks(relic) == 4, "melee action speed cap");
            });
            TunerConfig.withTestValues(Map.of("xpNeed", 0.0001), () ->
                    check(EchoRelicProgress1211.experienceNeeded(1) == 1, "nonzero XP floor"));
            TunerConfig.withTestValues(Map.of("xpNeed", 100.0, "hpGrowth", 100.0, "health", 100.0), () -> {
                check(EchoRelicProgress1211.experienceNeeded(999_999) == 200_001_300, "large XP price");
                check(EchoRelicProgress1211.maximumHealth(roman, 1_000_000) > Integer.MAX_VALUE, "large health");
            });
            check(EchoRelicProgress1211.experienceNeeded(1) == 17 && roman.attackReach(2.0) == 2.0,
                    "test settings restored");
        } finally {
            EchoProgressionConfig1211.receiveServerMaximum(previousCap);
        }
    }
    private static void check(boolean condition, String message) {
        if (!condition) throw new IllegalStateException("Echo progression: " + message);
    }
}
