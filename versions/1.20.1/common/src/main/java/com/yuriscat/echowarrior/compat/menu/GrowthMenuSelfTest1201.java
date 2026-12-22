package com.yuriscat.echowarrior.compat.menu;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundContainerSetDataPacket;
import net.minecraft.world.inventory.DataSlot;
import java.util.ArrayList;

/** Real vanilla/loader packet round-trip, including the signed-short boundary. */
public final class GrowthMenuSelfTest1201 {
    public static void run() {
        int cap = com.yuriscat.echowarrior.compat.item.EchoRelicProgress1201.maxLevel();
        if (SummonerMenu1201.experienceBarWidth(cap, 0, 0) != 160
                || SummonerMenu1201.experienceBarWidth(0, 0, 0) != 0
                || cap > 1 && SummonerMenu1201.experienceBarWidth(cap - 1, 5, 10) != 80)
            throw new IllegalStateException("Experience bar must stay full at the configured cap");
        var source = new WideDataSlot1201();
        var target = new WideDataSlot1201();
        var largeSource = new LongDataSlot1201();
        var largeTarget = new LongDataSlot1201();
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
                    packet.write(buffer);
                    var decoded = new ClientboundContainerSetDataPacket(buffer);
                    receiving.get(decoded.getId()).set(decoded.getValue());
                } finally { buffer.release(); }
            }
            if (target.get()!=value) throw new IllegalStateException("Growth menu packet truncated " + value + " to " + target.get());
            if (largeTarget.get() != large) throw new IllegalStateException("Growth menu packet truncated " + large + " to " + largeTarget.get());
        }
    }
}
