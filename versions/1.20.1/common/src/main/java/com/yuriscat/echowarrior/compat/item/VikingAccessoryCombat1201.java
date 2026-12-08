package com.yuriscat.echowarrior.compat.item;

import com.yuriscat.echowarrior.compat.ModDamageTypes1201;
import com.yuriscat.echowarrior.compat.ModContent1201;
import com.yuriscat.echowarrior.compat.ModParticles1201;
import com.yuriscat.echowarrior.compat.ModSounds1201;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSavedData1201;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSystem1201;
import com.yuriscat.echowarrior.compat.entity.EchoCombatState1201;
import com.yuriscat.echowarrior.compat.entity.EchoWarriorEntity1201;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

public final class VikingAccessoryCombat1201 {
    private static final int HOP_SPACING_TICKS = 5;
    private static final int MAX_HOPS = 4;
    private record Chain(UUID attacker, long generation, UUID from, Set<UUID> visited, float damage, long nextAt) {}
    private static final Map<ServerLevel, List<Chain>> CHAINS = new WeakHashMap<>();
    private record Strike(UUID direct, long tick) {}
    private record Hit(EchoWarriorEntity1201 echo, LivingEntity origin, float arcDamage) {}
    private static final Map<ServerLevel, Map<Strike, Hit>> PENDING = new WeakHashMap<>();

    private VikingAccessoryCombat1201() {}

    static boolean isOathTarget(EchoWarriorEntity1201 echo, LivingEntity victim) {
        return echo.getOwner() instanceof Player owner && EchoCombatState1201.of(owner).lastDirectTargetIs(victim.getUUID());
    }

