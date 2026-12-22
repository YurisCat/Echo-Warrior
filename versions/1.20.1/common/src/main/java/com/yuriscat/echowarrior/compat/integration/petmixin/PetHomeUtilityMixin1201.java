package com.yuriscat.echowarrior.compat.integration.petmixin;

import com.yuriscat.echowarrior.compat.integration.PetCollarCompat1201;
import com.yuriscat.echowarrior.compat.entity.EchoWarriorEntity1201;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Pseudo
@Mixin(targets = "com.github.yzqdev.pethome.server.entity.TameableUtils", remap = false)
public abstract class PetHomeUtilityMixin1201 {
    @Inject(target = @Desc(value = "setHealingAuraTime", args = {LivingEntity.class, int.class}), at = @At("RETURN"))
    private static void echoWarrior$saveHealingCooldown(LivingEntity entity, int time, CallbackInfo ci) {
        PetCollarCompat1201.capture(entity);
    }

    @Inject(target = @Desc(value = "getPetBedPos", args = {LivingEntity.class}, ret = BlockPos.class),
            at = @At("HEAD"), cancellable = true)
    private static void echoWarrior$noIndependentRespawn(LivingEntity entity, CallbackInfoReturnable<BlockPos> ci) {
        if (entity instanceof EchoWarriorEntity1201) ci.setReturnValue(null);
    }

    @Inject(target = @Desc(value = "setPetBedPos", args = {LivingEntity.class, BlockPos.class}),
            at = @At("HEAD"), cancellable = true)
    private static void echoWarrior$rejectBedBinding(LivingEntity entity, BlockPos bed, CallbackInfo ci) {
        if (entity instanceof EchoWarriorEntity1201) {
            PetCollarCompat1201.explainRestriction(entity);
            ci.cancel();
        }
    }

    @Inject(target = @Desc(value = "isValidTeleporter", args = {LivingEntity.class, Mob.class}, ret = boolean.class),
            at = @At("HEAD"), cancellable = true)
    private static void echoWarrior$keepBindingTeleport(LivingEntity owner, Mob animal, CallbackInfoReturnable<Boolean> ci) {
        if (animal instanceof EchoWarriorEntity1201) ci.setReturnValue(false);
    }
}
