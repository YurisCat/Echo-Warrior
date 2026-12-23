package com.yuriscat.echowarrior.compat.mixin;

import com.yuriscat.echowarrior.compat.entity.EchoWarriorEntity1201;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.yuriscat.echowarrior.entity.EchoGearWear;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;

@Mixin(ItemStack.class)
public abstract class EchoGearDurabilityMixin1201 {
    @Inject(method = "hurtAndBreak", at = @At("HEAD"), cancellable = true)
    private void echoWarrior1201$oneWearPerSwing(int amount, LivingEntity holder, Consumer<?> onBreak, CallbackInfo ci) {
        if (holder instanceof EchoWarriorEntity1201 echo && echo.gearState().waiveExtraDurability((ItemStack)(Object)this)) ci.cancel();
    }

    // Forge's item.damageItem may pay energy instead. Only scale the remaining durability.
    @WrapOperation(method = "hurtAndBreak", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;hurt(ILnet/minecraft/util/RandomSource;Lnet/minecraft/server/level/ServerPlayer;)Z"))
    private boolean echoWarrior1201$wear(ItemStack stack, int amount, RandomSource random, ServerPlayer player,
                                         Operation<Boolean> original, int requested, LivingEntity holder, Consumer<?> onBreak) {
        if (holder instanceof EchoWarriorEntity1201 echo) {
            int slot = echo.gearState().wearSlot(stack);
            if (slot >= 0) amount = EchoGearWear.scale(amount, slot == 4, random);
        }
        return original.call(stack, amount, random, player);
    }
}
