package com.yuriscat.echowarrior.compat.mixin;

import com.yuriscat.echowarrior.compat.entity.EchoWarriorEntity1201;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

@Mixin(ItemStack.class)
public abstract class EchoGearDurabilityMixin1201 {
    @Inject(method = "hurtAndBreak", at = @At("HEAD"), cancellable = true)
    private void echoWarrior1201$oneWearPerSwing(int amount, LivingEntity holder, Consumer<?> onBreak, CallbackInfo ci) {
        if (holder instanceof EchoWarriorEntity1201 echo && echo.gearState().waiveExtraDurability((ItemStack)(Object)this)) ci.cancel();
    }
}
