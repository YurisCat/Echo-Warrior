package com.yuriscat.echowarrior.compat.integration.petmixin;

import com.yuriscat.echowarrior.compat.integration.PetCollarCompat1201;
import com.yuriscat.echowarrior.compat.entity.EchoWarriorEntity1201;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

/** Bind to the real owner implementation, including direct calls inside split Pet Home builds. */
@Pseudo
@Mixin(targets = {"com.github.yzqdev.pethome.server.entity.TameableUtils", "com.github.yzqdev.pethome.server.entity.PetOwnershipUtils"}, remap = false)
public abstract class PetHomeOwnershipMixin1201 {
    @Inject(method = "isTamed", at = @At("HEAD"), cancellable = true)
    private static void echoWarrior$currentOwner(net.minecraft.world.entity.Entity entity, CallbackInfoReturnable<Boolean> ci) {
        if (entity instanceof EchoWarriorEntity1201) ci.setReturnValue(PetCollarCompat1201.ownerId(entity) != null);
    }
    @Inject(method = "couldBeTamed", at = @At("HEAD"), cancellable = true)
    private static void echoWarrior$recognizeOwnedWarrior(net.minecraft.world.entity.Entity entity, CallbackInfoReturnable<Boolean> ci) {
        if (entity instanceof EchoWarriorEntity1201) ci.setReturnValue(true);
    }
    @Inject(method = "getOwnerUUIDOf", at = @At("HEAD"), cancellable = true)
    private static void echoWarrior$ownerUuid(net.minecraft.world.entity.Entity entity, CallbackInfoReturnable<java.util.UUID> ci) {
        if (entity instanceof EchoWarriorEntity1201) ci.setReturnValue(PetCollarCompat1201.ownerId(entity));
    }
    @Inject(method = "getOwnerOf", at = @At("HEAD"), cancellable = true)
    private static void echoWarrior$owner(net.minecraft.world.entity.Entity entity, CallbackInfoReturnable<net.minecraft.world.entity.Entity> ci) {
        if (entity instanceof EchoWarriorEntity1201) {
            var id = PetCollarCompat1201.ownerId(entity);
            ci.setReturnValue(id == null ? null : entity.level().getPlayerByUUID(id));
        }
    }
    @Inject(method = "isPetOf", at = @At("HEAD"), cancellable = true)
    private static void echoWarrior$interactionOwner(net.minecraft.world.entity.player.Player player,
            net.minecraft.world.entity.Entity entity, CallbackInfoReturnable<Boolean> ci) {
        if (entity instanceof EchoWarriorEntity1201) ci.setReturnValue(player.getUUID().equals(PetCollarCompat1201.ownerId(entity)));
    }
    @Inject(method = "hasSameOwnerAsOneWay", at = @At("HEAD"), cancellable = true)
    private static void echoWarrior$sharedOwner(net.minecraft.world.entity.Entity first, net.minecraft.world.entity.Entity second,
            CallbackInfoReturnable<Boolean> ci) {
        if (first instanceof EchoWarriorEntity1201 || second instanceof EchoWarriorEntity1201) {
            var owner = PetCollarCompat1201.comparisonOwner(first);
            ci.setReturnValue(owner != null && owner.equals(PetCollarCompat1201.comparisonOwner(second)));
        }
    }
}
