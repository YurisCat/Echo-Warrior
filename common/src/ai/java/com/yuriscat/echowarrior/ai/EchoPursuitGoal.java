package com.yuriscat.echowarrior.ai;

import java.util.EnumSet;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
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
    private final Predicate<LivingEntity> needsCloserApproach;
    private LivingEntity lastTarget;
    private Path pursuitPath;
    private long nextPathCheck;

    public EchoPursuitGoal(PathfinderMob mob, double speed, int accuracy, BooleanSupplier canMove) {
        this(mob, speed, accuracy, canMove, target -> false);
    }

    public EchoPursuitGoal(PathfinderMob mob, double speed, int accuracy, BooleanSupplier canMove,
                           Predicate<LivingEntity> needsCloserApproach) {
        this.mob = mob;
        this.speed = speed;
        this.accuracy = accuracy;
        this.canMove = canMove;
        this.needsCloserApproach = needsCloserApproach;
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

    public boolean needsPrecisePath(LivingEntity target) {
        // Keep normal long-distance navigation cheap. Only the final approach needs zero tolerance.
        return mob.distanceToSqr(target) < 36.0 && needsCloserApproach.test(target);
    }

    @Override
    public void tick() {
        LivingEntity target = mob.getTarget();
        if (target == null || !canMove.getAsBoolean()) return;
        boolean closeIn = needsPrecisePath(target);
        boolean visible = mob.getSensing().hasLineOfSight(target);
        if (!closeIn && visible && BehaviorUtils.isWithinAttackRange(mob, target, 1)) {
            releasePath();
            lastTarget = null;
            return;
        }
        // Navigation ends at a block's centre. Finish the last fraction towards the actual
        // entity using normal collision-aware movement, only on the same floor in plain sight.
        if (closeIn && visible && mob.getNavigation().isDone() && mob.distanceToSqr(target) < 1.5 * 1.5
                && Math.abs(mob.getY() - target.getY()) < 0.5) {
            mob.getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), speed);
            return;
        }
        long now = mob.level().getGameTime();
        if (target == lastTarget && now < nextPathCheck) return;
        lastTarget = target;
        nextPathCheck = now + 5;
        // A block tolerance of 1 or 2 can end a path outside a shortened basic attack.
        Path path = mob.getNavigation().createPath(target, closeIn ? 0 : accuracy);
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
