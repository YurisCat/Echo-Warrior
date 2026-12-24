package com.yuriscat.echowarrior.compat.network;

import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.core.UUIDUtil;
import java.util.function.Consumer;
import java.util.UUID;
import com.yuriscat.echowarrior.compat.EchoWarrior1211;
import com.yuriscat.echowarrior.compat.ModContent1211;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSystem1211;
import com.yuriscat.echowarrior.compat.item.EchoRelicItem1211;
import com.yuriscat.echowarrior.compat.item.EchoSummonerAccessory1211;
import com.yuriscat.echowarrior.compat.item.EchoSummonerItem1211;
import com.yuriscat.echowarrior.compat.item.SummonerFuel1211;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Requests a direct creative-mode insertion without trusting a client-authored
 * replacement for the entire summoner stack.
 */
public record CreativeSummonerInsertionPayload1211(int requestId, int inventoryMenuSlot, UUID summonerId, ItemStack carried)
        implements CustomPacketPayload {
    public static final Type<CreativeSummonerInsertionPayload1211> TYPE =
            new Type<>(ModContent1211.id("creative_summoner_insertion"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CreativeSummonerInsertionPayload1211> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    CreativeSummonerInsertionPayload1211::requestId,
                    ByteBufCodecs.VAR_INT,
                    CreativeSummonerInsertionPayload1211::inventoryMenuSlot,
                    UUIDUtil.STREAM_CODEC,
                    CreativeSummonerInsertionPayload1211::summonerId,
                    ItemStack.STREAM_CODEC,
                    CreativeSummonerInsertionPayload1211::carried,
                    CreativeSummonerInsertionPayload1211::new);

    public CreativeSummonerInsertionPayload1211 {
        carried = carried.copy();
    }

    public record Reply(int requestId, int inserted) implements CustomPacketPayload {
        public static final Type<Reply> TYPE = new Type<>(ModContent1211.id("creative_summoner_insert_reply"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Reply> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Reply::requestId, ByteBufCodecs.VAR_INT, Reply::inserted, Reply::new);
        public static Consumer<Reply> receiver = reply -> {};

        @Override public Type<Reply> type() { return TYPE; }
    }

    public boolean matchesTarget(ItemStack current) {
        return current.getItem() instanceof EchoSummonerItem1211
                && summonerId.equals(EchoSummonerItem1211.getSummonerId(current));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static Reply handle(ServerPlayer player, CreativeSummonerInsertionPayload1211 payload) {
        int inserted = insert(player, payload);
        // The creative cursor lives only on the client. Resend the disputed slot, never the whole menu.
        if (inserted == 0 && player.gameMode.isCreative() && player.containerMenu == player.inventoryMenu
                && payload.inventoryMenuSlot >= 0 && payload.inventoryMenuSlot < player.inventoryMenu.slots.size()) {
            var slot = player.inventoryMenu.getSlot(payload.inventoryMenuSlot);
            if (slot.container == player.getInventory()) {
                player.connection.send(new ClientboundContainerSetSlotPacket(player.inventoryMenu.containerId,
                        player.inventoryMenu.incrementStateId(), payload.inventoryMenuSlot, slot.getItem()));
            }
        }
        return new Reply(payload.requestId, inserted);
    }

    private static int insert(ServerPlayer player, CreativeSummonerInsertionPayload1211 payload) {
        if (!player.gameMode.isCreative()) return 0;
        if (payload.inventoryMenuSlot < 0 || payload.inventoryMenuSlot >= player.inventoryMenu.slots.size()) return 0;

        Slot slot = player.inventoryMenu.getSlot(payload.inventoryMenuSlot);
        if (slot.container != player.getInventory()) return 0;
        ItemStack current = slot.getItem();
        ItemStack candidate = payload.carried.copy();
        if (!payload.matchesTarget(current) || !slot.allowModification(player)
                || player.containerMenu != player.inventoryMenu || !player.isAlive() || player.isSpectator()
                || candidate.isEmpty() || !EchoSummonerItem1211.isDirectInsertionCandidate(candidate)) {
            return 0;
        }

        if (candidate.getCount() > candidate.getMaxStackSize()) return 0;
        boolean fuel = SummonerFuel1211.isFuel(candidate);
        boolean relic = !fuel && candidate.getItem() instanceof EchoRelicItem1211;
        boolean accessory = !fuel && EchoSummonerAccessory1211.isAccessory(candidate);
        boolean gear = !fuel && com.yuriscat.echowarrior.compat.item.EchoGear1211.slot(candidate) >= 0;
        ItemStack updated = current.copy();
        if (player.level() instanceof ServerLevel level) {
            EchoBindingSystem1211.synchronize(level, updated);
        }
        if (!EchoSummonerItem1211.insertIntoInternalSlotForCreative(updated, candidate)) {
            return 0;
        }

        slot.setByPlayer(updated);
        slot.setChanged();
        if (player.level() instanceof ServerLevel level) {
            if (relic) EchoBindingSystem1211.updateRelic(level, updated);
            if (accessory) EchoBindingSystem1211.updateAccessories(level, updated);
            if (gear) EchoBindingSystem1211.commitMenuContents(level, updated);
        }
        player.inventoryMenu.broadcastChanges();
        if (Boolean.getBoolean("echo_warrior.auto_pause_after_quick_play")) {
            EchoWarrior1211.LOGGER.info(
                    "Automated creative summoner insertion applied on server: menuSlot={} summoner={}",
                    payload.inventoryMenuSlot, updated);
        }
        return payload.carried.getCount() - candidate.getCount();
    }
}
