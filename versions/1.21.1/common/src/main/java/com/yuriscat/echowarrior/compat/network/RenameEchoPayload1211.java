package com.yuriscat.echowarrior.compat.network;

import com.yuriscat.echowarrior.compat.menu.SummonerMenu1211;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import com.yuriscat.echowarrior.compat.EchoWarrior1211;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record RenameEchoPayload1211(int menuId, String relicId, boolean toggle, String name) implements CustomPacketPayload {
    public static final Type<RenameEchoPayload1211> TYPE = new Type<>(EchoWarrior1211.id("rename_echo"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RenameEchoPayload1211> STREAM_CODEC =
            CustomPacketPayload.codec(RenameEchoPayload1211::encode, RenameEchoPayload1211::decode);

    @Override public Type<RenameEchoPayload1211> type() { return TYPE; }

    public static RenameEchoPayload1211 decode(FriendlyByteBuf buffer) {
        return new RenameEchoPayload1211(buffer.readVarInt(), buffer.readUtf(64), buffer.readBoolean(), buffer.readUtf(64));
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeVarInt(menuId);
        buffer.writeUtf(relicId, 64);
        buffer.writeBoolean(toggle);
        buffer.writeUtf(name, 64);
    }

    public void handle(ServerPlayer player) {
        if (player.containerMenu instanceof SummonerMenu1211 menu && menu.containerId == menuId) {
            menu.editName(player, relicId, toggle, name);
        }
    }
}
