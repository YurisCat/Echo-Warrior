package com.yuriscat.echowarrior.compat.menu;

import java.util.function.Consumer;
import net.minecraft.world.inventory.DataSlot;

/** Four 16-bit words carry whole health points or tenths of attack and armor without clipping. */
final class LongDataSlot1211 {
    private final WideDataSlot1211 low = new WideDataSlot1211();
    private final WideDataSlot1211 high = new WideDataSlot1211();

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
