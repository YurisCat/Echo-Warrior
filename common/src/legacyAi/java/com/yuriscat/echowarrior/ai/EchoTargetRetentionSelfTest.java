package com.yuriscat.echowarrior.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.block.Blocks;

/** Runs against the two legacy legionary implementations on the follow-safety fixture's flat platform. */
public final class EchoTargetRetentionSelfTest {
    private EchoTargetRetentionSelfTest() {}

    public static void run(ServerLevel level, PathfinderMob legionary, LivingEntity owner)
            throws ReflectiveOperationException {
        var target = EntityType.ZOMBIE.create(level);
        if (target == null) throw new IllegalStateException("Missing target fixture");
        target.setPos(44.5, 96, 40.5);
        var anchor = legionary.getClass().getDeclaredField("activityAnchor");
        var seen = legionary.getClass().getDeclaredField("targetLastSeenAt");
        var update = legionary.getClass().getDeclaredMethod("updateCombatTarget", ServerLevel.class,
                LivingEntity.class, long.class);
        anchor.setAccessible(true);
        seen.setAccessible(true);
        update.setAccessible(true);
        anchor.set(legionary, legionary.position());
        var obstruction = new BlockPos(42, 97, 40);
        var original = level.getBlockState(obstruction);
        try {
            level.setBlock(obstruction, Blocks.STONE.defaultBlockState(), 2);
            if (legionary.hasLineOfSight(target)) throw new IllegalStateException("Missing sight obstruction");
            legionary.setTarget(target);
            long now = level.getGameTime();
            seen.setLong(legionary, now - 40);
            update.invoke(legionary, level, owner, now);
            if (legionary.getTarget() != target) throw new IllegalStateException("Forgot target before grace elapsed");
            seen.setLong(legionary, now - 41);
            update.invoke(legionary, level, owner, now);
            if (legionary.getTarget() != null) throw new IllegalStateException("Retained occluded target after grace");
        } finally {
            legionary.setTarget(null);
            target.discard();
            level.setBlock(obstruction, original, 2);
        }
    }
}