    public static void afterHealthLoss(ServerLevel level, LivingEntity victim, DamageSource source) {
        Entity direct = source.getDirectEntity();
        if (source.getEntity() instanceof Player owner && !source.is(DamageTypes.THORNS) && (direct == owner
                || direct instanceof Projectile projectile && projectile.getOwner() == owner)) {
            EchoCombatState1201.of(owner).rememberDirectTarget(victim.getUUID());
        }
        if (victim instanceof EchoWarriorEntity1201 defender && victim.isAlive()
                && EchoAccessorySystem1201.has(defender, ModContent1201.VIKING_TORTOISE_BROOCH_ACCESSORY)) {
            var binding = currentBinding(level, defender);
            long now = level.getGameTime();
            if (binding != null && now >= binding.broochReady()) {
                binding.startBroochCooldown(now);
                EchoBindingSavedData1201.get(level.getServer()).setDirty();
                victim.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 1));
            }
        }
        EchoWarriorEntity1201 echo = EchoAccessorySystem1201.resolveAttackingEcho(source);
        if (echo == null || !EchoAccessorySystem1201.isDirectAttack(source, echo)) return;
        var accessories = EchoAccessorySystem1201.installedAccessories(echo);
        if (EchoAccessorySystem1201.contains(accessories, ModContent1201.VIKING_OATH_ARM_RING_ACCESSORY) && isOathTarget(echo, victim)) {
            level.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY() + victim.getBbHeight() * 0.55, victim.getZ(), 12, 0.25, 0.35, 0.25, 0.2);
        }
        if (!EchoAccessorySystem1201.contains(accessories, ModContent1201.VIKING_THORS_HAMMER_ACCESSORY)) return;
        var binding = currentBinding(level, echo);
        long tick = level.getGameTime();
        if (binding == null || tick < binding.hammerReady()) return;
        // Some sweeping attacks enumerate their primary target after the splash victims.
        // Finish the original attack before applying any independent arc damage.
        var strikes = PENDING.computeIfAbsent(level, ignored -> new LinkedHashMap<>());
        var strike = new Strike(direct.getUUID(), tick);
        if (!strikes.containsKey(strike) || echo.livingEntity() instanceof Mob mob && mob.getTarget() == victim) {
            float damage = (float)(echo.livingEntity().getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.30);
            strikes.put(strike, new Hit(echo, victim, damage));
        }
    }

    private static EchoBindingSavedData1201.Binding currentBinding(ServerLevel level, EchoWarriorEntity1201 echo) {
        var binding = EchoBindingSavedData1201.get(level.getServer()).get(echo.getSummonerUuid());
        return binding != null && binding.active() && binding.generation() == echo.getBindingGeneration()
                && echo.livingEntity().getUUID().equals(binding.spiritId()) ? binding : null;
    }

    static void flushLightning(ServerLevel level) {
        long now = level.getGameTime();
        advanceLightning(level, now);
        var hits = PENDING.remove(level);
        if (hits == null) return;
        for (Hit hit : hits.values()) {
            EchoWarriorEntity1201 echo = hit.echo();
            if (!(echo.livingEntity() instanceof Mob attacker) || !attacker.isAlive() || attacker.isRemoved()
                    || attacker.level() != level || !EchoAccessorySystem1201.has(echo, ModContent1201.VIKING_THORS_HAMMER_ACCESSORY)) continue;
            var binding = currentBinding(level, echo);
            if (binding == null || now < binding.hammerReady()) continue;
            Set<UUID> visited = new HashSet<>();
            LivingEntity from = hit.origin();
            visited.add(from.getUUID());
            if (from.isRemoved() || from.level() != level || nextEnemy(level, attacker, echo.getOwner(), from, visited) == null
                    || attacker.getRandom().nextFloat() >= 0.25F) continue;
            binding.startHammerCooldown(now);
            EchoBindingSavedData1201.get(level.getServer()).setDirty();
            CHAINS.computeIfAbsent(level, ignored -> new ArrayList<>()).add(new Chain(attacker.getUUID(),
                    binding.generation(), from.getUUID(), visited, hit.arcDamage(), now + HOP_SPACING_TICKS));
        }
    }

    static void advanceLightning(ServerLevel level, long now) {
        var chains = CHAINS.get(level);
        if (chains == null) return;
        for (var it = chains.listIterator(); it.hasNext();) {
            Chain chain = it.next();
            if (chain.nextAt() > now) continue;
            if (!(level.getEntity(chain.attacker()) instanceof Mob attacker) || !attacker.isAlive()
                    || !(attacker instanceof EchoWarriorEntity1201 echo) || echo.getBindingGeneration() != chain.generation()
                    || currentBinding(level, echo) == null || !EchoAccessorySystem1201.has(echo, ModContent1201.VIKING_THORS_HAMMER_ACCESSORY)
                    || !(level.getEntity(chain.from()) instanceof LivingEntity from)) {
                it.remove();
                continue;
            }
            LivingEntity next = nextEnemy(level, attacker, echo.getOwner(), from, chain.visited());
            if (next == null) {
                it.remove();
                continue;
            }
            playArc(level, from.getBoundingBox().getCenter(), next.getBoundingBox().getCenter());
            next.hurt(ModDamageTypes1201.source(level, ModDamageTypes1201.VIKING_CHAIN_LIGHTNING, attacker), chain.damage());
            chain.visited().add(next.getUUID());
            if (chain.visited().size() == MAX_HOPS + 1) it.remove();
            else it.set(new Chain(chain.attacker(), chain.generation(), next.getUUID(), chain.visited(), chain.damage(), now + HOP_SPACING_TICKS));
        }
        if (chains.isEmpty()) CHAINS.remove(level);
    }

    private static LivingEntity nextEnemy(ServerLevel level, Mob attacker, LivingEntity owner, LivingEntity from, Set<UUID> visited) {
        return level.getEntitiesOfClass(LivingEntity.class, from.getBoundingBox().inflate(4), target ->
                target.isAlive() && !visited.contains(target.getUUID()) && from.distanceToSqr(target) <= 16
                && (target instanceof Enemy || target == attacker.getTarget() || target == EchoCombatState1201.lastHostileAttacker(attacker)
                    || target instanceof Mob mob && (mob.getTarget() == attacker || owner != null && mob.getTarget() == owner))
                && attacker.canAttack(target) && from.hasLineOfSight(target)).stream()
                .min(Comparator.<LivingEntity>comparingDouble(from::distanceToSqr).thenComparing(Entity::getId)).orElse(null);
    }

    private static void playArc(ServerLevel level, Vec3 start, Vec3 end) {
        var random = level.getRandom();
        float volume = 0.95F + random.nextFloat() * 0.10F;
        float pitch = 0.90F + random.nextFloat() * 0.20F;
        level.playSound(null, end.x, end.y, end.z, ModSounds1201.VIKING_HAMMER_ARC, SoundSource.PLAYERS, volume, pitch);
        Vec3 span = end.subtract(start);
        level.sendParticles(ModParticles1201.VIKING_HAMMER_ARC, start.x, start.y, start.z, 0, span.x, span.y, span.z, 1);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, end.x, end.y, end.z, 2, 0.07, 0.07, 0.07, 0.025);
    }
}
