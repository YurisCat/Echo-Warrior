package com.yuriscat.echowarrior.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.yuriscat.echowarrior.item.DiscountedMerchant;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.trading.Merchant;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MerchantMenu.class)
abstract class MerchantSoundMixin {
    // Vanilla casts the merchant to Entity only for the quick-trade sound. The session still owns all prices.
    @ModifyExpressionValue(method = "playTradeSound", at = @At(value = "FIELD",
            target = "Lnet/minecraft/world/inventory/MerchantMenu;trader:Lnet/minecraft/world/item/trading/Merchant;"))
    private Merchant echoWarrior$soundSource(Merchant merchant) {
        return merchant instanceof DiscountedMerchant session ? session.soundSource() : merchant;
    }
}
