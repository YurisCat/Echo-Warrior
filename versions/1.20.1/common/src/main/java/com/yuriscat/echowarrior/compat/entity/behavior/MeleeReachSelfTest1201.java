package com.yuriscat.echowarrior.compat.entity.behavior;

import com.yuriscat.echowarrior.compat.EchoWarrior1201;
import com.yuriscat.echowarrior.compat.entity.AztecWarriorEchoEntity1201;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import com.yuriscat.echowarrior.ai.EchoGoalFixture;
import com.yuriscat.echowarrior.ai.EchoMeleeGoal;

/** Isolated-server regression: execute the hero's real configured start and damage predicates. */
public final class MeleeReachSelfTest1201 {
    private MeleeReachSelfTest1201() {}

    public static void run(ServerLevel level, AztecWarriorEchoEntity1201 hero) {
        var attack = EchoGoalFixture.installed(hero, EchoMeleeGoal.class);
        var target = EntityType.ZOMBIE.create(level);
        if (target == null) throw new IllegalStateException("Aztec reach fixture: no zombie");
        var oldPosition = hero.position();
        BlockPos wall = new BlockPos(8, 97, 9);
        var oldWall = level.getBlockState(wall);
        try {
            hero.setPos(8.5, 96, 8.5);
            target.setNoAi(true);
            target.moveTo(8.5, 96, 12.9, 0, 0); // 4.4 blocks: inside 4.25 + half-width, outside vanilla reach.
            level.addFreshEntity(target);
            hero.setTarget(target);
            check(!hero.isWithinMeleeAttackRange(target), "fixture must exceed vanilla reach");
            check(attack.canUse(), "custom range must allow starting at 4.4 blocks");
            float before = target.getHealth();
            attack.start();
            for (int tick = 0; tick <= 14; tick++) attack.tick();
            check(target.getHealth() < before, "custom range must also allow the delayed damage frame");
            check(!attack.canUse(), "damage frame keeps cooldown");

            target.invulnerableTime = 0;
            target.setHealth(target.getMaxHealth());
            target.setPos(8.5, 96, 9.5);
            attack.start();
            target.setPos(8.5, 96, 12.9);
            before = target.getHealth();
            for (int tick = 0; tick <= 14; tick++) attack.tick();
            check(target.getHealth() < before, "target moving beyond vanilla reach during windup still takes damage");

            target.invulnerableTime = 0;
            target.setHealth(target.getMaxHealth());
            attack.start();
            target.setPos(8.5, 96, 13.1); // 4.6 > 4.25 + zombie half-width.
            check(!attack.canStartAgainstCurrentTarget(), "beyond custom reach cannot start");
            before = target.getHealth();
            for (int tick = 0; tick <= 14; tick++) attack.tick();
            check(target.getHealth() == before, "damage frame rechecks custom range");

            target.setPos(8.5, 96, 9.5);
            attack.start();
            target.setPos(8.5, 99, 9.5);
            check(!attack.canStartAgainstCurrentTarget(), "no hit across disjoint vertical boxes");
            for (int tick = 0; tick <= 14; tick++) attack.tick();
            check(target.getHealth() == before, "damage frame also rechecks vertical overlap");

            target.setPos(8.5, 96, 12.9);
            attack.start();
            level.setBlock(wall, Blocks.STONE.defaultBlockState(), 2);
            check(!attack.canStartAgainstCurrentTarget(), "no attack through wall");
            for (int tick = 0; tick <= 14; tick++) attack.tick();
            check(target.getHealth() == before, "no delayed damage through wall");
            level.setBlock(wall, oldWall, 2);

            target.setHealth(0);
            check(!attack.canStartAgainstCurrentTarget(), "dead target rejected");
            hero.setTarget(null);
            check(!attack.canStartAgainstCurrentTarget(), "absent target rejected");
            for (int tick = 0; tick <= 14; tick++) attack.tick();
            EchoWarrior1201.LOGGER.info("[Compat1201] MELEE REACH SELFTEST PASSED hero=aztec start=4.4 delayed=4.4 reject=4.6 vertical=checked wall=checked");
        } finally {
            level.setBlock(wall, oldWall, 2);
            target.discard();
            hero.setPos(oldPosition);
            hero.setTarget(null);
            attack.stop();
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new IllegalStateException("[Compat1201] Melee reach: " + message);
    }
}
