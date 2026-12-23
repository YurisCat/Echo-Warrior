package com.yuriscat.echowarrior.compat.test;

import com.mojang.authlib.GameProfile;
import com.yuriscat.echowarrior.compat.EchoWarrior1211;
import com.yuriscat.echowarrior.compat.ModContent1211;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSavedData1211;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSystem1211;
import com.yuriscat.echowarrior.compat.item.EchoGear1211;
import com.yuriscat.echowarrior.compat.menu.SummonerMenu1211;
import com.yuriscat.echowarrior.item.EchoGearConfig;
import com.yuriscat.echowarrior.config.TunerConfig;
import com.yuriscat.echowarrior.config.TunerSchema;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Real vanilla slot operations and serialization, using a disposable disconnected player. */
public final class GearMenuSelfTest1211 {
    private GearMenuSelfTest1211() {}

    public static void run(MinecraftServer server) {
        var level = server.overworld();
        var player = new ServerPlayer(server, level, new GameProfile(UUID.randomUUID(), "GearMenuTest"), net.minecraft.server.level.ClientInformation.createDefault());
        player.tickCount = 1; // Keep the 1-in-5 fuel converter out of slot assertions.
        var summoner = new ItemStack(ModContent1211.ECHO_SUMMONER);
        var legacy = net.minecraft.core.NonNullList.withSize(8, ItemStack.EMPTY);
        legacy.set(6, new ItemStack(Items.SOUL_SAND, 3));
        legacy.set(7, new ItemStack(ModContent1211.ROMAN_LEGIONARY_RELIC));
        summoner.set(net.minecraft.core.component.DataComponents.CONTAINER,
                net.minecraft.world.item.component.ItemContainerContents.fromItems(legacy));
        player.getInventory().setItem(0, summoner);
        var binding = EchoBindingSystem1211.synchronize(level, summoner);
        var data = EchoBindingSavedData1211.get(server);
        try {
            var menu = new SummonerMenu1211(6, player.getInventory(), 0, summoner);
            player.containerMenu = menu;
            menu.broadcastChanges();
            check(menu.slots.size() == 49 && menu.getSlot(6).getItem().getCount() == 3
                    && !binding.relic().isEmpty() && binding.gear().stream().allMatch(ItemStack::isEmpty), "legacy 8-slot upgrade");
            check(menu.gearLook() == 0 && menu.gearPercent(0) == (float) EchoGearConfig.get().armorInheritance
                    && menu.gearPercent(1) == (float) EchoGearConfig.get().weaponDamageInheritance
                    && menu.gearPercent(2) == (float) EchoGearConfig.get().weaponSpeedInheritance, "server inheritance values");
            player.getInventory().setItem(9, new ItemStack(Items.SKELETON_SKULL, 2));
            menu.clicked(SummonerMenu1211.CUSTOM_SLOT_COUNT, 0, ClickType.QUICK_MOVE, player);
            menu.clicked(SummonerMenu1211.CUSTOM_SLOT_COUNT, 0, ClickType.QUICK_MOVE, player);
            check(binding.gear().get(0).is(Items.SKELETON_SKULL) && binding.gear().get(0).getCount() == 1
                    && player.getInventory().getItem(9).getCount() == 1, "stackable head occupies exactly one slot");
            menu.clicked(EchoGear1211.START, 0, ClickType.PICKUP, player);
            menu.clicked(SummonerMenu1211.CUSTOM_SLOT_COUNT, 0, ClickType.PICKUP, player);
            check(menu.getCarried().isEmpty() && player.getInventory().getItem(9).getCount() == 2
                    && binding.gear().get(0).isEmpty(), "both stackable heads conserved");
            player.getInventory().setItem(9, ItemStack.EMPTY);
            // An original 1.20 relic may receive its initial traits on the first interaction.
            menu.broadcastChanges();
            long oldArmor = menu.spiritArmor(), oldAttack = menu.spiritAttackDamage();
            double oldSkill = menu.skillAttackDamage();
            Item[] items = {Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS,
                    Items.DIAMOND_BOOTS, Items.DIAMOND_SWORD};
            for (int i = 0; i < items.length; i++) {
                var slot = menu.getSlot(EchoGear1211.START + i);
                check(slot.x == 6 && slot.y == EchoGear1211.SLOT_Y[i] && slot.getMaxStackSize() == 1
                        && !slot.mayPlace(summoner) && !slot.mayPlace(new ItemStack(items[(i + 1) % 5])), "slot filter " + i);
                player.getInventory().setItem(9 + i, new ItemStack(items[i]));
                menu.clicked(SummonerMenu1211.CUSTOM_SLOT_COUNT + i, 0, ClickType.QUICK_MOVE, player);
                check(player.getInventory().getItem(9 + i).isEmpty() && slot.getItem().is(items[i])
                        && binding.gear().get(i).is(items[i]), "shift equip " + i);
            }
            menu.broadcastChanges();
            check(menu.spiritArmor() == oldArmor + Math.round(200 * EchoGearConfig.get().armor())
                    && menu.spiritAttackDamage() == oldAttack + Math.round(60 * EchoGearConfig.get().weapon())
                    && Math.abs(menu.skillAttackDamage() - oldSkill - 6 * EchoGearConfig.get().weapon()) < 0.001,
                    "offline preview before=" + oldArmor + "/" + oldAttack + "/" + oldSkill
                            + " after=" + menu.spiritArmor() + "/" + menu.spiritAttackDamage() + "/" + menu.skillAttackDamage());
            player.getInventory().setItem(9, new ItemStack(Items.IRON_SWORD));
            menu.clicked(SummonerMenu1211.CUSTOM_SLOT_COUNT, 0, ClickType.QUICK_MOVE, player);
            check(player.getInventory().getItem(9).is(Items.IRON_SWORD) && binding.gear().get(4).is(items[4]), "occupied slot");
            menu.clicked(EchoGear1211.WEAPON, 0, ClickType.SWAP, player);
            check(player.getInventory().getItem(0) == summoner && binding.gear().get(4).is(items[4]), "source locked");
            for (int look : new int[] {1, 2, 0, 1}) {
                check(menu.clickMenuButton(player, SummonerMenu1211.BUTTON_LOOK) && menu.gearLook() == look
                        && binding.gearLook() == look, "look cycle " + look);
            }
            var staleStack = summoner.copy();
            var worn = binding.gear();
            worn.get(4).setDamageValue(17);
            binding.setGear(worn);
            menu.clicked(EchoGear1211.WEAPON, 0, ClickType.PICKUP, player);
            check(menu.getCarried().isEmpty() && menu.getSlot(EchoGear1211.WEAPON).getItem().getDamageValue() == 17,
                    "stale click rejected and weapon wear synchronized");
            var disk = EchoBindingSavedData1211.roundTripForSelfTest(binding, server.registryAccess());
            check(disk.gearLook() == 1 && disk.gear().get(4).getDamageValue() == 17
                    && disk.gear().stream().noneMatch(ItemStack::isEmpty), "saved gear and look");
            verifyRestart(data, binding);
            menu.clicked(EchoGear1211.WEAPON, 0, ClickType.PICKUP, player);
            check(menu.getCarried().getDamageValue() == 17 && binding.gear().get(4).isEmpty(), "withdraw worn sword");
            check(menu.insertIntoOpenSummoner(menu.getCarried()) && menu.getCarried().isEmpty(), "insert via locked summoner");
            check(binding.gear().get(4).getDamageValue() == 17, "direct re-insertion");
            menu.broadcastChanges();
            menu.clicked(EchoGear1211.WEAPON, 0, ClickType.QUICK_MOVE, player);
            check(player.getInventory().getItem(8).getDamageValue() == 17 && binding.gear().get(4).isEmpty(), "shift withdraw");
            menu.removed(player);
            player.getInventory().setItem(0, staleStack);
            EchoBindingSystem1211.synchronize(level, staleStack);
            var reopened = new SummonerMenu1211(7, player.getInventory(), 0, staleStack);
            player.containerMenu = reopened;
            reopened.broadcastChanges();
            check(reopened.gearLook() == 1 && !reopened.getSlot(EchoGear1211.WEAPON).hasItem()
                    && reopened.getSlot(8).getItem().is(items[0]) && reopened.getSlot(6).getItem().getCount() == 3,
                    "old physical copy cannot resurrect an extracted weapon");
            TunerConfig.withTestValues(TunerSchema.withFuels(Map.of(), Map.of("minecraft:soul_sand", 77,
                    "minecraft:iron_sword", 37)), () -> {
                player.tickCount = 5;
                reopened.broadcastChanges();
                reopened.broadcastChanges();
                check(binding.fuel() == 77 && reopened.getSlot(6).getItem().getCount() == 2,
                        "duplicate menu broadcasts consume only one fuel item");
                check(!reopened.insertIntoOpenSummoner(new ItemStack(Items.IRON_SWORD))
                        && !reopened.getSlot(EchoGear1211.WEAPON).hasItem(), "fuel cannot fall back to equipment");
            });
            TunerConfig.withTestValues(TunerSchema.withFuels(Map.of(), Map.of()), () -> {
                check(!reopened.getSlot(6).mayPlace(new ItemStack(Items.SOUL_SAND))
                        && reopened.insertIntoOpenSummoner(new ItemStack(Items.IRON_SWORD))
                        && binding.gear().get(4).is(Items.IRON_SWORD), "disabled fuel does not block equipment");
                reopened.clicked(6, 1, ClickType.PICKUP, player);
                check(reopened.getCarried().getCount() == 1 && reopened.getSlot(6).getItem().getCount() == 1
                        && binding.fuel() == 77, "withdraw disabled fuel without changing balance");
            });
            EchoWarrior1211.LOGGER.info("GEAR MENU SELFTEST PASSED legacy=8 slots=13 wear=17 looks=3");
        } finally {
            player.containerMenu = player.inventoryMenu;
            data.remove(binding.summonerId());
        }
    }

