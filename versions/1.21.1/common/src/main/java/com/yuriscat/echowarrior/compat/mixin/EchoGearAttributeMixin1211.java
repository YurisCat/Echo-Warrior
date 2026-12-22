package com.yuriscat.echowarrior.compat.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.yuriscat.echowarrior.compat.entity.EchoWarriorEntity1211;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.BiConsumer;

/** Keep both 1.21.1 equipment notifications and enchantments. Only suppress base item
 * modifiers on bound views, including any that NeoForge rebuilt during the equipment pass. */
@Mixin(LivingEntity.class)
public abstract class EchoGearAttributeMixin1211 {
    @WrapWithCondition(method = "collectEquipmentChanges", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/world/item/ItemStack;forEachModifier(Lnet/minecraft/world/entity/EquipmentSlot;Ljava/util/function/BiConsumer;)V"),
            require = 1, allow = 1)
    private boolean echoWarrior$removePhysical(ItemStack stack, EquipmentSlot slot,
                                               BiConsumer<Holder<Attribute>, AttributeModifier> consumer) {
        if (!((Object)this instanceof EchoWarriorEntity1211 echo) || !echo.echoEquipment().wasSummonerView(slot, stack)) return true;
        if (!echo.echoEquipment().applyEnchantedModifiers(stack, slot, consumer))
            EnchantmentHelper.stopLocationBasedEffects(stack, echo.livingEntity(), slot);
        return false;
    }

    @WrapWithCondition(method = "collectEquipmentChanges", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/world/item/ItemStack;forEachModifier(Lnet/minecraft/world/entity/EquipmentSlot;Ljava/util/function/BiConsumer;)V"),
            require = 1, allow = 1)
    private boolean echoWarrior$applyPhysical(ItemStack stack, EquipmentSlot slot,
                                              BiConsumer<Holder<Attribute>, AttributeModifier> consumer) {
        if (!((Object)this instanceof EchoWarriorEntity1211 echo) || !echo.echoEquipment().trackSummonerView(slot, stack)) return true;
        if (!echo.echoEquipment().applyEnchantedModifiers(stack, slot, consumer)
                && echo.livingEntity().level() instanceof ServerLevel level)
            EnchantmentHelper.runLocationChangedEffects(level, stack, echo.livingEntity(), slot);
        return false;
    }
}
