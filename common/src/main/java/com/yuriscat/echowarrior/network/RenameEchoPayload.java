package com.yuriscat.echowarrior.network;

import com.yuriscat.echowarrior.EchoWarrior;
import com.yuriscat.echowarrior.menu.SummonerMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

public record RenameEchoPayload(int menuId, String relicId, String name) implements CustomPacketPayload {
    public static final Type<RenameEchoPayload> TYPE = new Type<>(EchoWarrior.id("rename_echo"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RenameEchoPayload> STREAM_CODEC =
            CustomPacketPayload.codec(RenameEchoPayload::write, RenameEchoPayload::new);
    private RenameEchoPayload(RegistryFriendlyByteBuf buf) {
        this(buf.readVarInt(), buf.readUtf(64), buf.readUtf(64));
    }
    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(menuId);
        buf.writeUtf(relicId, 64);
        buf.writeUtf(name, 64);
    }
    public void handle(ServerPlayer player) {
        if (player.containerMenu instanceof SummonerMenu menu && menu.containerId == menuId)
            menu.rename(player, relicId, name);
    }
    @Override public Type<RenameEchoPayload> type() { return TYPE; }
}
