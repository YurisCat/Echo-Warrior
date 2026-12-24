package com.yuriscat.echowarrior.integration.mobenchants.mixin;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import com.yuriscat.echowarrior.integration.mobenchants.MobEnchantBooks;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "baguchi.enchantwithmob.utils.MobEnchantUtils", remap = false)
abstract class MobEnchantBookMixin {
    @Inject(method = "addItemMobEnchantToEntity", at = @At("HEAD"))
    private static void beforeBook(ItemStack book, LivingEntity target, LivingEntity user, @Coerce Object cap,
                                   CallbackInfoReturnable<Boolean> result, @Share("first") LocalIntRef first) {
        first.set(MobEnchantBooks.beforeBook(target, book));
    }

    @Inject(method = "addItemMobEnchantToEntity", at = @At("RETURN"))
    private static void afterBook(ItemStack book, LivingEntity target, LivingEntity user, @Coerce Object cap,
                                  CallbackInfoReturnable<Boolean> result, @Share("first") LocalIntRef first) {
        if (result.getReturnValueZ()) MobEnchantBooks.afterBook(target, first.get());
    }
}
