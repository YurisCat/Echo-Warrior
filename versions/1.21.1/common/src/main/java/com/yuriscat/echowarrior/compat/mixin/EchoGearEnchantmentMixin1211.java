package com.yuriscat.echowarrior.compat.mixin;

import com.yuriscat.echowarrior.entity.EchoGearWear;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** NeoForge forwards through a different ItemStack overload. Both loaders converge here
 * after resource hooks and before Unbreaking, with the actual stack still in scope. */
@Mixin(EnchantmentHelper.class)
public abstract class EchoGearEnchantmentMixin1211 {
    @ModifyVariable(method = "processDurabilityChange(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;I)I",
            at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 1, allow = 1)
    private static int echoWarrior$adjustDurability(int amount, ServerLevel level, ItemStack stack, int originalAmount) {
        return ((EchoGearWear.View)(Object)stack).echoWarrior$scaleWear(amount);
    }
}
