package com.yuriscat.echowarrior.compat;

import java.util.function.BiConsumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

public final class ModSounds1211 {
    public static final SoundEvent VIKING_HAMMER_ARC = SoundEvent.createVariableRangeEvent(ModContent1211.id("viking_hammer_arc"));

    private ModSounds1211() {}

    public static void register(BiConsumer<ResourceLocation, SoundEvent> registrar) {
        registrar.accept(ModContent1211.id("viking_hammer_arc"), VIKING_HAMMER_ARC);
        for (var cue : com.yuriscat.echowarrior.ModSounds.Tuner.values()) registrar.accept(cue.id(), cue.event());
    }
}
