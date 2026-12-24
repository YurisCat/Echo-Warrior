package com.yuriscat.echowarrior.ai;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import java.util.function.BiConsumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Uses the real server hit windows. Only the clock and the fixture positions are controlled. */
public final class EchoMeleeSectorSelfTest {
    private EchoMeleeSectorSelfTest() {}

    public static void checkCombo(ServerLevel level, Mob hero, LivingEntity warden,
                                  Runnable clearDamageCooldown) throws ReflectiveOperationException {
        double halfWidth = warden.getBbWidth() * 0.5;
        Vec3 forward = new Vec3(0, 0, 1);
        double cosine = Math.cos(Math.toRadians(60));
        check(EchoMeleeSector.intersects(forward, new Vec3(0, 0, -0.15), 3.2, cosine, halfWidth)
                && EchoMeleeSector.intersects(forward, new Vec3(2, 0, 1), 3.2, cosine, halfWidth)
                && !EchoMeleeSector.intersects(forward, new Vec3(0, 0, -1), 3.2, cosine, halfWidth)
                && !EchoMeleeSector.intersects(forward, new Vec3(0, 0, 3.3 + halfWidth), 3.2, cosine, halfWidth),
                "Warden intersects the pivot and blade edge but not behind or beyond the combo");
        check(EchoMeleeSector.gapYaw(10, 130) == 50 && EchoMeleeSector.gapYaw(175, -170) == 190,
                "one 40-degree budget per gap with yaw wrap");

        var start = hero.getClass().getDeclaredField("comboStartedAt");
        var tick = hero.getClass().getDeclaredMethod("tickCombo", ServerLevel.class);
        start.setAccessible(true);
        tick.setAccessible(true);
        hero.setPos(8.5, 160, 8.5);
        warden.setPos(8.5, 160, 10.5);
        check(level.addFreshEntity(warden), "place Warden for combo");
        hero.setTarget(warden);
        try {
            for (int elapsed : new int[]{23, 43, 58, 77}) {
                // Third strike places the centre just behind the blade pivot, still within the Warden's bounds.
                hero.setPos(8.5, 160, 8.5);
                warden.setPos(8.5, 160, elapsed == 58 ? 9.15 : 10.5);
                clearDamageCooldown.run();
                float before = warden.getHealth();
                start.setLong(hero, level.getGameTime() - elapsed);
                tick.invoke(hero, level);
                float after = warden.getHealth();
                check(after < before, "Guandao missed Warden on tick " + elapsed);
                clearDamageCooldown.run();
                start.setLong(hero, level.getGameTime() - elapsed - 1);
                tick.invoke(hero, level);
                check(warden.getHealth() == after, "Guandao duplicate hit on tick " + (elapsed + 1));
            }
            // Start a new gap with the same target straight ahead, then make it strafe and circle behind.
            hero.setPos(8.5, 160, 8.5);
            warden.setPos(8.5, 160, 10.5);
            for (int elapsed = 30; elapsed <= 36; elapsed++) {
                if (elapsed == 31) warden.setPos(9.5, 160, 10.5);
                if (elapsed == 32) warden.setPos(10.5, 160, 8.5);
                if (elapsed == 36) warden.setPos(6.5, 160, 8.5);
                start.setLong(hero, level.getGameTime() - elapsed);
                tick.invoke(hero, level);
                double expected = elapsed == 30 ? 0 : elapsed == 31 ? -26.565 : -40;
                check(Math.abs(hero.getYRot() - expected) < 0.01,
                        "Guandao turn budget and swing lock at " + elapsed + " yaw=" + hero.getYRot());
            }
            clearDamageCooldown.run();
            float health = warden.getHealth();
            warden.setPos(8.5, 160, 5.8);
            start.setLong(hero, level.getGameTime() - 43);
            tick.invoke(hero, level);
            check(warden.getHealth() == health, "Guandao cannot strike a target that moved behind it");
            warden.setPos(9.5, 160, 10.5);
            start.setLong(hero, level.getGameTime() - 44);
            tick.invoke(hero, level);
            check(warden.getHealth() < health, "Guandao can hit once on re-entry at the end of a window");
        } finally {
            hero.setTarget(null);
            warden.discard();
        }
    }

