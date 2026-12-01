package com.yuriscat.echowarrior.compat.mixin;

import com.yuriscat.echowarrior.compat.item.EchoAccessorySystem1201;
import com.yuriscat.echowarrior.compat.item.EchoTalentSystem1201;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityAccessoryMixin1201 {
    // 1.20.1 has no NO_KNOCKBACK damage check; NO_IMPACT controls only its hurt feedback flag.
    @com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "hurt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;knockback(DDD)V"))
    private void echoWarrior1201$applyKnockbackTag(LivingEntity victim, double strength, double x, double z,
            com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original, DamageSource source, float amount) {
        if (!source.is(com.yuriscat.echowarrior.compat.ModTags1201.NO_KNOCKBACK)) original.call(victim, strength, x, z);
    }

    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void echoWarrior1201$applyAccessoryDodge(DamageSource source, float amount,
                                                      CallbackInfoReturnable<Boolean> callback) {
        LivingEntity victim = (LivingEntity)(Object)this;
        if (!com.yuriscat.echowarrior.compat.entity.EchoMeleeReach1201.allowsDamage(victim, source)
                || !com.yuriscat.echowarrior.compat.entity.EchoAssistPolicy1201.allowsDamage(victim, source)
                || !victim.level().isClientSide() && !EchoAccessorySystem1201.allowDamage(victim, source, amount)) {
            callback.setReturnValue(false);
        }
    }

    @ModifyVariable(method = "hurt", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float echoWarrior1201$applyOutgoingModifiers(float amount, DamageSource source) {
        LivingEntity victim = (LivingEntity)(Object)this;
        if (source.is(com.yuriscat.echowarrior.compat.ModDamageTypes1201.VIKING_CHAIN_LIGHTNING)
                || source.is(com.yuriscat.echowarrior.compat.ModDamageTypes1201.QUETZALCOATL_CURSE)
                || source.is(com.yuriscat.echowarrior.compat.ModDamageTypes1201.BLEEDING)
                || source.is(com.yuriscat.echowarrior.compat.ModDamageTypes1201.OBSIDIAN_WOUND)) return amount;
        if (!(victim.level() instanceof ServerLevel level)) return amount;
        var echo = EchoAccessorySystem1201.resolveAttackingEcho(source);
        float talented = echo == null ? amount : EchoTalentSystem1201.modifyOutgoingDamage(echo, victim, level, amount);
        return EchoAccessorySystem1201.modifyOutgoingDamage(victim, level, source, talented);
    }
}
