package com.yuriscat.echowarrior.ai;

import java.lang.reflect.Field;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;

/** Finds the production goal in an isolated-server fixture, including on remapped loaders. */
public final class EchoGoalFixture {
    private EchoGoalFixture() {}

    public static <T extends Goal> T installed(Mob mob, Class<T> type) {
        for (Field field : Mob.class.getDeclaredFields()) {
            if (field.getType() != GoalSelector.class) continue;
            try {
                field.setAccessible(true);
                var selector = (GoalSelector)field.get(mob);
                for (var wrapped : selector.getAvailableGoals()) {
                    if (type.isInstance(wrapped.getGoal())) return type.cast(wrapped.getGoal());
                }
            } catch (IllegalAccessException ex) {
                throw new IllegalStateException("Cannot inspect goal selector", ex);
            }
        }
        throw new IllegalStateException("Missing " + type.getSimpleName() + " on " + mob.getType());
    }
}
