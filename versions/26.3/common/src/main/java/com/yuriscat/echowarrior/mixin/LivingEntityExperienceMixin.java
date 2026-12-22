package com.yuriscat.echowarrior.mixin;

import com.yuriscat.echowarrior.item.EchoTalentSystem;
import com.yuriscat.echowarrior.progress.EchoExperienceSystem;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingEntityExperienceMixin {
	// Death events run before loot on NeoForge and after it on Fabric. Observe the
	// common loot path instead, including the result of any loader XP adjustment.
	@Unique private int echoWarrior$droppedXp;

	@Inject(method = "dropAllDeathLoot", at = @At("HEAD"))
	private void echoWarrior$beginDeathLoot(ServerLevel level, DamageSource source, CallbackInfo ci) {
		echoWarrior$droppedXp = -1;
	}

	@ModifyArg(method = "dropExperience", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/ExperienceOrb;award(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/Vec3;I)V"),
			index = 2)
	private int echoWarrior$observeExperienceDrop(int amount) {
		echoWarrior$droppedXp = Math.max(0, amount);
		return amount;
	}

	@Inject(method = "dropAllDeathLoot", at = @At("RETURN"))
	private void echoWarrior$finishDeathLoot(ServerLevel level, DamageSource source, CallbackInfo ci) {
		LivingEntity victim = (LivingEntity)(Object)this;
		int reward = echoWarrior$droppedXp;
		EchoExperienceSystem.afterDeath(victim, source, reward);
		if (reward > 0) EchoTalentSystem.awardMentorBonus(victim, source, reward);
	}
}
