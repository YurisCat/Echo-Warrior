package com.yuriscat.echowarrior.entity.behavior;

import com.yuriscat.echowarrior.entity.EchoWarriorEntity;
import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.pathfinder.Path;

public final class EchoFollowOwner<E extends PathfinderMob & EchoWarriorEntity> extends Goal {
    private final E echo;
    private Path followPath;

    public EchoFollowOwner(E echo) {
        this.echo = echo;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    private boolean canFollow(LivingEntity owner) {
        return owner != null && owner.isAlive() && owner.level() == echo.level() && echo.getTarget() == null
                && echo.shouldFollowOwner() && !echo.isFollowMovementSuppressed();
    }

    @Override
    public boolean canUse() {
        LivingEntity owner = echo.getOwner();
        return canFollow(owner) && echo.distanceToSqr(owner) > 25;
    }

    @Override
    public boolean canContinueToUse() {
        LivingEntity owner = echo.getOwner();
        return canFollow(owner) && echo.distanceToSqr(owner) > 9;
    }

    @Override
    public boolean requiresUpdateEveryTick() { return true; }

    @Override
    public void start() { follow(echo.getOwner(), true); }

    @Override
    public void tick() { follow(echo.getOwner(), false); }

    void follow(LivingEntity owner, boolean refreshNow) {
        if (!canFollow(owner)) return;
        if (echo.distanceToSqr(owner) > 32 * 32) {
            EchoSafeTeleport.stopFollowMovement(echo);
            if (!EchoSafeTeleport.isStableBelowSuspendedOwner(echo, owner)
                    && echo.level() instanceof ServerLevel level && EchoSafeTeleport.mayAttemptAutomaticTeleport(level, echo)) {
                EchoSafeTeleport.teleportBesideOwner(echo, owner);
            }
        } else if (EchoSafeTeleport.shouldSuspendGroundFollow(echo, owner)) {
            EchoSafeTeleport.stopFollowMovement(echo);
        } else if (refreshNow || echo.tickCount % 5 == 0) {
            if (echo.getNavigation().moveTo(owner, 1.1)) followPath = echo.getNavigation().getPath();
        }
    }

    @Override
    public void stop() {
        if (followPath != null && followPath == echo.getNavigation().getPath()) EchoSafeTeleport.stopFollowMovement(echo);
        followPath = null;
    }
}
