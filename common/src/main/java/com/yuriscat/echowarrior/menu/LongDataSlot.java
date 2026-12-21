package com.yuriscat.echowarrior.menu;

import java.util.function.Consumer;
import net.minecraft.world.inventory.DataSlot;

/** High-level health and damage in tenths can exceed 32 bits when both multipliers are active. */
final class LongDataSlot {
    private final WideDataSlot low = new WideDataSlot();
    private final WideDataSlot high = new WideDataSlot();

    void register(Consumer<DataSlot> register) {
        low.register(register);
        high.register(register);
    }

    long get() {
        return Integer.toUnsignedLong(low.get()) | ((long)high.get() << 32);
    }

    void set(long value) {
        low.set((int)value);
        high.set((int)(value >>> 32));
    }
}
