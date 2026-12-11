package com.yuriscat.echowarrior.compat.entity.behavior;

import com.yuriscat.echowarrior.compat.entity.EchoWarriorEntity1201;
import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.pathfinder.Path;

public final class EchoFollowOwner1201<E extends PathfinderMob & EchoWarriorEntity1201> extends Goal {
    private final E echo;
    private Path followPath;

    public EchoFollowOwner1201(E echo) {
        this.echo = echo;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    private boolean canFollow(LivingEntity owner) {
        return owner != null && owner.isAlive() && owner.level() == echo.level() && echo.getTarget() == null
                && echo.shouldFollowOwner() && !echo.isFollowMovementSuppressed();
    }

    @Override
    public boolean canUse() {
        LivingEntity owner = echo.ownerEntity();
        return canFollow(owner) && echo.distanceToSqr(owner) > 25;
    }

    @Override
    public boolean canContinueToUse() {
        LivingEntity owner = echo.ownerEntity();
        return canFollow(owner) && echo.distanceToSqr(owner) > 9;
    }

    @Override
    public boolean requiresUpdateEveryTick() { return true; }

    @Override
    public void start() { follow(echo.ownerEntity(), true); }

    @Override
    public void tick() { follow(echo.ownerEntity(), false); }

    void follow(LivingEntity owner, boolean refreshNow) {
        if (!canFollow(owner)) return;
        if (echo.distanceToSqr(owner) > 32 * 32) {
            EchoSafeTeleport1201.stopFollowMovement(echo);
            if (!EchoSafeTeleport1201.isStableBelowSuspendedOwner(echo, owner)
                    && echo.level() instanceof ServerLevel level && EchoSafeTeleport1201.mayAttemptAutomaticTeleport(level, echo)) {
                EchoSafeTeleport1201.teleportBesideOwner(echo, owner);
            }
        } else if (EchoSafeTeleport1201.shouldSuspendGroundFollow(echo, owner)) {
            EchoSafeTeleport1201.stopFollowMovement(echo);
        } else if (refreshNow || echo.tickCount % 5 == 0) {
            if (echo.getNavigation().moveTo(owner, 1.1)) followPath = echo.getNavigation().getPath();
        }
    }

    @Override
    public void stop() {
        if (followPath != null && followPath == echo.getNavigation().getPath()) EchoSafeTeleport1201.stopFollowMovement(echo);
        followPath = null;
    }
}
