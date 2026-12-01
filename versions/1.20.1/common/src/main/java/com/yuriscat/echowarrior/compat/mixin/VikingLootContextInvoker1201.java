package com.yuriscat.echowarrior.compat.mixin;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.storage.loot.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LootContext.class)
public interface VikingLootContextInvoker1201 {
    @Invoker("<init>")
    static LootContext echoWarrior$plunderContext(LootParams params, RandomSource random, LootDataResolver resolver) {
        throw new AssertionError();
    }
}
