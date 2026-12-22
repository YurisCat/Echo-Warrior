package com.yuriscat.echowarrior.compat.entity;

import com.yuriscat.echowarrior.config.TunerConfig;
import com.yuriscat.echowarrior.compat.item.EchoAccessorySystem1211;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** A player's transient retaliation permissions. Monsters and vanilla combat memories are untouched. */
public final class EchoPvp1211 {
    private static final int COOPERATIVE = 0, BRIEF = 1, CONFLICT = 2;
    private final Map<UUID, Long> until = new HashMap<>();
    private int style;

    private void select(int next) {
        if (style != next) {
            until.clear();
            style = next;
        }
    }

    /** Permission checks expire at the exact tick. Collect old entries once a second and on mode changes. */
    public static void prune(MinecraftServer server, UUID departed) {
        int next = TunerConfig.integer("pvpStyle");
        for (var player : server.getPlayerList().getPlayers()) {
            EchoCombatState1211.of(player).prunePvp(next, player.level().getGameTime(), departed);
        }
    }

    boolean prune(int next, long now, UUID departed) {
        select(next);
        if (departed != null) until.remove(departed);
        until.values().removeIf(end -> end <= now);
        return until.isEmpty();
    }

    // A reciprocal hit grants permission in the opposite direction, but shares the first hit's deadline.
    void hit(int mode, UUID defender, UUID attacker, EchoPvp1211 opposing, long now) {
        select(mode);
        until.values().removeIf(end -> end <= now);
        if (mode == CONFLICT) {
            until.put(attacker, now + 200);
        } else if (mode == BRIEF && opposing != null) {
            opposing.select(mode);
            long shared = opposing.until.getOrDefault(defender, 0L);
            until.putIfAbsent(attacker, shared > now ? shared : now + 100);
        }
    }

    boolean active(int mode, UUID attacker, long now) {
        return mode != COOPERATIVE && style == mode && until.getOrDefault(attacker, 0L) > now;
    }

    private static Player controller(ServerLevel level, LivingEntity actor) {
        if (actor instanceof Player player) return player;
        if (actor instanceof EchoWarriorEntity1211 echo) {
            UUID ownerId = echo.getOwnerUuid();
            return ownerId == null ? null : level.getPlayerByUUID(ownerId);
        }
        return null;
    }

    private static boolean enemies(Player owner, Player other) {
        return owner != null && other != null && owner != other && owner.isAlive() && other.isAlive() && !owner.isSpectator()
                && !other.isSpectator() && !other.isCreative() && owner.canHarmPlayer(other)
                && !owner.isAlliedTo(other) && !FtbTeamRelations.areAllied(owner.getUUID(), other.getUUID());
    }

    /** Called only when health or absorption actually decreased. Reflected/periodic hits cannot renew a fight. */
    public static void record(LivingEntity victim, DamageSource source) {
        if (!(victim instanceof Player owner) || !(owner.level() instanceof ServerLevel level)
                || source.is(DamageTypes.THORNS) || source.is(DamageTypeTags.IS_EXPLOSION)) return;
        int mode = TunerConfig.integer("pvpStyle");
        if (mode == COOPERATIVE) return;
        var direct = source.getDirectEntity();
        var echo = direct instanceof EchoWarriorEntity1211 hero ? hero : EchoAccessorySystem1211.resolveAttackingEcho(source);
        LivingEntity attacker;
        if (echo != null) {
            if (mode != CONFLICT || !EchoAccessorySystem1211.isDirectAttack(source, echo)) return;
            attacker = echo.livingEntity();
        } else if (source.getEntity() instanceof Player player && (direct == player
                || direct instanceof Projectile projectile && projectile.getOwner() == player)) {
            attacker = player;
        } else return;
        Player other = controller(level, attacker);
        if (!enemies(owner, other)) return;
        EchoCombatState1211.of(owner).pvp().hit(mode, owner.getUUID(), attacker.getUUID(),
                mode == BRIEF ? EchoCombatState1211.of(other).pvp() : null, level.getGameTime());
    }

    static boolean allows(ServerLevel level, UUID ownerId, LivingEntity target) {
        if (!(target instanceof Player || target instanceof EchoWarriorEntity1211)) return true;
        int mode = TunerConfig.integer("pvpStyle");
        if (ownerId == null || mode == COOPERATIVE || mode == BRIEF && !(target instanceof Player)) return false;
        Player owner = level.getPlayerByUUID(ownerId);
        return owner != null && EchoCombatState1211.of(owner).mayRetaliate(mode, target.getUUID(), level.getGameTime())
                && enemies(owner, controller(level, target));
    }
}
