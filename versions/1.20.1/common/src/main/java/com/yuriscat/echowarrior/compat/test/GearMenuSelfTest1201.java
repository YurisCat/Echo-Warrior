package com.yuriscat.echowarrior.compat.test;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import com.yuriscat.echowarrior.compat.network.RenameEchoPayload1201;
import com.yuriscat.echowarrior.compat.item.EchoRelicState1201;
import com.mojang.authlib.GameProfile;
import com.yuriscat.echowarrior.compat.EchoWarrior1201;
import com.yuriscat.echowarrior.compat.ModContent1201;
import com.yuriscat.echowarrior.compat.item.SummonerData1201;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSavedData1201;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSystem1201;
import com.yuriscat.echowarrior.compat.item.EchoGear1201;
import com.yuriscat.echowarrior.compat.menu.SummonerMenu1201;
import com.yuriscat.echowarrior.item.EchoGearConfig;
import com.yuriscat.echowarrior.item.SummonerClickSelfTest;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Real vanilla slot operations and serialization, using a disposable disconnected player. */
public final class GearMenuSelfTest1201 {
    private GearMenuSelfTest1201() {}

    public static void run(MinecraftServer server) {
        var level = server.overworld();
        var player = new ServerPlayer(server, level, new GameProfile(UUID.randomUUID(), "GearMenuTest"));
        player.tickCount = 1; // Keep the 1-in-5 fuel converter out of slot assertions.
        var summoner = new ItemStack(ModContent1201.ECHO_SUMMONER);
        var legacy = new net.minecraft.nbt.ListTag();
        var fuel = new ItemStack(Items.SOUL_SAND, 3).save(new net.minecraft.nbt.CompoundTag());
        fuel.putInt("Slot", 6);
        legacy.add(fuel);
        var relic = new ItemStack(ModContent1201.relic(com.yuriscat.echowarrior.compat.EchoHeroType1201.ROMAN_LEGIONARY))
                .save(new net.minecraft.nbt.CompoundTag());
        relic.putInt("Slot", 7);
        legacy.add(relic);
        summoner.getOrCreateTag().put(com.yuriscat.echowarrior.compat.item.SummonerData1201.CONTENTS_KEY, legacy);
        player.getInventory().setItem(0, summoner);
        var binding = EchoBindingSystem1201.synchronize(level, summoner);
        var data = EchoBindingSavedData1201.get(server);
        var target = new ItemStack(ModContent1201.ECHO_SUMMONER);
        var clickId = SummonerData1201.getOrCreateSummonerId(target);
        try {
            SummonerClickSelfTest.run(player, target, ModContent1201.relic(com.yuriscat.echowarrior.compat.EchoHeroType1201.ROMAN_LEGIONARY),
                    ModContent1201.HEART_SPROUT_AMBER_ACCESSORY,
                    () -> player.inventoryMenu.clicked(36, 0, ClickType.PICKUP, player), SummonerData1201::contents);
            var menu = new SummonerMenu1201(6, player.getInventory(), 0);
            player.containerMenu = menu;
            menu.broadcastChanges();
            int source = SummonerMenu1201.CUSTOM_SLOT_COUNT + 27;
            SummonerClickSelfTest.lockedSource(player, menu, source, () -> menu.clicked(source, 0, ClickType.PICKUP, player));
            EchoWarrior1201.LOGGER.info("SUMMONER CLICK SELFTEST PASSED swap=both partial=1 conflicts=blocked source=locked");
            check(menu.slots.size() == 49 && menu.getSlot(6).getItem().getCount() == 3
                    && !binding.relic().isEmpty() && binding.gear().stream().allMatch(ItemStack::isEmpty), "legacy 8-slot upgrade");
            String relicId = EchoRelicState1201.relicId(binding.relic());
            check(!relicId.isEmpty(), "old relic receives an identity on open");
            check(EchoRelicState1201.customName(binding.relic()).isEmpty()
                    && !EchoRelicState1201.nameVisible(binding.relic()), "legacy nameplate is initially hidden");
            var oldName = net.minecraft.network.chat.Component.literal("Existing pet name");
            player.setCustomName(oldName);
            player.setCustomNameVisible(true);
            EchoRelicState1201.applyName(player, binding.relic());
            check(oldName.equals(player.getCustomName()) && player.isCustomNameVisible(),
                    "unnamed legacy relic preserves an external name and its visibility");
            var wire = new FriendlyByteBuf(Unpooled.buffer());
            try {
                var request = new RenameEchoPayload1201(6, relicId, false, "🌙".repeat(32));
                request.encode(wire);
                var decoded = RenameEchoPayload1201.decode(wire);
                check(decoded.equals(request) && !wire.isReadable(), "32 supplementary characters fit the wire format");
                decoded.handle(player);
                check(EchoRelicState1201.customName(binding.relic()).equals(request.name())
                        && EchoRelicState1201.nameVisible(binding.relic()), "32 code points enable first nameplate");
            } finally {
                wire.release();
            }
            new RenameEchoPayload1201(6, relicId, false, " 小猫 🌙 ").handle(player);
            check(EchoRelicState1201.customName(menu.relicStackForProgress()).equals("小猫 🌙")
                    && EchoRelicState1201.nameVisible(binding.relic()), "first rename updates relic and enables name");
            new RenameEchoPayload1201(6, relicId, true, "").handle(player);
            new RenameEchoPayload1201(6, relicId, false, "界".repeat(32)).handle(player);
            long namedRevision = binding.stateRevision();
            for (String invalid : new String[]{"\n", "\t猫", "猫\r", "\u2028", "\u2029", "§cRed",
                    "a\u202eb", "a\u2066b", "a\u0000b", "\ud800", "\udcff", "🌙".repeat(31) + "ab"}) {
                new RenameEchoPayload1201(6, relicId, false, invalid).handle(player);
            }
            new RenameEchoPayload1201(6, "", false, "missing identity").handle(player);
            player.getInventory().setItem(0, new ItemStack(ModContent1201.ECHO_SUMMONER));
            new RenameEchoPayload1201(6, relicId, false, "slot was replaced").handle(player);
            player.getInventory().setItem(0, summoner);
            check(binding.stateRevision() == namedRevision, "invalid input and replaced source do not change binding");
            new RenameEchoPayload1201(6, relicId, false, "x".repeat(33)).handle(player);
            new RenameEchoPayload1201(6, relicId, false, "bad\nname").handle(player);
            new RenameEchoPayload1201(6, UUID.randomUUID().toString(), false, "stale relic").handle(player);
            new RenameEchoPayload1201(7, relicId, true, "").handle(player);
            check(EchoRelicState1201.customName(binding.relic()).equals("界".repeat(32))
                    && !EchoRelicState1201.nameVisible(binding.relic()), "reject stale ids, controls and oversized names");
            new RenameEchoPayload1201(6, relicId, false, " 　").handle(player);
            check(EchoRelicState1201.customName(binding.relic()).isEmpty()
                    && !EchoRelicState1201.nameVisible(binding.relic()), "clearing remembers explicit hidden preference");
            EchoRelicState1201.applyName(player, binding.relic());
            check(player.getCustomName() == null && !player.isCustomNameVisible(), "hidden cleared name removes custom label");
            new RenameEchoPayload1201(6, relicId, false, "小猫 🌙").handle(player);
            check(menu.gearLook() == 0 && menu.gearPercent(0) == (float) EchoGearConfig.get().armorInheritance
                    && menu.gearPercent(1) == (float) EchoGearConfig.get().weaponDamageInheritance
                    && menu.gearPercent(2) == (float) EchoGearConfig.get().weaponSpeedInheritance, "server inheritance values");
            player.getInventory().setItem(9, new ItemStack(Items.SKELETON_SKULL, 2));
            menu.clicked(SummonerMenu1201.CUSTOM_SLOT_COUNT, 0, ClickType.QUICK_MOVE, player);
            menu.clicked(SummonerMenu1201.CUSTOM_SLOT_COUNT, 0, ClickType.QUICK_MOVE, player);
            check(binding.gear().get(0).is(Items.SKELETON_SKULL) && binding.gear().get(0).getCount() == 1
                    && player.getInventory().getItem(9).getCount() == 1, "stackable head occupies exactly one slot");
            menu.clicked(EchoGear1201.START, 0, ClickType.PICKUP, player);
            menu.clicked(SummonerMenu1201.CUSTOM_SLOT_COUNT, 0, ClickType.PICKUP, player);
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
                var slot = menu.getSlot(EchoGear1201.START + i);
                check(slot.x == 6 && slot.y == EchoGear1201.SLOT_Y[i] && slot.getMaxStackSize() == 1
                        && !slot.mayPlace(summoner) && !slot.mayPlace(new ItemStack(items[(i + 1) % 5])), "slot filter " + i);
                player.getInventory().setItem(9 + i, new ItemStack(items[i]));
                menu.clicked(SummonerMenu1201.CUSTOM_SLOT_COUNT + i, 0, ClickType.QUICK_MOVE, player);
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
            menu.clicked(SummonerMenu1201.CUSTOM_SLOT_COUNT, 0, ClickType.QUICK_MOVE, player);
            check(player.getInventory().getItem(9).is(Items.IRON_SWORD) && binding.gear().get(4).is(items[4]), "occupied slot");
            menu.clicked(EchoGear1201.WEAPON, 0, ClickType.SWAP, player);
            check(player.getInventory().getItem(0) == summoner && binding.gear().get(4).is(items[4]), "source locked");
            for (int look : new int[] {1, 2, 0, 1}) {
                check(menu.clickMenuButton(player, SummonerMenu1201.BUTTON_LOOK) && menu.gearLook() == look
                        && binding.gearLook() == look, "look cycle " + look);
            }
            var staleStack = summoner.copy();
            var worn = binding.contents();
            worn.get(EchoGear1201.WEAPON).setDamageValue(17);
            check(binding.commitContents(binding.stateRevision(), worn), "commit wear");
            menu.clicked(EchoGear1201.WEAPON, 0, ClickType.PICKUP, player);
            check(menu.getCarried().isEmpty() && menu.getSlot(EchoGear1201.WEAPON).getItem().getDamageValue() == 17,
                    "stale click rejected and weapon wear synchronized");
            var disk = EchoBindingSavedData1201.load(data.save(new net.minecraft.nbt.CompoundTag())).get(binding.summonerId());
            check(EchoRelicState1201.customName(disk.relic()).equals("小猫 🌙")
                    && !EchoRelicState1201.nameVisible(disk.relic()), "hidden name survives saving with gear");
            check(disk.gearLook() == 1 && disk.gear().get(4).getDamageValue() == 17
                    && disk.gear().stream().noneMatch(ItemStack::isEmpty), "saved gear and look");
            verifyRestart(data, binding);
            menu.clicked(EchoGear1201.WEAPON, 0, ClickType.PICKUP, player);
            check(menu.getCarried().getDamageValue() == 17 && binding.gear().get(4).isEmpty(), "withdraw worn sword");
            var carried = menu.getCarried();
            menu.setCarried(ItemStack.EMPTY);
            check(com.yuriscat.echowarrior.compat.menu.SummonerTransfer1201.commit(player, summoner, carried,
                    binding.stateRevision()) == 1 && carried.isEmpty(), "direct insertion");
            check(binding.gear().get(4).getDamageValue() == 17, "direct re-insertion");
            menu.broadcastChanges();
            menu.clicked(EchoGear1201.WEAPON, 0, ClickType.QUICK_MOVE, player);
            check(player.getInventory().getItem(8).getDamageValue() == 17 && binding.gear().get(4).isEmpty(), "shift withdraw");
            menu.removed(player);
            player.getInventory().setItem(0, staleStack);
            EchoBindingSystem1201.synchronize(level, staleStack);
            var reopened = new SummonerMenu1201(7, player.getInventory(), 0);
            player.containerMenu = reopened;
            reopened.broadcastChanges();
            new RenameEchoPayload1201(6, relicId, false, "late packet").handle(player);
            check(EchoRelicState1201.customName(reopened.relicStackForProgress()).equals("小猫 🌙")
                    && EchoRelicState1201.customName(binding.relic()).equals("小猫 🌙")
                    && !EchoRelicState1201.nameVisible(binding.relic()), "reopening rejects previous menu's delayed rename");
            EchoWarrior1201.LOGGER.info("NAME EDGE SELFTEST PASSED unicode=32 invalid=rejected legacy=preserved stale=blocked");
            check(reopened.gearLook() == 1 && !reopened.getSlot(EchoGear1201.WEAPON).hasItem()
                    && reopened.getSlot(8).getItem().is(items[0]) && reopened.getSlot(6).getItem().getCount() == 3,
                    "old physical copy cannot resurrect an extracted weapon");
            EchoWarrior1201.LOGGER.info("GEAR MENU SELFTEST PASSED legacy=8 slots=13 wear=17 looks=3");
        } finally {
            player.containerMenu = player.inventoryMenu;
            data.remove(binding.summonerId());
            data.remove(clickId);
        }
    }

