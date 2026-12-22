package com.yuriscat.echowarrior.compat.integration.petmixin;

import com.yuriscat.echowarrior.compat.entity.EchoWarriorEntity1201;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.github.yzqdev.pethome.network.PropertiesMessage", remap = false)
public abstract class PetHomeFabricTagMixin1201 {
    @Inject(method = "handleEntityTagUpdateFromClient", at = @At("HEAD"), cancellable = true)
    private static void echoWarrior$serverOwnedCollars(ServerPlayer player, CompoundTag data, CallbackInfo ci) {
        if (player.level().getEntity(data.getInt("EntityId")) instanceof EchoWarriorEntity1201) ci.cancel();
    }
}
