package com.yuriscat.echowarrior.compat.network;

import com.yuriscat.echowarrior.compat.menu.SummonerMenu1201;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

public record RenameEchoPayload1201(int menuId, String relicId, boolean toggle, String name) {
    public static RenameEchoPayload1201 decode(FriendlyByteBuf buffer) {
        return new RenameEchoPayload1201(buffer.readVarInt(), buffer.readUtf(64), buffer.readBoolean(), buffer.readUtf(64));
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeVarInt(menuId);
        buffer.writeUtf(relicId, 64);
        buffer.writeBoolean(toggle);
        buffer.writeUtf(name, 64);
    }

    public void handle(ServerPlayer player) {
        if (player.containerMenu instanceof SummonerMenu1201 menu && menu.containerId == menuId) {
            menu.editName(player, relicId, toggle, name);
        }
    }
}
