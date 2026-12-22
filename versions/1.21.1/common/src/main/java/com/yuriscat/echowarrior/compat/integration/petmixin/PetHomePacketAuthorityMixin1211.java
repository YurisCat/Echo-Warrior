package com.yuriscat.echowarrior.compat.integration.petmixin;
import com.yuriscat.echowarrior.compat.integration.PetCollarCompat1211;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Pseudo
@Mixin(targets = {"com.github.yzqdev.pethome.network.PropertiesMessage", "com.github.yzqdev.pethome.network.EntityDataTagUpdatePacket"}, remap = false)
public abstract class PetHomePacketAuthorityMixin1211 {
    @Inject(method = {"handleServer", "handle"}, at = @At("HEAD"), cancellable = true)
    private static void echoWarrior$serverOwnedCollars(@Coerce Object message, @Coerce Object context, CallbackInfo ci) {
        if (PetCollarCompat1211.interceptRawPacket(message, context, message.getClass().getName())) ci.cancel();
    }
}
