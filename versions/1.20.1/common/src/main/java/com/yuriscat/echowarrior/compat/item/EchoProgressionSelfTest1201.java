package com.yuriscat.echowarrior.compat.item;

import com.yuriscat.echowarrior.config.TunerConfig;
import java.util.Map;

import com.yuriscat.echowarrior.compat.ModContent1201;
import com.yuriscat.echowarrior.compat.EchoHeroType1201;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import java.util.UUID;

/** Runs against registered game items and the real transformed attribute classes. */
public final class EchoProgressionSelfTest1201 {
    private static ServerLevel pending;
    private static final java.util.Set<Integer> ownedChunks = new java.util.HashSet<>();
    private static int waitTicks;

    public static void schedule(ServerLevel level) {
        pending = level;
        waitTicks = 0;
        ownedChunks.clear();
        for (int x = 0; x <= 1; x++) {
            if (level.setChunkForced(x, 0, true)) ownedChunks.add(x);
        }
    }

    public static void tickScheduled(ServerLevel level) {
        if (pending != level) return;
        boolean ready = level.isPositionEntityTicking(new net.minecraft.core.BlockPos(1, 100, 1))
                && level.isPositionEntityTicking(new net.minecraft.core.BlockPos(17, 100, 1));
        if (!ready && ++waitTicks <= 400) return;
        pending = null;
        try {
            check(ready, "Viking test fixture chunks must be entity-ticking");
            run(level);
        } finally {
            for (int x : ownedChunks) level.setChunkForced(x, 0, false);
            ownedChunks.clear();
        }
    }

    public static void run(ServerLevel level) {
        TunerConfig.withTestValues(Map.of(), () -> runDefaults(level));
    }

