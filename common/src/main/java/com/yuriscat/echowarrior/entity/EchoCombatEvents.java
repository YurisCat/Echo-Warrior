package com.yuriscat.echowarrior.entity;

import com.yuriscat.echowarrior.ModEffects;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;

public final class EchoCombatEvents {
	// NeoForge discards getDamageAfterMagicAbsorb's return and uses a damage container.
	// Its Pre event must be the sole place where shields and energy are spent.
	private static boolean usesDamageEvent;

	public static void useDamageEvent() { usesDamageEvent = true; }
	public static boolean usesDamageEvent() { return usesDamageEvent; }

	public static float modifyFinalDamage(LivingEntity victim, net.minecraft.world.damagesource.DamageSource source, float remaining) {
		if (!(remaining > 0) || !Float.isFinite(remaining) || !(victim.level() instanceof ServerLevel level)) return remaining;
		// Scale the post-armor amount once for the whole formation, including the owner.
		if (victim.hasEffect(ModEffects.SHIELDS_RAISED)) {
			level.sendParticles(net.minecraft.core.particles.ParticleTypes.ENCHANT,
					victim.getX(), victim.getY() + victim.getBbHeight() * 0.6, victim.getZ(), 3, 0.2, 0.25, 0.2, 0.0);
			remaining *= 0.85F;
		}
		return victim instanceof EquippedEchoMob echo ? echo.applyProtection(source, remaining) : remaining;
	}

	private EchoCombatEvents() {
	}

	public static void initialize() {
	}

	public static void clearPersistentCombatEffects(LivingEntity entity) {
		entity.removeEffect(ModEffects.LEGACY_SOLDIER_FORMATION);
		entity.removeEffect(ModEffects.WEAPONS_RAISED);
		entity.removeEffect(ModEffects.SHIELDS_RAISED);
		entity.removeEffect(ModEffects.HUITZILOPOCHTLI_BLESSING);
	}

	public static void afterDamage(
			LivingEntity victim,
			net.minecraft.world.damagesource.DamageSource source,
			float baseDamageTaken,
			float damageTaken,
			boolean blocked
	) {
		if (!(victim.level() instanceof ServerLevel level) || blocked || damageTaken <= 0.0F) return;
		if (victim instanceof Creeper creeper && source.getDirectEntity() != null) {
			CatGodCreeperSystem.onDirectlyDamaged(level, creeper);
		}
		if (!(source.getEntity() instanceof LivingEntity attacker) || source.getDirectEntity() == null) return;
		if (victim instanceof AztecWarriorEchoEntity aztec) {
			aztec.tryApplyCurse(level, attacker);
			return;
		}
		for (AztecWarriorEchoEntity aztec : level.getEntitiesOfClass(
				AztecWarriorEchoEntity.class,
				victim.getBoundingBox().inflate(128.0),
				candidate -> candidate.isAlive() && victim.getUUID().equals(candidate.getOwnerUuid())
		)) {
			aztec.tryApplyCurse(level, attacker);
			break;
		}
	}
}
