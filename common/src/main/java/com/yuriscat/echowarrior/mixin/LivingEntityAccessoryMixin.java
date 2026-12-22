package com.yuriscat.echowarrior.mixin;

import com.yuriscat.echowarrior.item.EchoAccessorySystem;
import com.yuriscat.echowarrior.item.VikingAccessoryCombat;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.yuriscat.echowarrior.item.EchoTalentSystem;
import com.yuriscat.echowarrior.progress.EchoExperienceSystem;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.yuriscat.echowarrior.entity.EchoAssistPolicy;
import com.yuriscat.echowarrior.entity.EchoCombatState;
import com.yuriscat.echowarrior.entity.EchoPvp;
import com.yuriscat.echowarrior.entity.EchoWarriorEntity;

@Mixin(LivingEntity.class)
public abstract class LivingEntityAccessoryMixin {
	// Observe actual health loss for melee, arrows and lethal hits on both loaders.
	@WrapOperation(method = "hurtServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;actuallyHurt(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)V"))
	private void echoWarrior$afterHealthLoss(LivingEntity victim, ServerLevel level, DamageSource source, float amount, Operation<Void> original) {
		float before = victim.getHealth();
		float absorption = victim.getAbsorptionAmount();
		original.call(victim, level, source, amount);
		if (victim.getHealth() < before || victim.getAbsorptionAmount() < absorption) {
			if (victim instanceof EchoWarriorEntity) EchoCombatState.of(victim).markCombat(victim.tickCount);
			EchoPvp.record(victim, source);
			EchoExperienceSystem.recordDamage(victim, source);
		}
		if (victim.getHealth() < before) VikingAccessoryCombat.afterHealthLoss(level, victim, source);
	}

	@ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private float echoWarrior$applyAccessoryCritical(float amount, ServerLevel level, DamageSource source) {
		LivingEntity victim = (LivingEntity)(Object)this;
        if (source.is(com.yuriscat.echowarrior.ModDamageTypes.VIKING_CHAIN_LIGHTNING)
                || source.is(com.yuriscat.echowarrior.ModDamageTypes.QUETZALCOATL_CURSE)
                || source.is(com.yuriscat.echowarrior.ModDamageTypes.BLEEDING)
                || source.is(com.yuriscat.echowarrior.ModDamageTypes.OBSIDIAN_WOUND)) return amount;
		float talented = EchoTalentSystem.modifyOutgoingDamage(victim, level, source, amount);
		return EchoAccessorySystem.modifyOutgoingDamage(victim, level, source, talented);
	}

    @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
    private void echoWarrior$protectAssistedTargets(ServerLevel level, DamageSource source, float amount,
            CallbackInfoReturnable<Boolean> callback) {
        if (!com.yuriscat.echowarrior.entity.EchoMeleeReach.allowsDamage((LivingEntity)(Object)this, source)
                || !EchoAssistPolicy.allowsDamage((LivingEntity)(Object)this, source)) callback.setReturnValue(false);
    }
}
