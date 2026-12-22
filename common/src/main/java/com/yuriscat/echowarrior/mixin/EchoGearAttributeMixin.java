package com.yuriscat.echowarrior.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.yuriscat.echowarrior.entity.EquippedEchoMob;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.BiConsumer;

/** Keep equipment notifications, synchronization and enchantments, but give each stat one owner. */
@Mixin(LivingEntity.class)
public abstract class EchoGearAttributeMixin {
    // Both loaders let other mods rebuild attributes before this call, even on a sanitized stack.
    @WrapWithCondition(method = "collectEquipmentChanges", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;forEachModifier(Lnet/minecraft/world/entity/EquipmentSlot;Ljava/util/function/BiConsumer;)V"),
            require = 1, allow = 1)
    private boolean echoWarrior$applyPhysicalModifiers(ItemStack stack, EquipmentSlot slot, BiConsumer<?, ?> consumer) {
        return !((Object)this instanceof EquippedEchoMob echo) || !echo.trackSummonerView(slot, stack);
    }

    // A removal can target a copy of the previous stack after a swap, or the breaking stack itself.
    @WrapWithCondition(method = "stopLocationBasedEffects", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;forEachModifier(Lnet/minecraft/world/entity/EquipmentSlot;Ljava/util/function/BiConsumer;)V"),
            require = 1, allow = 1)
    private boolean echoWarrior$removePhysicalModifiers(ItemStack stack, EquipmentSlot slot, BiConsumer<?, ?> consumer) {
        return !((Object)this instanceof EquippedEchoMob echo) || !echo.wasSummonerView(slot, stack);
    }
}
