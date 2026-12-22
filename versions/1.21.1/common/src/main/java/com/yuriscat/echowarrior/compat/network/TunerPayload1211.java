package com.yuriscat.echowarrior.compat.network;

import com.yuriscat.echowarrior.compat.EchoWarrior1211;
import com.yuriscat.echowarrior.network.TunerPackets;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Keep the 1.21 payload envelope separate from the shared settings wire format. */
public final class TunerPayload1211 {
    private TunerPayload1211() {}

    public record Request(TunerPackets.Request message) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(EchoWarrior1211.id("tuner_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = CustomPacketPayload.codec(
                (packet, buffer) -> packet.message().encode(buffer), buffer -> new Request(TunerPackets.Request.decode(buffer)));
        @Override public Type<Request> type() { return TYPE; }
    }

    public record Reply(TunerPackets.Reply message) implements CustomPacketPayload {
        public static final Type<Reply> TYPE = new Type<>(EchoWarrior1211.id("tuner_reply"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Reply> CODEC = CustomPacketPayload.codec(
                (packet, buffer) -> packet.message().encode(buffer), buffer -> new Reply(TunerPackets.Reply.decode(buffer)));
        @Override public Type<Reply> type() { return TYPE; }
    }
}
