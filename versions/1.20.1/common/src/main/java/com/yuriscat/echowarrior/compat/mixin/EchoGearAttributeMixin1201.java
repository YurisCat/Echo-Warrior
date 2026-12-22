package com.yuriscat.echowarrior.compat.mixin;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.yuriscat.echowarrior.compat.entity.EchoWarriorEntity1201;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Only skip the two attribute operations. Equipment packets, callbacks and the original stack stay intact. */
@Mixin(LivingEntity.class)
public abstract class EchoGearAttributeMixin1201 {
    @WrapOperation(method = "collectEquipmentChanges", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/world/item/ItemStack;getAttributeModifiers(Lnet/minecraft/world/entity/EquipmentSlot;)Lcom/google/common/collect/Multimap;"), require = 1, allow = 1)
    private Multimap<Attribute, AttributeModifier> echoWarrior1201$removeOldView(ItemStack stack, EquipmentSlot slot,
            Operation<Multimap<Attribute, AttributeModifier>> original) {
        if ((Object)this instanceof EchoWarriorEntity1201 echo && echo.gearState().wasView(slot, stack)) return ImmutableMultimap.of();
        return original.call(stack, slot);
    }

    @WrapOperation(method = "collectEquipmentChanges", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/world/item/ItemStack;getAttributeModifiers(Lnet/minecraft/world/entity/EquipmentSlot;)Lcom/google/common/collect/Multimap;"), require = 1, allow = 1)
    private Multimap<Attribute, AttributeModifier> echoWarrior1201$applyNewView(ItemStack stack, EquipmentSlot slot,
            Operation<Multimap<Attribute, AttributeModifier>> original) {
        if ((Object)this instanceof EchoWarriorEntity1201 echo && echo.gearState().trackView(slot, stack)) return ImmutableMultimap.of();
        return original.call(stack, slot);
    }
}
