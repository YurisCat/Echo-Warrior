package com.yuriscat.echowarrior.ai;

import java.util.function.Consumer;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;

/** An animated basic attack. Only the original target can receive the committed swing. */
public final class EchoMeleeGoal extends Goal {
    private final Mob mob;
    private final int windup;
    private final IntSupplier interval;
    private final Predicate<LivingEntity> canStartSwing;
    private final Predicate<LivingEntity> canHit;
    private final Runnable animate;
    private final Consumer<LivingEntity> hit;
    private LivingEntity committedTarget;
    private int ticksUntilHit;
    private long readyAt;

    public EchoMeleeGoal(Mob mob, int windup, IntSupplier interval, Predicate<LivingEntity> canStartSwing,
                         Predicate<LivingEntity> canHit, Runnable animate, Consumer<LivingEntity> hit) {
        this.mob = mob;
        this.windup = windup;
        this.interval = interval;
        this.canStartSwing = canStartSwing;
        this.canHit = canHit;
        this.animate = animate;
        this.hit = hit;
    }

    @Override
    public boolean canUse() {
        return mob.level().getGameTime() >= readyAt && canStartAgainstCurrentTarget();
    }

    public boolean canStartAgainstCurrentTarget() {
        LivingEntity target = mob.getTarget();
        return target != null && canStartSwing.test(target);
    }

    @Override
    public void start() {
        committedTarget = mob.getTarget();
        if (committedTarget == null) return;
        ticksUntilHit = windup;
        mob.getLookControl().setLookAt(committedTarget);
        animate.run();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        return committedTarget != null;
    }

    @Override
    public void tick() {
        if (committedTarget == null || ticksUntilHit-- > 0) return;
        LivingEntity target = committedTarget;
        committedTarget = null;
        readyAt = mob.level().getGameTime() + Math.max(1, interval.getAsInt());
        if (target == mob.getTarget() && target.isAlive() && target.level() == mob.level() && canHit.test(target)) {
            hit.accept(target);
        }
    }

    @Override
    public void stop() {
        committedTarget = null;
    }
}