    /** The production-server harness alone enables this cross-process test. */
    private static void verifyRestart(EchoBindingSavedData1211 data, EchoBindingSavedData1211.Binding binding) {
        int boot = Integer.getInteger("echo_warrior.gear_disk_boot", 0);
        if (boot == 0) return;
        UUID id = UUID.fromString("075dacca-d4ae-42a1-a05d-21d3f808bfbd");
        if (boot == 1) {
            check(data.get(id) == null, "restart fixture needs a fresh world");
            data.getOrCreate(id).initializeGear(binding.gear(), binding.gearLook());
            data.setDirty();
        } else {
            var previous = data.get(id);
            check(boot == 2 && previous != null && previous.gearLook() == 1, "restore look from disk");
            var saved = previous.gear();
            var expected = binding.gear();
            for (int i = 0; i < expected.size(); i++) {
                check(!saved.get(i).isEmpty() && ItemStack.matches(saved.get(i), expected.get(i)), "restore gear " + i);
            }
            check(saved.get(4).getDamageValue() == 17, "restore worn item from disk");
            data.remove(id);
        }
        EchoWarrior1211.LOGGER.info("GEAR DISK SELFTEST PASSED boot={} slots=5 look=1 wear=17", boot);
    }

    private static void check(boolean condition, String step) {
        if (!condition) throw new IllegalStateException("Gear menu: " + step);
    }
}