    private static void runDefaults(ServerLevel level) {
        com.yuriscat.echowarrior.compat.menu.GrowthMenuSelfTest1201.run();
        int original = EchoProgressionConfig1201.maxLevel();
        try {
            checkTuner(level);
            EchoProgressionConfig1201.receiveServerMaximum(100);
            ItemStack relic = new ItemStack(ModContent1201.relic(EchoHeroType1201.ROMAN_LEGIONARY));
            check(EchoRelicProgress1201.level(relic) == 1, "initial level");
            EchoRelicProgress1201.addExperience(relic, 1304);
            check(EchoRelicProgress1201.level(relic) == 29 && EchoRelicProgress1201.experience(relic) == 72, "level 29 boundary");
            EchoRelicProgress1201.addExperience(relic, 1);
            check(EchoRelicProgress1201.level(relic) == 30 && EchoRelicProgress1201.experienceNeeded(30) == 75, "level 30 is not a cap");
            EchoRelicProgress1201.addExperience(relic, 75);
            check(EchoRelicProgress1201.level(relic) == 31, "continuous curve after 30");
            EchoRelicProgress1201.addExperience(relic, 10005);
            check(EchoRelicProgress1201.level(relic) == 100 && EchoRelicProgress1201.experience(relic) == 0, "11385 total XP to 100");
            RelicNbt1201.update(relic, tag -> { tag.putInt("EchoWarriorLevel", 100); tag.putInt("EchoWarriorExperience", 42); });
            EchoProgressionConfig1201.receiveServerMaximum(30);
            check(EchoRelicProgress1201.level(relic) == 30 && EchoRelicProgress1201.storedLevel(relic) == 100, "effective cap preserves cultivation");
            EchoRelicProgress1201.addExperience(relic, Integer.MAX_VALUE);
            EchoProgressionConfig1201.receiveServerMaximum(101);
            check(EchoRelicProgress1201.level(relic) == 100 && EchoRelicProgress1201.experience(relic) == 42, "lowered cap preserves within-level XP");
            for (int maximum : new int[]{1, 30, 100, 1000, 5000}) {
                EchoProgressionConfig1201.receiveServerMaximum(maximum);
                ItemStack fresh = new ItemStack(ModContent1201.relic(EchoHeroType1201.ROMAN_LEGIONARY));
                EchoRelicProgress1201.addExperience(fresh, 16);
                EchoRelicProgress1201.addExperience(fresh, Integer.MAX_VALUE);
                check(EchoRelicProgress1201.level(fresh) == maximum && EchoRelicProgress1201.experience(fresh) == 0, "overflow-safe XP at " + maximum);
            }
            EchoProgressionConfig1201.receiveServerMaximum(5000);
            for (var type : EchoHeroType1201.values()) {
                double health = type.maximumHealth();
                double damage = type.attackDamage();
                for (int value : new int[]{1, 30, 50, 70, 100, 1000, 5000}) {
                    check(Math.abs(EchoRelicProgress1201.maximumHealth(type, value) / health - (1 + (value - 1) / 29.0)) < 1e-8, "health curve");
                    check(Math.abs(EchoRelicProgress1201.attackDamage(type, value) / damage - (1 + (value - 1) / 29.0)) < 1e-8, "damage curve");
                }
            }
            // Real transformed constructors must initialize both attributes for every hero.
            for (var type : java.util.List.of(ModContent1201.ROMAN_LEGIONARY_ECHO,
                    ModContent1201.AZTEC_WARRIOR_ECHO, ModContent1201.EGYPTIAN_ARCHER_ECHO,
                    ModContent1201.GUANDAO_WARRIOR_ECHO, ModContent1201.JAPANESE_SAMURAI_ECHO, ModContent1201.VIKING_BERSERKER_ECHO)) {
                var hero = type.create(level);
                check(hero != null, "registered hero factory: " + type);
                hero.getAttribute(Attributes.MAX_HEALTH).setBaseValue(10000);
                hero.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(5000);
                check(hero.getMaxHealth() == 10000 && hero.getAttributeValue(Attributes.ATTACK_DAMAGE) == 5000,
                        "constructor growth range: " + type);
                var bonus = new AttributeModifier(UUID.randomUUID(), "echo_growth_regression",
                        0.5, AttributeModifier.Operation.MULTIPLY_TOTAL);
                hero.getAttribute(Attributes.MAX_HEALTH).addTransientModifier(bonus);
                check(hero.getMaxHealth() == 15000, "hero modifier above cap: " + type);
                hero.getAttribute(Attributes.MAX_HEALTH).removeModifier(bonus.getId());
                check(hero.getMaxHealth() == 10000, "hero modifier removal refreshes cache: " + type);
            }
            var entity = ModContent1201.ROMAN_LEGIONARY_ECHO.create(level);
            check(entity != null, "registered entity factory");
            entity.getAttribute(Attributes.MAX_HEALTH).setBaseValue(10000);
            entity.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(5000);
            check(entity.getMaxHealth() == 10000 && entity.getAttributeValue(Attributes.ATTACK_DAMAGE) == 5000, "Echo attributes exceed vanilla cap");
            entity.setHealth(7);
            entity.applyRelicState(relic, true);
            EchoProgressionConfig1201.receiveServerMaximum(30);
            entity.applyRelicState(relic, true);
            EchoProgressionConfig1201.receiveServerMaximum(5000);
            entity.applyRelicState(relic, true);
            check(entity.getHealth() == 7, "config decrease/increase and re-equip do not heal");
            // Non-Echo attribute instances retain their vanilla clamp.
            var ordinary = new net.minecraft.world.entity.ai.attributes.AttributeInstance(Attributes.MAX_HEALTH, ignored -> {});
            ordinary.setBaseValue(10000);
            check(ordinary.getValue() == 1024, "ordinary mob range unchanged");
            verifyAttributeComposition();
            com.yuriscat.echowarrior.compat.entity.behavior.EchoFollowSafetySelfTest1201.run(level);
            com.yuriscat.echowarrior.compat.entity.SkillUpdateSelfTest1201.run(level);
            AccessoryGrowthSelfTest1201.run(level);
            org.slf4j.LoggerFactory.getLogger("echo_warrior").info("[EchoProgressionSelfTest] PASS cap, save preservation, XP overflow, six hero curves and isolated attribute range");
        } finally { EchoProgressionConfig1201.receiveServerMaximum(original); }
    }

