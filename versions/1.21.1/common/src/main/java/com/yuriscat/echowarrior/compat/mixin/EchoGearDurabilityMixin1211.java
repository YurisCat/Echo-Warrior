package com.yuriscat.echowarrior.compat.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.yuriscat.echowarrior.entity.EchoGearWear;
import com.yuriscat.echowarrior.compat.entity.EchoWarriorEntity1211;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Scope the adjustment to this equipped stack, including on loaders that discard the holder
 * in the inner overload. Item-specific energy/resource hooks run before the vanilla cost. */
@Mixin(ItemStack.class)
public abstract class EchoGearDurabilityMixin1211 implements EchoGearWear.View {
    @Unique private LivingEntity echoWarrior$wearer;

    @WrapMethod(method = "hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;)V")
    private void echoWarrior$boundWear(int amount, LivingEntity owner, EquipmentSlot slot, Operation<Void> original) {
        if (!(owner instanceof EchoWarriorEntity1211) && echoWarrior$wearer == null) {
            original.call(amount, owner, slot);
            return;
        }
        var previous = echoWarrior$wearer;
        echoWarrior$wearer = owner;
        try { original.call(amount, owner, slot); }
        finally { echoWarrior$wearer = previous; }
    }

    @Override
    public int echoWarrior$scaleWear(int amount) {
        if (!(echoWarrior$wearer instanceof EchoWarriorEntity1211 echo)) return amount;
        int slot = echo.echoEquipment().wearSlot((ItemStack)(Object)this);
        return slot < 0 ? amount : EchoGearWear.scale(amount, slot == 4, echoWarrior$wearer.getRandom());
    }
}
