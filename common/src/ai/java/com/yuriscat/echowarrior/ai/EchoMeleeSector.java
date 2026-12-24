package com.yuriscat.echowarrior.ai;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Horizontal blade sweep against the same target radius used for melee reach. */
public final class EchoMeleeSector {
    private EchoMeleeSector() {}

    /** The turn limit applies to a whole gap, even when the target moves on every tick. */
    public static float gapYaw(float start, float desired) {
        return start + Mth.clamp(Mth.wrapDegrees(desired - start), -40.0F, 40.0F);
    }

    public static boolean intersects(Vec3 facing, Vec3 delta, double radius, double halfAngleCos,
                                     double targetRadius) {
        double distanceSquared = delta.horizontalDistanceSqr();
        double reach = radius + targetRadius;
        if (distanceSquared > reach * reach) return false;
        double forward = facing.dot(delta);
        if (forward >= halfAngleCos * Math.sqrt(distanceSquared)) return true;

        // The centre can miss even when a wide target overlaps the edge or straddles the pivot.
        // Project onto the nearer finite blade edge so this cannot extend the swing beyond its tip.
        double side = Math.abs(facing.x * delta.z - facing.z * delta.x);
        double halfAngleSin = Math.sqrt(Math.max(0, 1 - halfAngleCos * halfAngleCos));
        double along = Math.max(0, Math.min(radius, forward * halfAngleCos + side * halfAngleSin));
        double dx = forward - along * halfAngleCos;
        double dz = side - along * halfAngleSin;
        return dx * dx + dz * dz <= targetRadius * targetRadius;
    }
}
