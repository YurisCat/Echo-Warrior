package com.yuriscat.echowarrior;

import com.yuriscat.echowarrior.platform.RegistryRegistrar;
import net.minecraft.sounds.SoundEvent;

import java.util.Locale;

public final class ModSounds {
    public static final SoundEvent VIKING_HAMMER_ARC = SoundEvent.createVariableRangeEvent(EchoWarrior.id("viking_hammer_arc"));

    public enum Tuner {
        BOOT, HALT, TAB, PUSH, TICK, SNAP, UP, DOWN, ON, OFF, UNDO, HOVER, SAVE, DENY;

        public final SoundEvent event = SoundEvent.createVariableRangeEvent(
                EchoWarrior.id("tuner." + name().toLowerCase(Locale.ROOT)));
    }

    private ModSounds() {}

    public static void register(RegistryRegistrar<SoundEvent> registrar) {
        registrar.register(VIKING_HAMMER_ARC.location(), VIKING_HAMMER_ARC);
        for (Tuner cue : Tuner.values()) registrar.register(cue.event.location(), cue.event);
    }
}
