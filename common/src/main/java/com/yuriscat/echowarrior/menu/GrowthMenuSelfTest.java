package com.yuriscat.echowarrior.menu;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundContainerSetDataPacket;
import net.minecraft.world.inventory.DataSlot;
import java.util.ArrayList;

/** Real vanilla/loader packet round-trip, including the signed-short boundary. */
public final class GrowthMenuSelfTest {
    public static void run() {
        var source = new WideDataSlot();
        var target = new WideDataSlot();
        var largeSource = new LongDataSlot();
        var largeTarget = new LongDataSlot();
        var sending = new ArrayList<DataSlot>();
        var receiving = new ArrayList<DataSlot>();
        source.register(sending::add); target.register(receiving::add);
        largeSource.register(sending::add); largeTarget.register(receiving::add);
        for (int value : new int[]{0, 100, 5000, 32767, 32768, 65535, 65536, 1000000, Float.floatToIntBits(35.310344F), Float.floatToIntBits(123456.789F), Integer.MAX_VALUE}) {
            source.set(value);
            long large = ((long)value << 32) | Integer.toUnsignedLong(~value);
            largeSource.set(large);
            for (int i=0; i<sending.size(); i++) {
                var buffer = new FriendlyByteBuf(Unpooled.buffer());
                try {
                    var packet = new ClientboundContainerSetDataPacket(1, i, sending.get(i).get());
                    ClientboundContainerSetDataPacket.STREAM_CODEC.encode(buffer, packet);
                    var decoded = ClientboundContainerSetDataPacket.STREAM_CODEC.decode(buffer);
                    receiving.get(decoded.getId()).set(decoded.getValue());
                } finally { buffer.release(); }
            }
            if (target.get()!=value) throw new IllegalStateException("Growth menu packet truncated " + value + " to " + target.get());
            if (largeTarget.get() != large) throw new IllegalStateException("Growth menu packet truncated " + large + " to " + largeTarget.get());
        }
    }
}