    /** Exercise the transformed class, including the real optional LOL Redirect. */
    private static void verifyAttributeComposition() {
        var attribute = new CountingAttribute();
        var instance = new AttributeInstance(attribute, ignored -> {});
        instance.setBaseValue(2000);
        check(instance.getValue() == 1024 && attribute.calls == 1, "ordinary sanitization exactly once");
        check(instance.getValue() == 1024 && attribute.calls == 1, "ordinary value remains cached");
        ((EchoGrowthAttribute1201) instance).echoWarrior$enableGrowthRange();
        check(instance.getValue() == 2000 && attribute.calls == 2, "growth enable invalidates cached clamp");
        check(instance.getValue() == 2000 && attribute.calls == 2, "growth value remains cached");
        var addition = new AttributeModifier(UUID.randomUUID(), "echo_test_add", 100, AttributeModifier.Operation.ADDITION);
        var base = new AttributeModifier(UUID.randomUUID(), "echo_test_base", 0.5, AttributeModifier.Operation.MULTIPLY_BASE);
        var total = new AttributeModifier(UUID.randomUUID(), "echo_test_total", 0.25, AttributeModifier.Operation.MULTIPLY_TOTAL);
        instance.addTransientModifier(addition);
        instance.addTransientModifier(base);
        instance.addTransientModifier(total);
        check(instance.getValue() == 3937.5 && attribute.calls == 3, "all modifier operations before growth clamp");
        instance.removeModifier(addition.getId());
        check(instance.getValue() == 3750 && attribute.calls == 4, "modifier removal invalidates growth cache");
        instance.removeModifier(base.getId());
        instance.removeModifier(total.getId());
        // Preserve the attribute's own treatment of lower bounds and non-finite input.
        for (double input : new double[]{-10, 0, 20, 1024, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            double expected = attribute.sanitizeValue(input);
            int calls = attribute.calls;
            instance.setBaseValue(input);
            check(Double.compare(instance.getValue(), expected) == 0 && attribute.calls == calls + 1,
                    "original sanitization retained: " + input);
        }
        boolean lol = false;
        try {
            Class.forName("com.lolmod.LOLMod", false, EchoProgressionSelfTest1201.class.getClassLoader());
            lol = true;
        } catch (ClassNotFoundException absent) { /* Ordinary Fabric/Forge baseline. */ }
        check(!Boolean.getBoolean("echoWarrior.lolRequired") || lol, "requested LOL runtime is present");
        var ordinary = new AttributeInstance(Attributes.MAX_HEALTH, ignored -> {});
        ordinary.setBaseValue(10000);
        // This fixture uses LOL's verified modifier-name contract; it is never
        // installed on a gameplay entity or used as the compatibility fix.
        var lolModifier = new AttributeModifier(UUID.randomUUID(), "lolmod_echo_regression",
                0.5, AttributeModifier.Operation.MULTIPLY_TOTAL);
        ordinary.addTransientModifier(lolModifier);
        check(ordinary.getValue() == (lol ? 15000 : 1024), "ordinary instance preserves optional LOL overflow");
        ordinary.removeModifier(lolModifier.getId());
        check(ordinary.getValue() == 1024, "removing LOL modifier restores ordinary clamp");
        ((EchoGrowthAttribute1201) ordinary).echoWarrior$enableGrowthRange();
        ordinary.addTransientModifier(lolModifier);
        check(ordinary.getValue() == 15000, "growth and LOL modifier do not apply multiplier twice");
        ordinary.removeModifier(lolModifier.getId());
        check(ordinary.getValue() == 10000, "growth survives LOL modifier removal");
        org.slf4j.LoggerFactory.getLogger("echo_warrior").info(
                "GROWTH ATTRIBUTE SELFTEST PASSED sanitize=once cache=checked modifiers=all bounds=preserved lol={}", lol);
    }

    private static final class CountingAttribute extends RangedAttribute {
        private int calls;
        private CountingAttribute() { super("echo_test.growth", 20, 0, 1024); }
        @Override public double sanitizeValue(double value) {
            this.calls++;
            return super.sanitizeValue(value);
        }
    }

    private static void checkTuner(ServerLevel level) {
        int previousCap = EchoProgressionConfig1201.maxLevel();
        try {
            EchoProgressionConfig1201.receiveServerMaximum(1_000_000);
            var roman = EchoHeroType1201.ROMAN_LEGIONARY;
            var relic = new ItemStack(ModContent1201.relic(roman));
            EchoRelicProgress1201.addExperience(relic, 16);
            TunerConfig.withTestValues(Map.ofEntries(
                    Map.entry("attack", 1.5), Map.entry("roman_legionary.attack", 2.0),
                    Map.entry("attackGrowth", 0.5), Map.entry("health", 0.5), Map.entry("hpGrowth", 2.0),
                    Map.entry("armor", 2.0), Map.entry("armorGrowth", 0.25), Map.entry("resist", 1.5),
                    Map.entry("attackSpeed", 2.0), Map.entry("move", 0.1234), Map.entry("reach", 1.3),
                    Map.entry("sight", 0.75), Map.entry("skillReach", 1.25), Map.entry("xpNeed", 0.5)), () -> {
                check(EchoRelicProgress1201.attackDamage(roman, 1) == 12.0, "hero override replaces shared value");
                check(EchoRelicProgress1201.attackDamage(EchoHeroType1201.AZTEC_WARRIOR, 1) == 12.0, "shared fallback");
                check(EchoRelicProgress1201.attackDamage(roman, 30) == 18.0, "damage growth excludes level one");
                check(EchoRelicProgress1201.maximumHealth(roman, 30) == 45.0, "health growth excludes level one");
                check(EchoRelicProgress1201.armor(roman, 30) == 23.25, "flat armor growth");
                check(EchoRelicProgress1201.armor(EchoHeroType1201.EGYPTIAN_ARCHER, 1) == 0.0, "zero armor baseline");
                check(EchoRelicState1201.attackIntervalTicks(relic) == 10, "attack cadence");
                check(roman.attackReach(10) == 13 && roman.attackReachSquared(10) == 169, "basic reach");
                check(roman.baseSight() == 12 && EchoHeroType1201.EGYPTIAN_ARCHER.baseSight() == 18, "sight");
                check(EchoSkillScaling1201.radius(4) == 5, "skill radius independent from basic reach");
                var entity = ModContent1201.ROMAN_LEGIONARY_ECHO.create(level);
                check(entity != null, "tuned entity factory");
                entity.applyRelicState(relic, true);
                check(entity.getMaxHealth() == 15 && entity.getAttributeValue(Attributes.ATTACK_DAMAGE) == 12
                        && entity.getAttributeValue(Attributes.ARMOR) == 16, "live base attributes");
                check(Math.abs(entity.getAttributeValue(Attributes.MOVEMENT_SPEED) - 0.28 * 0.1234) < 1e-8,
                        "four-place movement multiplier");
                check(Math.abs(entity.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) - 0.45) < 1e-8,
                        "knockback resistance");
                check(EchoRelicProgress1201.experienceNeeded(1) == 9 && EchoRelicProgress1201.experience(relic) == 16,
                        "price change preserves earned XP and rounds half up");
                EchoRelicProgress1201.addExperience(relic, 1);
                check(EchoRelicProgress1201.level(relic) == 2 && EchoRelicProgress1201.experience(relic) == 8,
                        "surplus XP carries on the next award");
            });
            TunerConfig.withTestValues(Map.of("attackSpeed", 100.0), () -> {
                var samurai = new ItemStack(ModContent1201.relic(EchoHeroType1201.JAPANESE_SAMURAI));
                check(EchoRelicState1201.attackIntervalTicks(samurai) == 24, "samurai action speed cap");
                check(EchoRelicState1201.attackIntervalTicks(relic) == 4, "melee action speed cap");
            });
            TunerConfig.withTestValues(Map.of("xpNeed", 0.0001), () ->
                    check(EchoRelicProgress1201.experienceNeeded(1) == 1, "nonzero XP floor"));
            TunerConfig.withTestValues(Map.of("xpNeed", 100.0, "hpGrowth", 100.0, "health", 100.0), () -> {
                check(EchoRelicProgress1201.experienceNeeded(999_999) == 200_001_300, "large XP price");
                check(EchoRelicProgress1201.maximumHealth(roman, 1_000_000) > Integer.MAX_VALUE, "large health");
            });
            check(EchoRelicProgress1201.experienceNeeded(1) == 17 && roman.attackReach(2.0) == 2.0,
                    "test settings restored");
        } finally {
            EchoProgressionConfig1201.receiveServerMaximum(previousCap);
        }
    }
    private static void check(boolean condition, String message) {
        if (!condition) throw new IllegalStateException("Echo progression: " + message);
    }
}
