package com.yuriscat.echowarrior;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import java.util.Locale;

public final class ModSounds {
    private ModSounds() {}

    public enum Tuner {
        BOOT, HALT, TAB, PUSH, TICK, SNAP, UP, DOWN, ON, OFF, UNDO, HOVER, SAVE, DENY;
        private final ResourceLocation id = TunerVersion.id("tuner." + name().toLowerCase(Locale.ROOT));
        public final SoundEvent event = SoundEvent.createVariableRangeEvent(id);
        public ResourceLocation id() { return id; }
        public SoundEvent event() { return event; }
    }
}
