package com.yuriscat.echowarrior.compat.forge.integration.mixin;

import com.yuriscat.echowarrior.compat.integration.MobEnchantRelic1201;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "baguchan.enchantwithmob.capability.MobEnchantCapability", remap = false)
abstract class MobEnchantRemovalMixin {
    @Inject(method = "removeAllMobEnchant", at = @At("RETURN"))
    private void clearSavedBooks(LivingEntity entity, CallbackInfo ci) {
        MobEnchantRelic1201.clear(entity);
    }

    @Inject(method = "removeMobEnchantFromOwner", at = @At("RETURN"))
    private void restoreBooksAfterCasterLeaves(LivingEntity entity, CallbackInfo ci) {
        MobEnchantRelic1201.restoreAfterCasterLeaves(entity);
    }
}
