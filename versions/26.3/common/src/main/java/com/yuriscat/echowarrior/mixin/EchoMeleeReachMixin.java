package com.yuriscat.echowarrior.mixin;

import com.yuriscat.echowarrior.entity.EchoMeleeReach;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.yuriscat.echowarrior.ModEffects;

@Mixin(Mob.class)
public abstract class EchoMeleeReachMixin {
    @Inject(method = "serverAiStep", at = @At("HEAD"), cancellable = true)
    private void echoWarrior$stun(CallbackInfo callback) {
        if (((Mob)(Object)this).hasEffect(ModEffects.HOOK_STUN)) callback.cancel();
    }

    @ModifyVariable(method = "getAttackBoundingBox", at = @At("HEAD"), argsOnly = true)
    private double echoWarrior$reduceExternalReach(double reach) {
        return EchoMeleeReach.restricted((Mob)(Object)this) ? reach * 0.2 : reach;
    }
}
