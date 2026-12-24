package com.yuriscat.echowarrior.integration.mobenchants.mixin;

import com.yuriscat.echowarrior.integration.mobenchants.MobEnchantAccess;
import com.yuriscat.echowarrior.integration.mobenchants.MobEnchantBooks;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = MobEnchantAccess.STORAGE, remap = false)
abstract class MobEnchantRemovalMixin {
    @Inject(method = "removeAllMobEnchant", at = @At("RETURN"))
    private void clearSavedBooks(LivingEntity target, CallbackInfo ci) {
        MobEnchantBooks.clear(target);
    }

    @Inject(method = "removeMobEnchantFromOwner", at = @At("RETURN"))
    private void restoreAfterCasterLeaves(LivingEntity target, CallbackInfo ci) {
        MobEnchantBooks.restoreAfterCasterLeaves(target);
    }
}