    /** The production-server harness alone enables this cross-process test. */
    private static void verifyRestart(EchoBindingSavedData1201 data, EchoBindingSavedData1201.Binding binding) {
        int boot = Integer.getInteger("echo_warrior.gear_disk_boot", 0);
        if (boot == 0) return;
        UUID id = UUID.fromString("075dacca-d4ae-42a1-a05d-21d3f808bfbd");
        if (boot == 1) {
            check(data.get(id) == null, "restart fixture needs a fresh world");
            var fixture = new ItemStack(ModContent1201.ECHO_SUMMONER);
            fixture.getOrCreateTag().putUUID("EchoWarriorSummonerId", id);
            com.yuriscat.echowarrior.compat.item.SummonerData1201.applyAuthority(fixture, id, null, 0, 1, binding.contents(), 1);
            data.register(fixture);
            data.setDirty();
        } else {
            var previous = data.get(id);
            check(boot == 2 && previous != null && previous.gearLook() == 1, "restore look from disk");
            check(EchoRelicState1201.customName(previous.relic()).equals("小猫 🌙")
                    && !EchoRelicState1201.nameVisible(previous.relic()), "restore hidden name from disk");
            var saved = previous.gear();
            var expected = binding.gear();
            for (int i = 0; i < expected.size(); i++) {
                check(!saved.get(i).isEmpty() && ItemStack.matches(saved.get(i), expected.get(i)), "restore gear " + i);
            }
            check(saved.get(4).getDamageValue() == 17, "restore worn item from disk");
            data.remove(id);
        }
        EchoWarrior1201.LOGGER.info("GEAR DISK SELFTEST PASSED boot={} slots=5 look=1 wear=17", boot);
    }

    private static void check(boolean condition, String step) {
        if (!condition) throw new IllegalStateException("Gear menu: " + step);
    }
}
