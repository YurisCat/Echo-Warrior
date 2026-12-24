package com.yuriscat.echowarrior.item;

import com.yuriscat.echowarrior.config.TunerConfig;
import com.yuriscat.echowarrior.config.TunerSchema;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Run the same real inventory clicks through each version's menu input API. */
public final class SummonerClickSelfTest {
    private SummonerClickSelfTest() {}

    public static void run(ServerPlayer player, ItemStack summoner, Item relic, Item accessory,
                           Runnable clickHotbar, Function<ItemStack, List<ItemStack>> contents) {
        var menu = player.inventoryMenu;
        var previousMenu = player.containerMenu;
        var previousCursor = menu.getCarried();
        var target = menu.getSlot(36);
        var previousItem = target.getItem();
        player.containerMenu = menu;
        target.set(summoner);
        try {
            TunerConfig.withTestValues(TunerSchema.withFuels(Map.of(),
                    Map.of("minecraft:soul_sand", 10, "minecraft:soul_soil", 10)), () -> {
                var original = summoner.copy();
                var dirt = new ItemStack(Items.DIRT, 23);
                menu.setCarried(dirt.copy());
                clickHotbar.run();
                check(ItemStack.matches(menu.getCarried(), original) && ItemStack.matches(target.getItem(), dirt),
                        "unrelated stack swaps with the exact summoner");
                clickHotbar.run();
                check(ItemStack.matches(menu.getCarried(), dirt) && ItemStack.matches(target.getItem(), original),
                        "reverse swap preserves both stacks");

                menu.setCarried(new ItemStack(Items.SOUL_SAND, 63));
                clickHotbar.run();
                check(menu.getCarried().isEmpty(), "insert 63 fuel");
                reject(menu, clickHotbar, new ItemStack(Items.SOUL_SOIL, 3));
                menu.setCarried(new ItemStack(Items.SOUL_SAND, 9));
                clickHotbar.run();
                check(menu.getCarried().is(Items.SOUL_SAND) && menu.getCarried().getCount() == 8,
                        "partial insertion takes only the one free space");
                reject(menu, clickHotbar, menu.getCarried().copy());
                for (Item item : new Item[]{relic, accessory, Items.DIAMOND_SWORD}) {
                    menu.setCarried(new ItemStack(item));
                    clickHotbar.run();
                    check(menu.getCarried().isEmpty(), "insert " + item);
                    reject(menu, clickHotbar, new ItemStack(item));
                }
                var slots = contents.apply(target.getItem());
                check(slots.get(6).is(Items.SOUL_SAND) && slots.get(6).getCount() == 64
                        && slots.get(7).is(relic) && slots.get(0).is(accessory)
                        && slots.get(12).is(Items.DIAMOND_SWORD), "accepted contents survive rejected clicks");
            });
        } finally {
            target.set(previousItem);
            menu.setCarried(previousCursor);
            player.containerMenu = previousMenu;
        }
    }

    public static void lockedSource(ServerPlayer player, AbstractContainerMenu menu, int slot, Runnable click) {
        var previousMenu = player.containerMenu;
        var previousCursor = menu.getCarried();
        var source = menu.getSlot(slot).getItem().copy();
        player.containerMenu = menu;
        try {
            reject(menu, click, new ItemStack(Items.DIRT, 23));
            check(!source.isEmpty() && ItemStack.matches(source, menu.getSlot(slot).getItem()), "open source stays locked");
        } finally {
            menu.setCarried(previousCursor);
            player.containerMenu = previousMenu;
        }
    }

    private static void reject(AbstractContainerMenu menu, Runnable click, ItemStack input) {
        menu.setCarried(input.copy());
        click.run();
        check(ItemStack.matches(menu.getCarried(), input), "rejected input stays on cursor: " + input);
    }

    private static void check(boolean passed, String description) {
        if (!passed) throw new IllegalStateException("Summoner click self-test failed: " + description);
    }
}
