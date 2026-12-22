package com.yuriscat.echowarrior.compat.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Exercise the real equipment diff and snapshot pass without advancing the world's AI clocks. */
@Mixin(LivingEntity.class)
public interface EchoGearUpdateInvoker1211 {
    @Invoker("detectEquipmentUpdates") void echoWarrior$detectEquipmentUpdates();
}
