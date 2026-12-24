package com.yuriscat.echowarrior.item;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;

import java.util.function.Consumer;
import java.util.function.Function;

/** Exercise actual menu clicks, stock and refunds with the version-specific menu input API. */
public final class DiscountedTradeSelfTest {
    private DiscountedTradeSelfTest() {}

    public static void run(ServerPlayer player, Merchant villager, MerchantOffer barter, MerchantOffer cheap,
                           Function<Merchant, Merchant> discount, Consumer<MerchantMenu> quickBuy) {
        var inventory = player.getInventory();
        inventory.clearContent();
        villager.getOffers().clear();
        villager.getOffers().add(barter);
        villager.setTradingPlayer(player);
        barter.setSpecialPriceDiff(-2);
        var session = discount.apply(villager);
        var menu = new MerchantMenu(44, inventory, session);
        menu.getSlot(0).set(new ItemStack(Items.EMERALD, 27));
        menu.getSlot(1).set(new ItemStack(Items.GOLD_INGOT, 11));
        quickBuy.accept(menu);
        check(barter.getCostA().getCount() == 10 && session.getOffers().get(0).getCostA().getCount() == 8,
                "discount the displayed price without mutating it");
        check(barter.getUses() == 2 && session.getOffers().get(0).getUses() == 2,
                "the second ingredient limits the Shift purchase");
        menu.removed(player);
        check(inventory.countItem(Items.DIAMOND) == 2 && inventory.countItem(Items.EMERALD) == 11
                && inventory.countItem(Items.GOLD_INGOT) == 1, "return both input remainders on close");

        inventory.clearContent();
        villager.setTradingPlayer(player);
        barter.setSpecialPriceDiff(-2);
        session = discount.apply(villager);
        menu = new MerchantMenu(45, inventory, session);
        menu.getSlot(0).set(new ItemStack(Items.EMERALD, 20));
        menu.getSlot(1).set(new ItemStack(Items.GOLD_INGOT, 10));
        quickBuy.accept(menu);
        quickBuy.accept(menu);
        check(barter.isOutOfStock() && barter.getUses() == 3 && session.getOffers().get(0).isOutOfStock(),
                "stock survives reopen and repeated Shift clicks");
        menu.removed(player);
        check(inventory.countItem(Items.DIAMOND) == 1 && inventory.countItem(Items.EMERALD) == 12
                && inventory.countItem(Items.GOLD_INGOT) == 5, "only charge for the last in-stock output");

        inventory.clearContent();
        for (int slot = 0; slot < 36; slot++) {
            inventory.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        }
        inventory.setItem(0, new ItemStack(Items.DIAMOND, 63));
        villager.getOffers().clear();
        villager.getOffers().add(cheap);
        villager.setTradingPlayer(player);
        menu = new MerchantMenu(46, inventory, discount.apply(villager));
        menu.getSlot(0).set(new ItemStack(Items.EMERALD, 4));
        quickBuy.accept(menu);
        quickBuy.accept(menu);
        check(cheap.getUses() == 1 && inventory.countItem(Items.DIAMOND) == 64
                && menu.getSlot(0).getItem().getCount() == 3, "one remaining space and minimum price of one");
        inventory.setItem(1, ItemStack.EMPTY);
        menu.removed(player);
        check(inventory.countItem(Items.EMERALD) == 3, "refund after a full inventory stopped the purchase");
        org.slf4j.LoggerFactory.getLogger("echo_warrior").info("DISCOUNTED TRADE EDGE SELFTEST PASSED");
    }

    private static void check(boolean condition, String detail) {
        if (!condition) throw new IllegalStateException("Discounted trade: " + detail);
    }
}
