package com.yuriscat.echowarrior.ai;

import java.util.EnumSet;
import java.util.function.BooleanSupplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.pathfinder.Path;

/** Pursues the target already selected by the hero's protection and visibility rules. */
public final class EchoPursuitGoal extends Goal {
    private final PathfinderMob mob;
    private final double speed;
    private final int accuracy;
    private final BooleanSupplier canMove;
    private LivingEntity lastTarget;
    private Path pursuitPath;
    private long nextPathCheck;

    public EchoPursuitGoal(PathfinderMob mob, double speed, int accuracy, BooleanSupplier canMove) {
        this.mob = mob;
        this.speed = speed;
        this.accuracy = accuracy;
        this.canMove = canMove;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        LivingEntity target = mob.getTarget();
        return target != null && target.isAlive() && target.level() == mob.level()
                && mob.canAttack(target) && canMove.getAsBoolean();
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        LivingEntity target = mob.getTarget();
        if (target == null || !canMove.getAsBoolean()) return;
        if (mob.getSensing().hasLineOfSight(target) && BehaviorUtils.isWithinAttackRange(mob, target, 1)) {
            releasePath();
            return;
        }
        long now = mob.level().getGameTime();
        if (target == lastTarget && now < nextPathCheck) return;
        lastTarget = target;
        nextPathCheck = now + 5;
        Path path = mob.getNavigation().createPath(target, accuracy);
        if (path != null && mob.getNavigation().moveTo(path, speed)) {
            pursuitPath = mob.getNavigation().getPath();
        }
    }

    private void releasePath() {
        // A charge, combo or retreat can replace our route between selector ticks.
        if (pursuitPath != null && pursuitPath == mob.getNavigation().getPath()) mob.getNavigation().stop();
        pursuitPath = null;
    }

    @Override
    public void stop() {
        releasePath();
        lastTarget = null;
    }
}