    public static void checkApproach(Mob hero, LivingEntity target, LivingEntity replacement, boolean vanillaGate) {
        var attack = EchoGoalFixture.installed(hero, EchoMeleeGoal.class);
        var pursuit = EchoGoalFixture.installed(hero, EchoPursuitGoal.class);
        hero.setPos(8.5, 160, 8.5);
        hero.setTarget(target);
        target.setPos(8.5, 160, 14.5);
        check(!attack.canUse() && !pursuit.needsPrecisePath(target), "Aztec uses normal navigation at six blocks");
        target.setPos(8.5, 160, 14.49);
        check(!attack.canUse() && pursuit.needsPrecisePath(target), "Aztec closes in below six blocks");
        target.setPos(8.5, 163, 9.5);
        check(!attack.canUse() && pursuit.needsPrecisePath(target), "Aztec cannot strike through a floor");
        target.setPos(8.5, 160, 10.58);
        check(attack.canUse() != vanillaGate && pursuit.needsPrecisePath(target) == vanillaGate,
                "Aztec path and swing agree at the reported 2.08 blocks");
        target.setPos(8.5, 160, 9.5);
        check(attack.canUse() && !pursuit.needsPrecisePath(target), "Aztec starts in contact");
        float health = target.getHealth();
        float replacementHealth = replacement.getHealth();
        attack.start();
        replacement.setPos(8.5, 160, 9.5);
        hero.setTarget(replacement);
        for (int i = 0; i <= 14; i++) attack.tick();
        check(target.getHealth() == health && replacement.getHealth() == replacementHealth,
                "Aztec cannot transfer a windup to a replacement target");
        hero.setTarget(target);
        attack.start();
        target.setPos(8.5, 160, 13.7);
        for (int i = 0; i <= 14; i++) attack.tick();
        check(target.getHealth() == health && pursuit.needsPrecisePath(target), "Aztec resumes pursuit after a miss");
        target.setPos(8.5, 160, 9.5);
        attack.start();
        for (int i = 0; i < 14; i++) attack.tick();
        check(target.getHealth() == health, "Aztec does not hit during windup");
        attack.tick();
        check(target.getHealth() < health && !attack.canUse(), "Aztec contact deals damage and starts cooldown");
        hero.setTarget(null);
        check(!pursuit.canContinueToUse(), "Aztec releases a missing target");
    }

    public static void checkReflection(ServerLevel level, Mob hero, ServerPlayer owner, LivingEntity pet,
                                       LivingEntity enemy, BiConsumer<DamageSource, Float> reflect,
                                       DamageSource... rejected) {
        var sources = level.damageSources();
        float ownerHealth = owner.getHealth();
        float petHealth = pet.getHealth();
        float enemyHealth = enemy.getHealth();
        float before = hero.getHealth();
        hero.setHealth(before - 3);
        reflect.accept(sources.playerAttack(owner), before);
        reflect.accept(sources.mobAttack(pet), before);
        reflect.accept(sources.mobAttack(hero), before);
        check(owner.getHealth() == ownerHealth && pet.getHealth() == petHealth && hero.getHealth() == before - 3,
                "equipped reflection cannot hurt the owner, protected pet or Echo itself");
        reflect.accept(sources.mobAttack(enemy), hero.getHealth());
        reflect.accept(sources.thorns(enemy), before);
        for (DamageSource source : rejected) reflect.accept(source, before);
        check(enemy.getHealth() == enemyHealth, "no reflection of absorbed hits, thorns, projectiles, explosions or recursion");
        reflect.accept(sources.mobAttack(enemy), before);
        check(enemy.getHealth() < enemyHealth, "equipped reflection damages a hostile direct attacker");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
