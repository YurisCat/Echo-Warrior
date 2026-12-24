package com.yuriscat.echowarrior.compat.client;

import net.minecraft.Util;
import com.yuriscat.echowarrior.compat.item.SummonerFuelInsertFeedback1211;
import com.yuriscat.echowarrior.compat.item.SummonerFuel1211;
import com.yuriscat.echowarrior.compat.item.EchoSummonerItem1211;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.inventory.Slot;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.Minecraft;
import com.yuriscat.echowarrior.compat.network.CreativeSummonerInsertionPayload1211;
import net.minecraft.world.item.ItemStack;

import java.util.Objects;
import java.util.function.Consumer;

public final class CreativeSummonerInsertionSender1211 {
    private static Consumer<CreativeSummonerInsertionPayload1211> sender = payload -> {
        throw new IllegalStateException("Creative summoner insertion network sender is not registered");
    };

    private CreativeSummonerInsertionSender1211() {
    }

    public static void setSender(Consumer<CreativeSummonerInsertionPayload1211> sender) {
        CreativeSummonerInsertionSender1211.sender = Objects.requireNonNull(sender);
        CreativeSummonerInsertionPayload1211.Reply.receiver = CreativeSummonerInsertionSender1211::receive;
    }

    private record Pending(int id, CreativeModeInventoryScreen screen, Slot slot, ItemStack cursor, long sentAt) {}
    private static Pending pending;
    private static int sequence;

    public static boolean busy(CreativeModeInventoryScreen screen) {
        if (pending != null && (pending.screen != screen || Util.getMillis() - pending.sentAt > 10_000)) {
            pending = null;
        }
        return pending != null;
    }

    public static void send(CreativeModeInventoryScreen screen, Slot slot, int inventoryMenuSlot, ItemStack carried) {
        var id = EchoSummonerItem1211.getSummonerId(slot.getItem());
        if (id == null) {
            // Never send a slot-only command while waiting for the server's first inventory tick.
            var player = Minecraft.getInstance().player;
            if (player != null) player.playSound(SoundEvents.DISPENSER_FAIL, 0.7F, 1.0F);
            return;
        }
        pending = new Pending(++sequence, screen, slot, carried.copy(), Util.getMillis());
        sender.accept(new CreativeSummonerInsertionPayload1211(sequence, inventoryMenuSlot, id, carried));
    }

    private static void receive(CreativeSummonerInsertionPayload1211.Reply reply) {
        Pending current = pending;
        if (current == null || current.id != reply.requestId()) return;
        pending = null;
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.screen != current.screen) return;
        var menu = current.screen.getMenu();
        if (!ItemStack.matches(menu.getCarried(), current.cursor)) return;
        if (reply.inserted() <= 0 || reply.inserted() > current.cursor.getCount()) {
            client.player.playSound(SoundEvents.DISPENSER_FAIL, 0.7F, 1.0F);
            return;
        }
        ItemStack remaining = current.cursor.copy();
        remaining.shrink(reply.inserted());
        menu.setCarried(remaining);
        client.player.playSound(SoundEvents.BUNDLE_INSERT, 0.8F, 1.0F);
        if (SummonerFuel1211.isFuel(current.cursor)) {
            SummonerFuelInsertFeedback1211.playFuel(current.slot, current.cursor.copyWithCount(1));
        } else {
            SummonerFuelInsertFeedback1211.playPolish(current.slot);
        }
    }
}
