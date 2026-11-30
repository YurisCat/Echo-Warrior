package com.yuriscat.echowarrior;

import com.yuriscat.echowarrior.platform.RegistryRegistrar;
import net.minecraft.sounds.SoundEvent;

public final class ModSounds {
    public static final SoundEvent VIKING_HAMMER_ARC = SoundEvent.createVariableRangeEvent(EchoWarrior.id("viking_hammer_arc"));

    private ModSounds() {}

    public static void register(RegistryRegistrar<SoundEvent> registrar) {
        registrar.register(VIKING_HAMMER_ARC.location(), VIKING_HAMMER_ARC);
    }
}
