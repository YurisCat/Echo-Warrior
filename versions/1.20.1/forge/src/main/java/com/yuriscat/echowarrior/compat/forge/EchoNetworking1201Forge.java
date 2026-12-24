package com.yuriscat.echowarrior.compat.forge;

import com.yuriscat.echowarrior.compat.network.RenameEchoPayload1201;
import com.yuriscat.echowarrior.compat.menu.SummonerInsertion1201;
import com.yuriscat.echowarrior.compat.network.EchoNetwork1201;
import com.yuriscat.echowarrior.compat.network.SummonerInsertRequest1201;
import com.yuriscat.echowarrior.compat.network.SummonerInsertResult1201;
import com.yuriscat.echowarrior.compat.network.InventoryNetwork1201;
import com.yuriscat.echowarrior.compat.network.CreativeInsertRequest1201;
import com.yuriscat.echowarrior.compat.network.CreativeInsertReply1201;
import com.yuriscat.echowarrior.compat.network.InsertionFeedback1201;
import com.yuriscat.echowarrior.config.TunerServer;
import com.yuriscat.echowarrior.network.TunerPackets;
import com.yuriscat.echowarrior.platform.PlatformServices;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class EchoNetworking1201Forge {
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            EchoNetwork1201.INSERT, () -> "2", "2"::equals, "2"::equals);
    private EchoNetworking1201Forge() {}

    public static void initialize() {
        PlatformServices.installServer((player, reply) -> CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), reply));
        CHANNEL.messageBuilder(RenameEchoPayload1201.class, 9, NetworkDirection.PLAY_TO_SERVER)
                .encoder(RenameEchoPayload1201::encode).decoder(RenameEchoPayload1201::decode)
                .consumerMainThread((request, context) -> {
                    var player = context.get().getSender();
                    if (player != null) request.handle(player);
                }).add();
        CHANNEL.messageBuilder(TunerPackets.Request.class, 7, NetworkDirection.PLAY_TO_SERVER)
                .encoder(TunerPackets.Request::encode).decoder(TunerPackets.Request::decode)
                .consumerMainThread((request, context) -> {
                    var player = context.get().getSender();
                    if (player != null) TunerServer.handle(player, request);
                }).add();
        CHANNEL.messageBuilder(TunerPackets.Reply.class, 8, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(TunerPackets.Reply::encode).decoder(TunerPackets.Reply::decode)
                .consumerMainThread((reply, context) -> {
                    if (context.get().getNetworkManager().isConnected()) PlatformServices.receive(reply);
                }).add();
        CHANNEL.messageBuilder(com.yuriscat.echowarrior.compat.network.EchoProgressionPacket1201.class, 6, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(com.yuriscat.echowarrior.compat.network.EchoProgressionPacket1201::encode).decoder(com.yuriscat.echowarrior.compat.network.EchoProgressionPacket1201::decode)
                .consumerMainThread((packet, context) -> {
                    if (context.get().getNetworkManager().isConnected()) packet.apply();
                }).add();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player) {
                CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new com.yuriscat.echowarrior.compat.network.EchoProgressionPacket1201(com.yuriscat.echowarrior.compat.item.EchoProgressionConfig1201.serverMaxLevel()));
                TunerServer.sync(player);
            }
        });
        CHANNEL.messageBuilder(com.yuriscat.echowarrior.compat.network.CreativeDestructionRequest1201.class, 5, NetworkDirection.PLAY_TO_SERVER)
                .encoder(com.yuriscat.echowarrior.compat.network.CreativeDestructionRequest1201::encode)
                .decoder(com.yuriscat.echowarrior.compat.network.CreativeDestructionRequest1201::decode)
                .consumerMainThread((request, context) -> {
                    var player = context.get().getSender();
                    if (player != null && !player.hasDisconnected())
                        com.yuriscat.echowarrior.compat.binding.CreativeSummonerDestroyTracker1201.requestCreativeTrash(player, request.ids());
                }).add();
        InventoryNetwork1201.feedbackSender = (player, packet) -> CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
        CHANNEL.messageBuilder(CreativeInsertRequest1201.class, 2, NetworkDirection.PLAY_TO_SERVER)
                .encoder(CreativeInsertRequest1201::encode).decoder(CreativeInsertRequest1201::decode)
                .consumerMainThread((request, context) -> {
                    var player = context.get().getSender();
                    if (player == null || player.hasDisconnected()) return;
                    CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), CreativeInsertRequest1201.handle(player, request));
                }).add();
        CHANNEL.messageBuilder(CreativeInsertReply1201.class, 3, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(CreativeInsertReply1201::encode).decoder(CreativeInsertReply1201::decode)
                .consumerMainThread((reply, context) -> InventoryNetwork1201.creativeReceiver.accept(reply)).add();
        CHANNEL.messageBuilder(InsertionFeedback1201.class, 4, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(InsertionFeedback1201::encode).decoder(InsertionFeedback1201::decode)
                .consumerMainThread((reply, context) -> InventoryNetwork1201.feedbackReceiver.accept(reply)).add();
        CHANNEL.messageBuilder(SummonerInsertRequest1201.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder(SummonerInsertRequest1201::encode).decoder(SummonerInsertRequest1201::decode)
                .consumerMainThread((request, context) -> {
                    var player = context.get().getSender();
                    if (player == null || player.hasDisconnected()) return;
                    var result = SummonerInsertion1201.handle(player, request);
                    CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), result);
                    player.inventoryMenu.broadcastChanges();
                }).add();
        CHANNEL.messageBuilder(SummonerInsertResult1201.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SummonerInsertResult1201::encode).decoder(SummonerInsertResult1201::decode)
                .consumerMainThread((result, context) -> EchoNetwork1201.receiveOnClientThread(result)).add();
    }
}
