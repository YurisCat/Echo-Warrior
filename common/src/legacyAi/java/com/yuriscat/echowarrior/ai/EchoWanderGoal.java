package com.yuriscat.echowarrior.ai;

import java.util.function.BooleanSupplier;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;

/** The legacy legionary wanders only while its activity and other actions allow it. */
public final class EchoWanderGoal extends WaterAvoidingRandomStrollGoal {
    private final BooleanSupplier mayWander;

    public EchoWanderGoal(PathfinderMob mob, BooleanSupplier mayWander) {
        super(mob, 0.8);
        this.mayWander = mayWander;
    }

    @Override
    public boolean canUse() {
        return mayWander.getAsBoolean() && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        return mayWander.getAsBoolean() && super.canContinueToUse();
    }
}
