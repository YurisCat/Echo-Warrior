package com.yuriscat.echowarrior.compat.mixin;

import com.yuriscat.echowarrior.compat.entity.EchoCombatState1211;
import com.yuriscat.echowarrior.compat.entity.EchoPvp1211;
import com.yuriscat.echowarrior.compat.entity.EchoWarriorEntity1211;
import com.yuriscat.echowarrior.compat.progress.EchoExperienceSystem1211;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.yuriscat.echowarrior.compat.item.EchoAccessorySystem1211;
import com.yuriscat.echowarrior.compat.item.EchoTalentSystem1211;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityAccessoryMixin1211 {
	// Observe actual health loss for melee, arrows and lethal hits on both loaders.
	@WrapOperation(method = "hurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;actuallyHurt(Lnet/minecraft/world/damagesource/DamageSource;F)V"))
	private void echoWarrior$afterHealthLoss(LivingEntity victim, DamageSource source, float amount, Operation<Void> original) {
		float before = victim.getHealth();
		float absorption = victim.getAbsorptionAmount();
		original.call(victim, source, amount);
		if (victim.level() instanceof ServerLevel && (victim.getHealth() < before || victim.getAbsorptionAmount() < absorption)) {
			if (victim instanceof EchoWarriorEntity1211) EchoCombatState1211.of(victim).markCombat(victim.tickCount);
			EchoPvp1211.record(victim, source);
			EchoExperienceSystem1211.recordDamage(victim, source);
		}
		if (victim.level() instanceof ServerLevel level && victim.getHealth() < before) com.yuriscat.echowarrior.compat.item.VikingAccessoryCombat1211.afterHealthLoss(level, victim, source);
	}
    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void echoWarrior1211$applyAccessoryDodge(DamageSource source, float amount,
                                                      CallbackInfoReturnable<Boolean> callback) {
        LivingEntity victim = (LivingEntity)(Object)this;
        if (!com.yuriscat.echowarrior.compat.entity.EchoMeleeReach1211.allowsDamage(victim, source)
                || !com.yuriscat.echowarrior.compat.entity.EchoAssistPolicy1211.allowsDamage(victim, source)
                || !victim.level().isClientSide() && !EchoAccessorySystem1211.allowDamage(victim, source, amount)) {
            callback.setReturnValue(false);
        }
    }

    @ModifyVariable(method = "hurt", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float echoWarrior1211$applyOutgoingModifiers(float amount, DamageSource source) {
        LivingEntity victim = (LivingEntity)(Object)this;
        if (source.is(com.yuriscat.echowarrior.compat.ModDamageTypes1211.VIKING_CHAIN_LIGHTNING)
                || source.is(com.yuriscat.echowarrior.compat.ModDamageTypes1211.QUETZALCOATL_CURSE)
                || source.is(com.yuriscat.echowarrior.compat.ModDamageTypes1211.BLEEDING)
                || source.is(com.yuriscat.echowarrior.compat.ModDamageTypes1211.OBSIDIAN_WOUND)) return amount;
        if (!(victim.level() instanceof ServerLevel level)) return amount;
        var echo = EchoAccessorySystem1211.resolveAttackingEcho(source);
        float talented = echo == null ? amount : EchoTalentSystem1211.modifyOutgoingDamage(echo, victim, level, amount);
        return EchoAccessorySystem1211.modifyOutgoingDamage(victim, level, source, talented);
    }
}
