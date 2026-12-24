package com.yuriscat.echowarrior.entity;

import com.yuriscat.echowarrior.item.DiscountedTradeSelfTest;
import com.yuriscat.echowarrior.item.SummonerClickSelfTest;
import com.yuriscat.echowarrior.ModItems;
import com.yuriscat.echowarrior.ai.EchoMeleeSectorSelfTest;
import com.yuriscat.echowarrior.item.EchoAccessorySystem;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.inventory.MerchantMenu;
import com.yuriscat.echowarrior.item.DiscountedMerchant;
import com.yuriscat.echowarrior.progress.EchoExperienceSystem;

import com.yuriscat.echowarrior.EchoWarrior;
import com.yuriscat.echowarrior.ModDamageTypes;
import com.yuriscat.echowarrior.ModEffects;
import com.yuriscat.echowarrior.binding.EchoBindingSystem;
import com.yuriscat.echowarrior.config.TunerConfig;
import com.yuriscat.echowarrior.config.TunerSchema;
import com.yuriscat.echowarrior.item.SummonerFuel;
import com.yuriscat.echowarrior.item.EchoGear;
import com.yuriscat.echowarrior.item.EchoGearConfig;
import com.yuriscat.echowarrior.item.EchoIdentity;
import com.yuriscat.echowarrior.menu.SummonerMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.enchantment.Enchantments;
import com.yuriscat.echowarrior.item.TestEchoSummonerItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import com.yuriscat.echowarrior.item.EchoRelicProgress;
import com.yuriscat.echowarrior.item.EchoRelicState;
import com.yuriscat.echowarrior.item.EchoSkillScaling;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import com.yuriscat.echowarrior.ModParticles;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Registered entities, real attribute/effect/damage Mixins, save payloads and range predicates. */
public final class SkillUpdateSelfTest {
    private SkillUpdateSelfTest() { }

    public static ServerPlayer testPlayer(ServerLevel level, String name) {
        var player = new ServerPlayer(level.getServer(), level,
                new com.mojang.authlib.GameProfile(UUID.randomUUID(), name),
                net.minecraft.server.level.ClientInformation.createDefault());
        player.connection = new TestConnection(level, player);
        return player;
    }

    private static class TestConnection extends ServerGamePacketListenerImpl {
        TestConnection(ServerLevel level, ServerPlayer player) {
            super(level.getServer(), new Connection(PacketFlow.SERVERBOUND), player,
                    CommonListenerCookie.createInitial(player.getGameProfile(), false));
        }

        @Override public void send(Packet<?> packet) { }

        // NeoForge adds this method at runtime. Fixture players have no negotiated attachment channels.
        public boolean hasChannel(net.minecraft.resources.Identifier channel) { return false; }
    }

    private static void testDiscountedTrade(ServerLevel level, ServerPlayer player, Merchant villager) {
        var original = new MerchantOffer(new ItemCost(Items.EMERALD, 10), new ItemStack(Items.DIAMOND), 8, 1, 0.0F);
        var offers = villager.getOffers();
        offers.clear();
        offers.add(original);
        villager.setTradingPlayer(player);
        try {
            var session = new DiscountedMerchant(villager);
            var menu = new MerchantMenu(43, player.getInventory(), session);
            int before = player.getInventory().countItem(Items.DIAMOND);
            menu.getSlot(0).set(new ItemStack(Items.EMERALD, 24));
            menu.clicked(2, 0, ContainerInput.QUICK_MOVE, player);
            check(menu.getSlot(0).getItem().isEmpty() && original.getUses() == 3
                    && session.getOffers().get(0).getUses() == 3 && original.getCostA().getCount() == 10,
                    "Shift trade consumes three discounted payments and updates original stock");
            menu.removed(player);
            check(player.getInventory().countItem(Items.DIAMOND) == before + 3,
                    "all three discounted purchases remain after closing");
            DiscountedTradeSelfTest.run(player, villager,
                    new MerchantOffer(new ItemCost(Items.EMERALD, 12), java.util.Optional.of(new ItemCost(Items.GOLD_INGOT, 6)),
                            new ItemStack(Items.DIAMOND), 3, 1, 0.0F),
                    new MerchantOffer(new ItemCost(Items.EMERALD, 1), new ItemStack(Items.DIAMOND), 5, 1, 0.0F),
                    DiscountedMerchant::new, trade -> trade.clicked(2, 0, ContainerInput.QUICK_MOVE, player));
        } finally {
            villager.setTradingPlayer(null);
            player.getInventory().clearContent();
        }
    }

    public static void run(ServerLevel level) {
        List<LivingEntity> fixtures = new ArrayList<>();
        try {
            long now = level.getGameTime();
            var owner = testPlayer(level, "SkillUpdateTest");
            LivingEntity villager = create(level, "minecraft:villager", fixtures);
            testDiscountedTrade(level, owner, (Merchant)villager);
            LivingEntity golem = create(level, "minecraft:iron_golem", fixtures);
            LivingEntity cow = create(level, "minecraft:cow", fixtures);
            LivingEntity wolf = create(level, "minecraft:wolf", fixtures);
            ((TamableAnimal)wolf).tame(owner);
            LivingEntity horse = create(level, "minecraft:horse", fixtures);
            ((net.minecraft.world.entity.animal.equine.AbstractHorse)horse).setTamed(true);
            LivingEntity zombie = create(level, "minecraft:zombie", fixtures);
            LivingEntity warden = create(level, "minecraft:warden", fixtures);
            var guandao = (Mob)create(level, "echo_warrior:guandao_warrior_echo", fixtures);
            EchoMeleeSectorSelfTest.checkCombo(level, guandao, warden, () -> warden.damageCooldownTime = 0);
            var reflectionData = com.yuriscat.echowarrior.binding.EchoBindingSavedData.get(level.getServer());
            var mirror = new ItemStack(com.yuriscat.echowarrior.ModItems.TEST_ECHO_SUMMONER);
            var slots = EchoGear.contents(mirror);
            slots.setItem(0, new ItemStack(com.yuriscat.echowarrior.ModItems.SPIKED_ARMOR_ACCESSORY));
            mirror.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(slots.getItems()));
            var mirrorId = com.yuriscat.echowarrior.item.TestEchoSummonerItem.getOrCreateSummonerId(mirror);
            var records = reflectionData.getClass().getDeclaredField("bindings");
            records.setAccessible(true);
            var reflectionBindings = (java.util.Map<?, ?>)records.get(reflectionData);
            reflectionData.getOrCreate(mirrorId, mirror);
            try {
                var defender = (EchoWarriorEntity)guandao;
                defender.bindTo(owner, mirrorId);
                LivingEntity enemy = create(level, "minecraft:husk", fixtures);
                EchoMeleeSectorSelfTest.checkReflection(level, guandao, owner, wolf, enemy,
                        (source, previous) -> EchoAccessorySystem.reflectMeleeDamage(defender, level, source, previous),
                        ModDamageTypes.source(level, net.minecraft.world.damagesource.DamageTypes.ARROW, enemy),
                        ModDamageTypes.source(level, net.minecraft.world.damagesource.DamageTypes.EXPLOSION, enemy),
                        ModDamageTypes.source(level, ModDamageTypes.SPIKED_ARMOR_REFLECTION, enemy));
            } finally {
                reflectionBindings.remove(mirrorId);
            }
            EchoMeleeSectorSelfTest.checkApproach((Mob)create(level, "echo_warrior:aztec_warrior_echo", fixtures),
                    create(level, "minecraft:husk", fixtures), create(level, "minecraft:husk", fixtures), false);
            check(EchoAssistPolicy.isProtected(wolf) && EchoAssistPolicy.isProtected(horse), "offline-owned pet and tamed mount");
            check(!EchoAssistPolicy.isProtected(cow), "farm animal remains a valid target");
            check(!EchoAssistPolicy.allowsStoredTarget(level, wolf, null, owner.getUUID(), 2),
                    "unloaded source still cannot hurt its owner's pet in All");
            check(!EchoAssistPolicy.allowsStoredTarget(level, villager, null, null, 1)
                    && EchoAssistPolicy.allowsStoredTarget(level, villager, null, null, 2),
                    "unloaded source still respects Assist mode");

            for (String hero : new String[]{"roman_legionary", "aztec_warrior", "egyptian_archer", "guandao_warrior", "japanese_samurai", "viking_berserker"}) {
                EchoWarriorEntity echo = (EchoWarriorEntity)create(level, "echo_warrior:" + hero + "_echo", fixtures);
                ItemStack relic = new ItemStack(BuiltInRegistries.ITEM.getValue(EchoWarrior.id(hero + "_relic")));
                check(EchoRelicState.assistMode(relic) == EchoRelicState.AssistMode.SAFE, "old relic defaults to Protect");
                echo.bindTo(owner, UUID.randomUUID());
                echo.applyRelicState(relic, false);
                Mob mob = (Mob)echo.livingEntity();
                check(!EchoAccessorySystem.canReflectTo(echo, level.damageSources().playerAttack(owner), owner)
                        && !EchoAccessorySystem.canReflectTo(echo, level.damageSources().thorns(zombie), zombie)
                        && !EchoAccessorySystem.canReflectTo(echo, level.damageSources().mobAttack(mob), mob)
                        && EchoAccessorySystem.canReflectTo(echo, level.damageSources().mobAttack(zombie), zombie),
                        hero + " reflection blocks owner, thorns and self but allows a hostile melee attacker");
                for (EchoRelicState.AssistMode mode : EchoRelicState.AssistMode.values()) {
                    EchoRelicState.setAssistMode(relic, mode);
                    check(EchoRelicState.assistMode(relic.copy()) == mode, "relic copy retains Assist");
                    echo.applyRelicState(relic, false);
                    check(echo.assistMode() == mode && EchoAssistPolicy.followsOwner(echo) == (mode != EchoRelicState.AssistMode.OFF),
                            hero + " owner-follow switch");
                    for (LivingEntity protectedTarget : List.of(villager, golem, wolf, horse)) {
                        check(EchoAssistPolicy.allowsTarget(echo, protectedTarget) == (mode == EchoRelicState.AssistMode.ALL),
                                hero + " protected list in " + mode);
                        if (mode != EchoRelicState.AssistMode.ALL) {
                            check(!mob.canAttack(protectedTarget), "target acquisition guard");
                            float before = protectedTarget.getHealth();
                            protectedTarget.damageCooldownTime = 0;
                            protectedTarget.hurtServer(level, ModDamageTypes.source(level,
                                    ModDamageTypes.SPIKED_ARMOR_REFLECTION, mob, owner), 3);
                            check(protectedTarget.getHealth() == before, "counterattack cannot bypass protection");
                        }
                    }
                }
                mob.getAttribute(Attributes.ARMOR).setBaseValue(100);
                check(close(mob.getAttributeValue(Attributes.ARMOR), 100), hero + " armor above vanilla cap");
            }
            zombie.getAttribute(Attributes.ARMOR).setBaseValue(100);
            check(close(zombie.getAttributeValue(Attributes.ARMOR), 30), "ordinary armor cap preserved");
            zombie.getAttribute(Attributes.ARMOR).setBaseValue(0);
            testBleeding(level, now, zombie);
            testFormation(level, fixtures);
            testGuandaoTooltipSnapshot(level, fixtures);
            testLiveLegionArmor(level, fixtures);
            testLegionPlayerRelease(level, owner, fixtures);
            testTunerRules(level, owner, fixtures);
            testFriendlyCombatMemory(level, owner, fixtures);
            testCurse(level, fixtures);
            testReach(level, zombie, cow);
            testArrows(level, fixtures, villager);
            // Existing wear assertions expect a guaranteed point for every eligible hit.
            TunerConfig.withTestValues(Map.of("weaponWear", 100d, "armorWear", 100d), () -> {
                try {
                    testSummonerGear(level, owner, fixtures);
                } catch (ReflectiveOperationException failure) {
                    throw new IllegalStateException("Gear reflection fixture failed", failure);
                }
            });
            EchoCombatState.of(zombie).apply(true, new EchoCombatState.Bleed(UUID.randomUUID(), null, null, 7, now + 120, 1), now);
            LivingEntity restored = create(level, "minecraft:zombie", fixtures);
            loadEntity(level, restored, saveEntity(level, zombie));
            check(EchoCombatState.of(restored).strongest(true, now).damage() == 7
                    && EchoCombatState.of(restored).reachRestricted(now), "real entity NBT retains bleed and hidden timer");
            check(close(EchoSkillScaling.legionArmor(100), 22) && close(EchoSkillScaling.legionArmor(200), 32), "armor growth beyond 100");
            check(close(EchoSkillScaling.legionRelease(100), 2), "200% accumulated release at level 100");
            check(close(EchoSkillScaling.remainingArmor(EchoSkillScaling.conePenetration(150)), 0)
                    && close(EchoSkillScaling.penetrationDamage(EchoSkillScaling.conePenetration(150)), 1.1), "overflow penetration");
            check(EchoSkillScaling.conePierceChance(200) > 1, "pierce chance has no artificial cap");
            testProtection(level, fixtures);
            testViking(level, owner, fixtures);
            EchoWarrior.LOGGER.info("SKILL UPDATE SELFTEST PASSED heroes=6 assist=3 sources=independent curse=flat reach=contact armor=uncapped tooltip=attributes-only");
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Skill update reflection fixture failed: " + failure + "; cause=" + failure.getCause(), failure);
        } finally {
            for (LivingEntity fixture : fixtures) fixture.discard();
        }
    }

    private static void testSummonerGear(ServerLevel level, ServerPlayer owner, List<LivingEntity> fixtures) throws ReflectiveOperationException {
        var config = EchoGearConfig.get();
        if (config.armorInheritance != 50 || config.weaponDamageInheritance != 50 || config.weaponSpeedInheritance != 50
                || !config.equipmentEnchantments || !config.modSpecialEffects) {
            EchoWarrior.LOGGER.info("SUMMONER GEAR SELFTEST SKIPPED requires default equipment percentages and effects");
            return;
        }
        var summoner = new ItemStack(com.yuriscat.echowarrior.ModItems.TEST_ECHO_SUMMONER);
        var id = TestEchoSummonerItem.getOrCreateSummonerId(summoner);
        var data = com.yuriscat.echowarrior.binding.EchoBindingSavedData.get(level.getServer());
        var entries = data.getClass().getDeclaredField("bindings");
        entries.setAccessible(true);
        var bindings = (java.util.Map<?, ?>)entries.get(data);
        try {
            testSummonerClicks(owner, bindings);
            var hero = (RomanLegionaryEchoEntity)create(level, "echo_warrior:roman_legionary_echo", fixtures);
            ItemStack relic = new ItemStack(BuiltInRegistries.ITEM.getValue(EchoWarrior.id("roman_legionary_relic")));
            EchoRelicState.ensureInitialized(relic, level.getRandom(), level.getGameTime());
            var externalName = net.minecraft.network.chat.Component.literal("Existing pet name");
            hero.setCustomName(externalName);
            hero.setCustomNameVisible(true);
            EchoIdentity.apply(hero, relic);
            check(externalName.equals(hero.getCustomName()) && hero.isCustomNameVisible(), "preserve legacy entity name");
            check(!EchoIdentity.visible(relic) && EchoIdentity.rename(relic, "小猫 ABC") && EchoIdentity.visible(relic), "first rename");
            EchoIdentity.toggle(relic);
            check(EchoIdentity.rename(relic, "貓 🌙") && !EchoIdentity.visible(relic)
                    && !EchoIdentity.rename(relic, "a\nb"), "remember hidden across rename, reject newlines");
            for (String invalid : new String[]{"\n", "\t猫", "猫\r", "\u2028", "\u2029", "§cRed",
                    "a\u202eb", "a\u2066b", "a\u0000b", "\ud800", "\udcff", "🌙".repeat(31) + "ab"}) {
                check(!EchoIdentity.rename(relic, invalid), "reject invalid name submission");
            }
            check(EchoIdentity.name(relic).equals("貓 🌙") && !EchoIdentity.visible(relic), "rejected names leave state intact");
            var copyForClear = relic.copy();
            check(EchoIdentity.rename(copyForClear, "🌙".repeat(32)) && EchoIdentity.name(copyForClear).equals("🌙".repeat(32)),
                    "32 supplementary code points fit");
            check(EchoIdentity.rename(copyForClear, " 　") && EchoIdentity.name(copyForClear).isEmpty()
                    && !EchoIdentity.visible(copyForClear), "spaces clear the name and keep hidden preference");
            EchoIdentity.apply(hero, copyForClear);
            check(hero.getCustomName() == null && !hero.isCustomNameVisible(), "explicit clear removes old name");
            var old = new net.minecraft.world.SimpleContainer(8);
            old.setItem(6, new ItemStack(Items.SOUL_SAND, 2));
            old.setItem(7, relic);
            summoner.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(old.getItems()));
            var bag = EchoGear.contents(summoner);
            check(bag.getContainerSize() == 13 && bag.getItem(6).getCount() == 2
                    && EchoIdentity.name(bag.getItem(7)).equals("貓 🌙") && bag.getItem(12).isEmpty(), "expand old eight slots");
            var sword = new ItemStack(Items.DIAMOND_SWORD);
            var plate = new ItemStack(Items.DIAMOND_CHESTPLATE);
            check(EchoGear.slot(plate) == 9 && EchoGear.slot(sword) == 12 && EchoGear.slot(new ItemStack(Items.BOW)) == 12
                    && EchoGear.slot(summoner) == -1 && EchoGear.slot(relic) == -1, "gear slots");
            check(close(EchoGear.speed(sword), 1) && close(EchoGear.speed(new ItemStack(Items.STONE_AXE)), .75), "speed reference");
            check(close(EchoGear.damage(sword, true, 5), 0) && close(EchoGear.damage(sword, false, 5), 3), "melee/ranged isolation");
            bag.setItem(9, plate);
            bag.setItem(12, sword);
            EchoIdentity.setLook(summoner, 1);
            summoner.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(bag.getItems()));
            hero.bindTo(owner, id);
            hero.setBindingGeneration(EchoBindingSystem.activate(level, summoner, owner, hero));
            hero.applyRelicState(relic, false);
            check(hero.gearLook() == 1 && hero.getName().getString().equals("貓 🌙") && !hero.isCustomNameVisible(), "look and name");
            check(close(hero.getAttributeValue(Attributes.ATTACK_DAMAGE), EchoRelicState.attackDamage(relic) + 3)
                    && close(hero.getAttributeValue(Attributes.ARMOR), EchoRelicState.armor(relic) + 4)
                    && close(hero.getAttributeValue(Attributes.ARMOR_TOUGHNESS), 1), "gear contributions");
            testGearAttributeOwnership(level, hero, id, fixtures);
            hero.beginStrike();
            for (int i = 0; i < 3; i++) {
                var enemy = create(level, "minecraft:husk", fixtures);
                check(hero.strike(level, enemy, level.damageSources().mobAttack(hero), 2), "sweep hit " + i);
            }
            hero.hurtArmor(level.damageSources().generic(), 8);
            var used = EchoGear.contents(EchoBindingSystem.authoritativeSummoner(level, id));
            check(used.getItem(12).getDamageValue() == 1 && used.getItem(9).getDamageValue() == 2, "one swipe and armor cost");
            check(!EchoBindingSystem.spendGear(level, hero, 12, sword, ItemStack.EMPTY), "reject stale item");
            check(!saveEntity(level, hero).contains("equipment"), "no duplicate physical equipment");
            var worn = used.getItem(12);
            var last = worn.copy();
            last.setDamageValue(last.getMaxDamage() - 1);
            check(EchoBindingSystem.spendGear(level, hero, 12, worn, last), "set last durability");
            hero.refreshGear();
            hero.beginStrike();
            hero.strike(level, create(level, "minecraft:husk", fixtures), level.damageSources().mobAttack(hero), 2);
            check(EchoGear.contents(EchoBindingSystem.authoritativeSummoner(level, id)).getItem(12).isEmpty()
                    && close(hero.getAttributeValue(Attributes.ATTACK_DAMAGE), EchoRelicState.attackDamage(relic)), "break removes bonus");
            testGearMenu(level, owner, hero, id, fixtures);
            testAreaEffects(level, hero, id, fixtures);
            testBowEffects(level, fixtures);
            testSpecialArmor(level, hero, id, create(level, "minecraft:skeleton", fixtures));
            hero.setBindingGeneration(hero.getBindingGeneration() + 1);
            check(!EchoBindingSystem.spendGear(level, hero, 9, used.getItem(9), ItemStack.EMPTY), "reject stale generation");
            testVolley(level, owner, id, fixtures);
            EchoWarrior.LOGGER.info("SUMMONER GEAR SELFTEST PASSED legacy=8 slots=13 names=unicode armor=half sweep=once break=true stale=rejected");
        } finally {
            bindings.remove(id);
            data.setDirty();
        }
    }

    private static void testVolley(ServerLevel level, ServerPlayer owner, UUID id, List<LivingEntity> fixtures) {
        var archer = (EgyptianArcherEchoEntity)create(level, "echo_warrior:egyptian_archer_echo", fixtures);
        archer.setPos(8, 255, 8);
        var relic = new ItemStack(BuiltInRegistries.ITEM.getValue(EchoWarrior.id("egyptian_archer_relic")));
        EchoRelicState.ensureInitialized(relic, level.getRandom(), level.getGameTime());
        if (EchoRelicState.skillEnabled(relic, EgyptianArcherEchoEntity.SKILL_CHARIOT_VOLLEY))
            EchoRelicState.toggleSkill(relic, EgyptianArcherEchoEntity.SKILL_CHARIOT_VOLLEY);
        var summoner = EchoBindingSystem.authoritativeSummoner(level, id).copy();
        var contents = new net.minecraft.world.SimpleContainer(SummonerMenu.CUSTOM_SLOT_COUNT);
        var bow = new ItemStack(Items.CROSSBOW);
        bow.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.MULTISHOT), 1);
        contents.setItem(7, relic);
        contents.setItem(12, bow);
        summoner.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(contents.getItems()));
        EchoBindingSystem.commitPhysicalStack(level, summoner);
        archer.bindTo(owner, id);
        archer.setBindingGeneration(EchoBindingSystem.activate(level, summoner, owner, archer));
        archer.applyRelicState(relic, false);
        var targets = new ArrayList<LivingEntity>();
        for (int i = 0; i < 6; i++) {
            var victim = create(level, "minecraft:husk", fixtures);
            victim.setPos(5 + i, 255, 12);
            targets.add(victim);
        }
        java.util.function.Supplier<List<EgyptianArcherArrowEntity>> shots = () -> level.getEntitiesOfClass(
                EgyptianArcherArrowEntity.class, archer.getBoundingBox().inflate(4), a -> a.getOwner() == archer);
        java.util.function.IntSupplier cost = () -> EchoGear.contents(EchoBindingSystem.authoritativeSummoner(level, id))
                .getItem(12).getDamageValue();
        try {
            archer.fireBackstepVolley(level, List.of());
            archer.fireMainShot(level, targets.getFirst(), null);
            check(cost.getAsInt() == 0 && shots.get().isEmpty(), "aborted shots are free");
            archer.fireMainShot(level, targets.getFirst(), targets.getFirst());
            check(cost.getAsInt() == 3 && shots.get().size() == 3, "multishot cost/count " + cost.getAsInt() + "/" + shots.get().size());
            archer.fireBackstepVolley(level, targets);
            check(cost.getAsInt() == 4 && shots.get().size() == 9, "backstep cost/count " + cost.getAsInt() + "/" + shots.get().size());
            EchoWarrior.LOGGER.info("SUMMONER VOLLEY SELFTEST PASSED aborted=0 multishot=3/3 backstep=6/1");
        } finally {
            for (var shot : shots.get()) shot.discard();
        }
    }

    private static void testSummonerClicks(ServerPlayer owner, Map<?, ?> bindings) {
        var target = new ItemStack(ModItems.TEST_ECHO_SUMMONER);
        var id = TestEchoSummonerItem.getOrCreateSummonerId(target);
        try {
            SummonerClickSelfTest.run(owner, target, ModItems.ROMAN_LEGIONARY_RELIC, ModItems.HEART_SPROUT_AMBER_ACCESSORY,
                    () -> owner.inventoryMenu.clicked(36, 0, ContainerInput.PICKUP, owner),
                    stack -> EchoGear.contents(stack).getItems());
        } finally {
            bindings.remove(id);
        }
    }

    private static void testGearMenu(ServerLevel level, ServerPlayer owner, RomanLegionaryEchoEntity hero, UUID id,
                                     List<LivingEntity> fixtures) {
        var inventory = owner.getInventory();
        var physical = EchoBindingSystem.authoritativeSummoner(level, id).copy();
        inventory.setItem(0, physical);
        inventory.setItem(9, new ItemStack(Items.DIAMOND_SWORD));
        try {
            var menu = new SummonerMenu(92, inventory, 0, physical);
            int source = SummonerMenu.CUSTOM_SLOT_COUNT + 27;
            SummonerClickSelfTest.lockedSource(owner, menu, source, () -> menu.clicked(source, 0, ContainerInput.PICKUP, owner));
            EchoWarrior.LOGGER.info("SUMMONER CLICK SELFTEST PASSED swap=both partial=1 conflicts=blocked source=locked");
            check(!menu.quickMoveStack(owner, SummonerMenu.CUSTOM_SLOT_COUNT).isEmpty()
                    && inventory.getItem(9).isEmpty() && menu.getSlot(12).getItem().is(Items.DIAMOND_SWORD), "shift equip sword");
            check(menu.clickMenuButton(owner, SummonerMenu.BUTTON_LOOK) && menu.gearLook() == 2, "B to hidden");
            var relic = menu.getSlot(7).getItem();
            menu.rename(owner, UUID.randomUUID().toString(), "旧遗物");
            check(EchoIdentity.name(relic).equals("貓 🌙"), "stale rename rejected");
            menu.rename(owner, EchoRelicState.relicId(relic), "小猫");
            hero.refreshGear();
            check(hero.getName().getString().equals("小猫") && hero.gearLook() == 2, "live identity and style");
            hero.beginStrike();
            hero.strike(level, create(level, "minecraft:husk", fixtures), level.damageSources().mobAttack(hero), 2);
            menu.removed(owner);
            check(EchoGear.contents(EchoBindingSystem.authoritativeSummoner(level, id)).getItem(12).getDamageValue() == 1,
                    "closing stale menu must not repair weapon");
            EchoWarrior.LOGGER.info("SUMMONER MENU SELFTEST PASSED shift=true look=hidden staleRename=rejected close=preserved");
        } finally {
            inventory.setItem(0, ItemStack.EMPTY);
            inventory.setItem(9, ItemStack.EMPTY);
        }
    }

    private static void testGearAttributeOwnership(ServerLevel level, RomanLegionaryEchoEntity hero, UUID id,
                                                   List<LivingEntity> fixtures) throws ReflectiveOperationException {
        var detect = LivingEntity.class.getDeclaredMethod("detectEquipmentUpdates");
        detect.setAccessible(true);
        var armor = hero.getAttribute(Attributes.ARMOR);
        var attack = hero.getAttribute(Attributes.ATTACK_DAMAGE);
        var plate = hero.getItemBySlot(EquipmentSlot.CHEST);
        var blade = hero.getItemBySlot(EquipmentSlot.MAINHAND);
        var chestStats = plate.get(DataComponents.ATTRIBUTE_MODIFIERS);
        var bladeStats = blade.get(DataComponents.ATTRIBUTE_MODIFIERS);
        var shieldId = EchoWarrior.id("test_physical_armor");
        var weaponId = EchoWarrior.id("test_physical_weapon");
        double attackBefore = attack.getValue(), armorBefore = armor.getValue();
        detect.invoke(hero);
        check(close(attack.getValue(), attackBefore) && close(armor.getValue(), armorBefore), "initial equipment pass");
        long revision = EchoBindingSystem.stateRevision(level, id);
        // Simulate third-party attribute rebuilds after the working copies have been handed out.
        var rewritten = ItemAttributeModifiers.builder()
                .add(Attributes.ARMOR, new AttributeModifier(shieldId, 19, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.CHEST)
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(weaponId, .75, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL), EquipmentSlotGroup.CHEST)
                .build();
        plate.set(DataComponents.ATTRIBUTE_MODIFIERS, rewritten);
        blade.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(weaponId, 31, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .build());
        hero.flushGear();
        detect.invoke(hero);
        check(close(attack.getValue(), attackBefore) && close(armor.getValue(), armorBefore), "rewritten modifiers applied twice");
        check(EchoBindingSystem.stateRevision(level, id) == revision, "attribute-only rewrite changed summoner");
        // Removal uses vanilla's previous stack copy and must not remove an unrelated modifier with the same ID.
        armor.addTransientModifier(new AttributeModifier(shieldId, 1, AttributeModifier.Operation.ADD_VALUE));
        plate.set(DataComponents.ATTRIBUTE_MODIFIERS, chestStats);
        blade.set(DataComponents.ATTRIBUTE_MODIFIERS, bladeStats);
        hero.flushGear();
        detect.invoke(hero);
        check(armor.getModifier(shieldId) != null && close(armor.getValue(), armorBefore + 1)
                && close(attack.getValue(), attackBefore), "equipment cleanup removed independent stats");
        armor.removeModifier(shieldId);
        var control = create(level, "minecraft:husk", fixtures);
        var physical = new ItemStack(Items.DIAMOND_CHESTPLATE);
        physical.set(DataComponents.ATTRIBUTE_MODIFIERS, rewritten);
        control.setItemSlot(EquipmentSlot.CHEST, physical);
        detect.invoke(control);
        check(control.getAttribute(Attributes.ARMOR).getModifier(shieldId) != null, "physical equipment disabled");
        control.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        detect.invoke(control);
        check(control.getAttribute(Attributes.ARMOR).getModifier(shieldId) == null, "physical equipment not removed");
        EchoWarrior.LOGGER.info("SUMMONER ATTRIBUTES SELFTEST PASSED reapply=blocked independent=preserved physical=normal");
    }

    private static void testAreaEffects(ServerLevel level, RomanLegionaryEchoEntity hero, UUID id, List<LivingEntity> fixtures) {
        var fire = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FIRE_ASPECT);
        for (var item : List.of(Items.DIAMOND_SWORD, Items.DIAMOND_AXE)) {
            for (var mode : List.of("restore", "party", "balanced")) {
                var weapon = new ItemStack(item);
                weapon.enchant(fire, 1);
                var prior = EchoGear.contents(EchoBindingSystem.authoritativeSummoner(level, id)).getItem(12);
                check(EchoBindingSystem.spendGear(level, hero, 12, prior, weapon), "install enchanted weapon");
                hero.refreshGear();
                // Compare with one actual weapon hit. Loader hooks can change the nominal axe cost.
                var single = weapon.copy();
                var control = create(level, "minecraft:husk", fixtures);
                single.hurtEnemy(control, hero);
                single.postHurtEnemy(control, hero);
                check(single.getDamageValue() > 0, "single weapon hit consumed no durability " + item);
                hero.beginStrike();
                int ignited = 0;
                for (int i = 0; i < 3; i++) {
                    var target = create(level, "minecraft:husk", fixtures);
                    check(hero.strike(level, target, level.damageSources().mobAttack(hero), 2, mode), "direct attack " + mode);
                    if (target.isOnFire()) ignited++;
                }
                int expected = mode.equals("party") || mode.equals("restore") && item == Items.DIAMOND_SWORD ? 3 : 1;
                check(ignited == expected, "Fire Aspect " + item + "/" + mode + " ignited " + ignited);
                check(EchoGear.contents(EchoBindingSystem.authoritativeSummoner(level, id)).getItem(12).getDamageValue()
                        == single.getDamageValue(), "one weapon cost " + mode);
            }
        }
        EchoWarrior.LOGGER.info("SUMMONER AREA SELFTEST PASSED fireAspectABC sword=3/3/1 axe=1/3/1 costs=one");
    }

    private static void testBowEffects(ServerLevel level, List<LivingEntity> fixtures) {
        var archer = (EgyptianArcherEchoEntity)create(level, "echo_warrior:egyptian_archer_echo", fixtures);
        var bow = new ItemStack(Items.BOW);
        var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        bow.enchant(enchantments.getOrThrow(Enchantments.POWER), 3);
        bow.enchant(enchantments.getOrThrow(Enchantments.FLAME), 1);
        var arrow = com.yuriscat.echowarrior.ModEntities.EGYPTIAN_ARCHER_ARROW.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        var loaded = com.yuriscat.echowarrior.ModEntities.EGYPTIAN_ARCHER_ARROW.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        try {
            arrow.configure(archer, EchoRelicState.EgyptianArrowMode.OFF, 5, false);
            arrow.setEchoWeapon(level, bow);
            bow.shrink(1);
            loadEntity(level, loaded, saveEntity(level, arrow));
            var target = create(level, "minecraft:husk", fixtures);
            target.getAttribute(Attributes.ARMOR).setBaseValue(0);
            float before = target.getHealth();
            loaded.onHitEntity(new net.minecraft.world.phys.EntityHitResult(target));
            check(close(before - target.getHealth(), 6) && target.isOnFire(),
                    "saved arrow retains half Power III and full Flame " + (before - target.getHealth()) + "/" + target.isOnFire());
            EchoWarrior.LOGGER.info("SUMMONER BOW SELFTEST PASSED powerIII=half flame=true snapshot=reloaded");
        } finally {
            arrow.discard();
            loaded.discard();
        }
    }

    @SuppressWarnings("unchecked")
    private static void testSpecialArmor(ServerLevel level, RomanLegionaryEchoEntity hero, UUID id, LivingEntity attacker) throws ReflectiveOperationException {
        var armor = BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse("ftbic:quantum_chestplate"));
        if (armor != null && armor != Items.AIR) {
            for (int i = 0; i < 4; i++) {
                var piece = new ItemStack(BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(
                        "ftbic:quantum_" + List.of("helmet","chestplate","leggings","boots").get(i))));
                check(EchoGear.slot(piece) == 8 + i, "FTB IC armor slot " + i);
                if (i == 1) armor.getClass().getMethod("setEnergy", ItemStack.class, double.class).invoke(armor, piece, 50_000D);
                var current = EchoGear.contents(EchoBindingSystem.authoritativeSummoner(level, id)).getItem(i + 8);
                check(EchoBindingSystem.spendGear(level, hero, 8 + i, current, piece), "install FTB IC piece");
            }
            hero.refreshGear();
            float residual = specialArmorDamage(level, hero, attacker, 4);
            ItemStack chest = EchoGear.contents(EchoBindingSystem.authoritativeSummoner(level, id)).getItem(9);
            double energy = (double)armor.getClass().getMethod("getEnergy", ItemStack.class).invoke(armor, chest);
            check(close(residual, 0) && close(energy, 30_000), "quantum absorption billed once " + energy + "/" + residual);
            check(close(specialArmorDamage(level, hero, attacker, 10), 4), "quantum partial absorption");
            check(close(specialArmorDamage(level, hero, attacker, 10), 10), "empty battery");
            EchoWarrior.LOGGER.info("SUMMONER ENERGY SELFTEST PASSED full=true partial=true empty=true");
        }
        Class<?> components;
        try { components = Class.forName("com.leclowndu93150.thaumaturge.registry.TTDataComponents"); }
        catch (ClassNotFoundException absent) { return; }
        var holder = (java.util.function.Supplier<?>)components.getField("RUNIC_CHARGE").get(null);
        var charge = (net.minecraft.core.component.DataComponentType<Integer>)holder.get();
        var plate = new ItemStack(Items.DIAMOND_CHESTPLATE);
        plate.set(charge, 3);
        var old = EchoGear.contents(EchoBindingSystem.authoritativeSummoner(level, id)).getItem(9);
        check(EchoBindingSystem.spendGear(level, hero, 9, old, plate), "install runic plate");
        hero.refreshGear();
        var summoner = EchoBindingSystem.authoritativeSummoner(level, id);
        var key = net.minecraft.world.item.component.CustomData.EMPTY;
        check(summoner.getOrDefault(DataComponents.CUSTOM_DATA, key).copyTag().getIntOr("EchoRunicCapacity", 0) == 3, "runic capacity");
        EchoBindingSystem.updateShield(hero, 3, 2, 0);
        hero.refreshGear();
        check(close(specialArmorDamage(level, hero, attacker, 3), 1), "consume shield before health");
        hero.refreshGear();
        check(close(specialArmorDamage(level, hero, attacker, 3), 3), "no free recharge");
        check(summoner.getOrDefault(DataComponents.CUSTOM_DATA, key).copyTag().getLongOr("EchoRunicNext", 0)
                > level.getGameTime(), "shield recovery delay");
        EchoWarrior.LOGGER.info("SUMMONER RUNIC SELFTEST PASSED capacity=3 paid=2 overflow=1 cooldown=true");
    }

    private static float specialArmorDamage(ServerLevel level, RomanLegionaryEchoEntity hero, LivingEntity attacker, float amount) {
        // Generic bypasses ordinary armor. Strike from behind so the Roman's own shield cannot mask a failed payment.
        hero.setYBodyRot(0);
        attacker.setPos(hero.getX(), hero.getY(), hero.getZ() - 1);
        hero.damageCooldownTime = 0;
        hero.setHealth(hero.getMaxHealth());
        float before = hero.getHealth();
        hero.hurtServer(level, ModDamageTypes.source(level, net.minecraft.world.damagesource.DamageTypes.GENERIC, attacker), amount);
        return before - hero.getHealth();
    }

    private static void testProtection(ServerLevel level, List<LivingEntity> fixtures) {
        var attacker = create(level, "minecraft:skeleton", fixtures);
        var guandao = create(level, "echo_warrior:guandao_warrior_echo", fixtures);
        var roman = (RomanLegionaryEchoEntity)create(level, "echo_warrior:roman_legionary_echo", fixtures);
        var viking = create(level, "echo_warrior:viking_berserker_echo", fixtures);
        for (var hero : List.of(guandao, roman, viking)) {
            hero.getAttribute(Attributes.ARMOR).setBaseValue(0);
            hero.setYBodyRot(0);
            hero.setHealth(hero.getMaxHealth());
        }
        var arrow = net.minecraft.world.entity.EntityTypes.ARROW.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        arrow.setDeltaMovement(0, 0, 1);
        guandao.setHealth(guandao.getMaxHealth() / 2);
        float before = guandao.getHealth();
        guandao.hurtServer(level, level.damageSources().arrow(arrow, attacker), 8);
        arrow.discard();
        check(close(before - guandao.getHealth(), 3.4), "arrow + growing valor HP " + (before - guandao.getHealth()));
        attacker.setPos(0, 100, 1);
        before = roman.getHealth();
        roman.hurtServer(level, level.damageSources().mobAttack(attacker), 8);
        check(close(before - roman.getHealth(), 4), "front bulwark HP " + (before - roman.getHealth()));
        attacker.setPos(0, 100, -1);
        before = viking.getHealth();
        viking.hurtServer(level, level.damageSources().mobAttack(attacker), 8);
        check(close(before - viking.getHealth(), 6), "rear protection HP " + (before - viking.getHealth()));
        EchoWarrior.LOGGER.info("ECHO PROTECTION SELFTEST PASSED arrow=3.4 front=4 rear=6");

        var controller = testPlayer(level, "ShieldOwner");
        controller.setPos(roman.position());
        roman.bindTo(controller, UUID.randomUUID());
        controller.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        int strength = EchoAuraAuditSystem.formationStrength(roman, controller);
        check(strength == 1, "nearby controller holds a shield");
        EchoAuraAuditSystem.applyFormation(roman, strength, false);
        roman.damageCooldownTime = 0;
        roman.setYBodyRot(0);
        attacker.setPos(0, 100, 1);
        before = roman.getHealth();
        roman.hurtServer(level, level.damageSources().mobAttack(attacker), 8);
        check(close(before - roman.getHealth(), 3.4), "bulwark + one formation HP " + (before - roman.getHealth()));

        // Armor reduction is nonlinear. The aura must scale the measured remainder, not the raw hit.
        var ally = (AztecWarriorEchoEntity)create(level, "echo_warrior:aztec_warrior_echo", fixtures);
        ally.bindTo(controller, UUID.randomUUID());
        ally.getAttribute(Attributes.ARMOR).setBaseValue(15);
        before = ally.getHealth();
        ally.hurtServer(level, level.damageSources().mobAttack(attacker), 8);
        float baseline = before - ally.getHealth();
        ally.damageCooldownTime = 0;
        ally.setHealth(before);
        EchoAuraAuditSystem.applyFormation(ally, strength, false);
        ally.hurtServer(level, level.damageSources().mobAttack(attacker), 8);
        check(baseline > 0 && baseline < 8 && close(before - ally.getHealth(), baseline * 0.85),
                "shield applied after armor " + baseline + "/" + (before - ally.getHealth()));
        EchoWarrior.LOGGER.info("LEGION FORMATION DAMAGE PASSED raw=8 frontal=0.5 formation=0.85 loss=3.4 armored=true");
    }

    private static void testViking(ServerLevel level, ServerPlayer owner, List<LivingEntity> fixtures) throws ReflectiveOperationException {
        var echo = (VikingBerserkerEchoEntity)create(level, "echo_warrior:viking_berserker_echo", fixtures);
        var cow = create(level, "minecraft:cow", fixtures);
        var raider = create(level, "minecraft:vindicator", fixtures);
        echo.setPos(0, 160, 0);
        cow.setPos(0, 160, 1);
        raider.setPos(0, 160, 1);
        raider.getAttribute(Attributes.ARMOR).setBaseValue(0);
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(250);
        cow.setHealth(250);
        check(close(echo.attackSpeedMultiplier(), 1), "base attack speed at zero rage");
        float before = raider.getHealth();
        echo.setTarget(raider);
        echo.strike(level, raider);
        check(close(before - raider.getHealth(), 10.5), "Viking deals 50% extra damage to illagers");
        echo.setTarget(cow);
        for (int i = 0; i < 9; i++) {
            cow.damageCooldownTime = 0;
            before = cow.getHealth();
            echo.strike(level, cow);
            check(close(before - cow.getHealth(), 7), "ordinary creature takes normal Viking damage");
            if (i == 3) check(echo.rage() == 50 && close(echo.attackSpeedMultiplier(), 1.5), "half rage attack speed");
        }
        check(echo.rage() == 100 && echo.enraged() && close(echo.attackSpeedMultiplier(), 2), "ten hits enter rage at double speed");
        long now = level.getGameTime();
        check(!echo.hurtServer(level, level.damageSources().mobAttack(raider), 9), "blessing protects immediately on activation");
        echo.setHealth(10);
        echo.tickRage(now + 20);
        check(echo.rage() == 95 && Math.abs(echo.getHealth() - 10.32F) < 0.001, "rage regeneration uses max HP");
        cow.damageCooldownTime = 0;
        echo.strike(level, cow);
        check(echo.rage() == 100 && echo.enraged(), "combat refills active rage");
        var snapshot = new CompoundTag();
        echo.writeMigrationState(snapshot);
        var restored = (VikingBerserkerEchoEntity)create(level, "echo_warrior:viking_berserker_echo", fixtures);
        restored.readMigrationState(snapshot);
        check(restored.enraged() && restored.rage() == 100, "bound reconstruction retains rage");
        check(!restored.hurtServer(level, level.damageSources().generic(), 4), "reconstruction retains remaining blessing immunity");
        var attack = level.damageSources().mobAttack(raider);
        echo.setYBodyRot(0);
        raider.setPos(0, 160, -1);
        check(close(echo.applySkillProtection(attack, 8), 4), "rage rear melee protection");
        for (int i = 2; i <= 21; i++) echo.tickRage(now + 20L * i);
        check(!echo.enraged() && echo.rage() == 0 && echo.attackSpeedMultiplier() == 1, "twenty seconds exhaust full rage and stacks");
        check(close(echo.applySkillProtection(attack, 8), 6), "normal rear melee protection");
        raider.setPos(0, 160, 1);
        check(close(echo.applySkillProtection(attack, 8), 8), "front damage never protected");
        var arrow = net.minecraft.world.entity.EntityTypes.ARROW.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        arrow.setDeltaMovement(0, 0, 1);
        check(close(echo.applySkillProtection(level.damageSources().arrow(arrow, raider), 8), 4), "incoming rear arrow uses travel direction");
        VikingControl.apply(raider, true, EchoSkillScaling.vikingArmorBreak(7));
        check(raider.getEffect(ModEffects.HOOK_STUN).getDuration() == 20 && raider.getEffect(ModEffects.HOOK_ARMOR_BREAK).getAmplifier() == 3,
                "hook stun and attack-scaled armor break");
        check(close(EchoSkillScaling.vikingLeapDamage(14), 17.5), "attack-scaled leap");
        check(close(EchoSkillScaling.vikingPlunderChance(7, false), 0.05)
                        && close(EchoSkillScaling.vikingPlunderChance(7, true), 0.00625)
                        && close(EchoSkillScaling.vikingPlunderChance(14, false), 0.06)
                        && close(EchoSkillScaling.vikingPlunderChance(14, true), 0.0075),
                "first and repeat plunder rolls both scale at half their former rates");

        for (String id : new String[]{"sheep", "evoker", "ravager"}) {
            var mob = create(level, "minecraft:" + id, fixtures);
            var original = level.getServer().reloadableRegistries().getLootTable(mob.getLootTable().orElseThrow());
            var table = VikingPlunder.buildTable(level, original);
            var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                    .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.THIS_ENTITY, mob)
                    .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, mob.position())
                    .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.DAMAGE_SOURCE, level.damageSources().mobAttack(echo))
                    .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ATTACKING_ENTITY, echo)
                    .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.DIRECT_ATTACKING_ENTITY, echo)
                    .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.LAST_DAMAGE_PLAYER, owner)
                    .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.ENTITY);
            boolean any = false;
            for (int seed = 1; seed <= 64; seed++) {
                for (var stack : table.getRandomItems(params, (long)seed)) {
                    any = true;
                    check(id.equals("sheep") && stack.is(net.minecraft.world.item.Items.MUTTON)
                            || id.equals("evoker") && stack.is(net.minecraft.world.item.Items.EMERALD), "steals only looting-eligible entries: " + stack);
                }
            }
            check(any == !id.equals("ravager"), "filtered real loot table for " + id);
        }
        testVikingSweep(level, fixtures, now);
        testVikingAxeReach(level, fixtures, now);
        testVikingBloodRush(level, fixtures, now);
        testVikingHookImpact(level, owner, fixtures, now);
        testVikingHookLedges(level, fixtures, now);
        UUID first = echo.plunderIdentity(), second = restored.plunderIdentity();
        var untouched = create(level, "minecraft:cow", fixtures);
        EchoCombatState.of(untouched).recordPlunder(first);
        var reloaded = create(level, "minecraft:cow", fixtures);
        loadEntity(level, reloaded, saveEntity(level, untouched));
        var history = EchoCombatState.of(reloaded);
        check(history.plunderedBy(second, true) && !history.plunderedBy(second, false) && history.plunderedBy(first, false),
                "shared and individual plunder history survives entity save");
        check(!EchoCombatState.of(create(level, "minecraft:cow", fixtures)).plunderedBy(first, true), "another victim starts fresh");
        var boss = create(level, "minecraft:wither", fixtures);
        check(!VikingPlunder.eligibleTarget(boss, false) && VikingPlunder.eligibleTarget(boss, true)
                && VikingPlunder.eligibleTarget(cow, false) && !VikingPlunder.eligibleTarget(owner, true), "boss toggle and player exclusion");
        EchoWarrior.LOGGER.info("VIKING COMBAT SELFTEST PASSED sweep=35% rage-cap=30 speed=1-2.5 siphon=per-victim haste=per-swing blessing=20/8 plunder=shared-personal-boss hook-impact=75% rage-particles=1,1 cast-facing=tracked hook-range=4/5.5 hook-refund=10/20 axe-reach=75% hook-ledge=2");
    }

    private static void testVikingAxeReach(ServerLevel level, List<LivingEntity> fixtures, long now) throws ReflectiveOperationException {
        var echo = (VikingBerserkerEchoEntity)create(level, "echo_warrior:viking_berserker_echo", fixtures);
        echo.setPos(8, 254, 8);
        level.getChunkAt(echo.blockPosition());
        var target = create(level, "minecraft:husk", fixtures);
        var inner = create(level, "minecraft:husk", fixtures);
        var outer = create(level, "minecraft:husk", fixtures);
        for (var mob : List.of(target, inner, outer)) {
            mob.setPos(echo.position());
            mob.getAttribute(Attributes.ARMOR).setBaseValue(0);
            check(level.addFreshEntity(mob), "place axe reach fixture");
        }
        var tick = echo.getClass().getDeclaredMethod("tickCombat", ServerLevel.class, long.class);
        tick.setAccessible(true);
        echo.setTarget(target);
        target.setPos(echo.position().add(0, 0, 2.11));
        tick.invoke(echo, level, now);
        check(!echo.hasDirectedAction(), "ordinary axe waits outside 2.10");
        target.setPos(echo.position().add(1.50, 0, 1.50));
        check(!echo.isWithinMeleeAttackRange(target), "AI keeps approaching outside diagonal axe reach");
        target.setPos(echo.position().add(0, 0, 2.09));
        tick.invoke(echo, level, now + 1);
        check(echo.hasDirectedAction(), "ordinary axe starts within 2.10");
        inner.setPos(echo.position().add(0, 0, 1.98));
        outer.setPos(echo.position().add(0, 0, 2.00));
        target.setPos(echo.position().add(0, 0, 2.48));
        tick.invoke(echo, level, now + 9);
        check(target.getHealth() == target.getMaxHealth(), "main target can escape past 2.475 during windup");
        check(close(inner.getMaxHealth() - inner.getHealth(), 2.45) && outer.getHealth() == outer.getMaxHealth(),
                "1.98 is swept and 2.00 is out of range on a 0.6-wide target");
        target.setPos(echo.position().add(0, 0, 2.09));
        tick.invoke(echo, level, now + 60);
        target.setPos(echo.position().add(0, 0, 2.47));
        tick.invoke(echo, level, now + 68);
        check(close(target.getMaxHealth() - target.getHealth(), 7), "opposite axe still hits a retreating target within 2.475");
        var start = echo.getClass().getDeclaredMethod("start", int.class, long.class, int.class, int.class, LivingEntity.class, float.class);
        start.setAccessible(true);
        target.setPos(echo.position().add(0, 0, 3.29));
        target.damageCooldownTime = 0;
        start.invoke(echo, 4, now + 90, 24, 16, target, 1F);
        float health = target.getHealth();
        echo.strike(level, target);
        check(close(health - target.getHealth(), EchoSkillScaling.vikingLeapDamage(7)), "Blood Rush retains its own contact distance");
    }

    private static void testVikingHookLedges(ServerLevel level, List<LivingEntity> fixtures, long now) throws ReflectiveOperationException {
        record Terrain(String name, double height, int platformEndZ, boolean roof, double expectedY, double expectedZ) {}
        var cases = List.of(
                new Terrain("flat", 0, 10, false, 0, 9.95),
                new Terrain("bottom slab", 0.5, 10, false, 0.5, 9.95),
                new Terrain("one block", 1, 10, false, 1, 9.95),
                new Terrain("two blocks", 2, 10, false, 2, 9.95),
                new Terrain("exposed edge", 2, 8, false, 0, 9.95),
                new Terrain("low ceiling", 2, 10, true, 0, 11.30),
                new Terrain("three blocks", 3, 8, false, 0, 12.40));
        int baseY = 265;
        level.getChunkAt(new BlockPos(8, baseY, 8));
        var original = new HashMap<BlockPos, BlockState>();
        var tick = VikingBerserkerEchoEntity.class.getDeclaredMethod("tickCombat", ServerLevel.class, long.class);
        tick.setAccessible(true);
        try {
            for (var terrain : cases) {
                for (var cursor : BlockPos.betweenClosed(7, baseY - 1, 6, 9, baseY + 5, 14)) {
                    int dy = cursor.getY() - baseY, z = cursor.getZ();
                    var block = Blocks.AIR;
                    if (dy == -1 || z <= terrain.platformEndZ() && dy < (int)terrain.height()
                            || terrain.roof() && z == 11 && dy == 3) block = Blocks.STONE;
                    else if (z <= terrain.platformEndZ() && dy == 0 && terrain.height() == 0.5) block = Blocks.STONE_SLAB;
                    var previous = level.getBlockState(cursor);
                    if (previous != block.defaultBlockState()) {
                        original.putIfAbsent(cursor.immutable(), previous);
                        level.setBlockAndUpdate(cursor, block.defaultBlockState());
                    }
                }
                var echo = (VikingBerserkerEchoEntity)create(level, "echo_warrior:viking_berserker_echo", fixtures);
                var mob = create(level, "minecraft:husk", fixtures);
                echo.setPos(8.5, baseY + terrain.height(), 8.5);
                mob.setPos(8.5, baseY, 12.4);
                echo.setOnGround(true);
                mob.setOnGround(true);
                mob.getAttribute(Attributes.ARMOR).setBaseValue(0);
                check(level.addFreshEntity(mob), "place hook ledge fixture");
                echo.setTarget(mob);
                tick.invoke(echo, level, now);
                boolean cast = terrain.height() <= 2;
                check((echo.skillStatus(now).hookRemaining() > 0) == cast, terrain.name() + " hook eligibility");
                for (int t = 1; t <= 16; t++) tick.invoke(echo, level, now + t);
                check(close(mob.getY() - baseY, terrain.expectedY()) && close(mob.getZ(), terrain.expectedZ()),
                        terrain.name() + " hook landed at " + mob.position());
                check(level.noCollision(mob, mob.getBoundingBox()) && mob.hasEffect(ModEffects.HOOK_STUN) == cast,
                        terrain.name() + " collision and stun");
                double expectedDamage = terrain.expectedZ() == 9.95 ? 5.25 : 0;
                check(close(mob.getMaxHealth() - mob.getHealth(), expectedDamage), terrain.name() + " hook damage");
                mob.discard();
            }
        } finally {
            original.forEach(level::setBlockAndUpdate);
        }
    }

    private static void testVikingBloodRush(ServerLevel level, List<LivingEntity> fixtures, long now) {
        var echo = (VikingBerserkerEchoEntity)create(level, "echo_warrior:viking_berserker_echo", fixtures);
        double baseSpeed = echo.getAttributeValue(Attributes.MOVEMENT_SPEED);
        check(echo.hurtServer(level, level.damageSources().generic(), 2), "Blood Rush requires actual damage");
        check(close(echo.getAttributeValue(Attributes.MOVEMENT_SPEED), baseSpeed * 1.8), "Blood Rush starts at +80%");
        var saved = new CompoundTag();
        echo.writeMigrationState(saved);
        var restored = (VikingBerserkerEchoEntity)create(level, "echo_warrior:viking_berserker_echo", fixtures);
        restored.readMigrationState(saved);
        double[] multipliers = {1.80, 1.45, 1.20, 1.05, 1.00};
        for (int t = 0; t <= 40; t += 10) {
            restored.updateRushSpeed(now + t);
            check(close(restored.getAttributeValue(Attributes.MOVEMENT_SPEED), baseSpeed * multipliers[t / 10]), "Blood Rush curve tick " + t);
            var status = restored.skillStatus(now + t);
            check(status.rushRemaining() == 100 - t && status.hookRemaining() == 0, "independent Blood Rush cooldown");
        }
        var old = saved.copy();
        old.remove("RushSpeedEnds");
        echo.readMigrationState(old);
        check(close(echo.getAttributeValue(Attributes.MOVEMENT_SPEED), baseSpeed), "old cooldown alone never starts a speed burst");
        saved.putLong("HookReady", now + 160);
        saved.putInt("Rage", 10);
        saved.putLong("NextDecay", now + 20);
        var halfway = VikingBerserkerEchoEntity.SkillStatus.fromSnapshot(saved, now + 50);
        check(halfway.rage() == 0 && !halfway.enraged() && halfway.hookRemaining() == 110 && halfway.rushRemaining() == 50,
                "unloaded Viking skill indicators follow world time");
        check(close(VikingBerserkerEchoEntity.SkillStatus.cooldownProgress(2, 70, 50), 0.5)
                        && close(VikingBerserkerEchoEntity.SkillStatus.cooldownProgress(1, 80, 0), 0.5)
                        && close(VikingBerserkerEchoEntity.SkillStatus.cooldownProgress(4, 60, 50), 1),
                "each cooldown fills only its own skill icon");
    }

    private static void testVikingHookImpact(ServerLevel level, ServerPlayer observer, List<LivingEntity> fixtures, long now) throws ReflectiveOperationException {
        var echo = (VikingBerserkerEchoEntity)create(level, "echo_warrior:viking_berserker_echo", fixtures);
        echo.setPos(8.5, 240, 8);
        level.getChunkAt(echo.blockPosition());
        var first = create(level, "minecraft:husk", fixtures);
        var second = create(level, "minecraft:husk", fixtures);
        first.setPos(8.5, 240, 13);
        second.setPos(9.7, 240, 12);
        check(level.addFreshEntity(first) && level.addFreshEntity(second), "place two hook targets");
        echo.setTarget(first);
        var tick = echo.getClass().getDeclaredMethod("tickCombat", ServerLevel.class, long.class);
        tick.setAccessible(true);
        List<ClientboundLevelParticlesPacket> angerBursts = new ArrayList<>();
        var oldConnection = observer.connection;
        var oldPosition = observer.position();
        observer.connection = new TestConnection(level, observer) {
            @Override public void send(Packet<?> packet) {
                if (packet instanceof ClientboundLevelParticlesPacket fx && (fx.particle() == ModParticles.VIKING_ANGER
                        || fx.particle() == ModParticles.VIKING_HURT_ANGER))
                    angerBursts.add(fx);
            }
        };
        observer.setPos(echo.position());
        level.players().add(observer);
        try {
            echo.hurtServer(level, level.damageSources().generic(), 2);
            echo.hurtServer(level, level.damageSources().generic(), 2);
            check(echo.rage() == 5 && angerBursts.size() == 1, "only effective incoming damage emits one initial anger symbol");
            var oldDirection = create(level, "minecraft:husk", fixtures);
            oldDirection.setPos(15, 240, 8);
            check(level.addFreshEntity(oldDirection), "place hook facing control");
            var windDown = new CompoundTag();
            echo.writeMigrationState(windDown);
            windDown.putLong("NextAttack", now + 80);
            echo.readMigrationState(windDown);
            first.setPos(12.51, 240, 8);
            tick.invoke(echo, level, now);
            check(echo.skillStatus(now).hookRemaining() == 0, "no eligible target leaves Hook Axe ready");
            first.setPos(12.5, 241.5, 8);
            second.setPos(11.3, 240, 8.5);
            var sidestep = create(level, "minecraft:husk", fixtures);
            sidestep.setPos(11.3, 240, 7.4);
            var escape = create(level, "minecraft:husk", fixtures);
            escape.setPos(11.28, 240, 7.8);
            var outsider = create(level, "minecraft:husk", fixtures);
            outsider.setPos(8.5, 240, 13);
            check(level.addFreshEntity(sidestep) && level.addFreshEntity(escape) && level.addFreshEntity(outsider), "place grace controls");
            echo.setYBodyRot(90);
            tick.invoke(echo, level, now);
            check(echo.skillStatus(now).hookRemaining() == 160, "eligible target automatically triggers Hook Axe during normal attack recovery");
            check(close(Math.abs(net.minecraft.util.Mth.wrapDegrees(echo.yBodyRot - 90)), 48), "a rear target starts a fast partial turn");
            for (int t = 1; t <= 5; t++) tick.invoke(echo, level, now + t);
            check(close(net.minecraft.util.Mth.wrapDegrees(echo.yBodyRot + 90), 0), "windup turns body towards first position");
            first.setPos(8.5, 240, 13.5);
            second.setPos(8.5, 240, 8.95);
            sidestep.setPos(11.7, 240, 9.2);
            escape.setPos(8.5, 240, 13.51);
            for (int t = 6; t <= 14; t++) tick.invoke(echo, level, now + t);
            check(close(net.minecraft.util.Mth.wrapDegrees(echo.yBodyRot), 0) && close(echo.getYHeadRot(), echo.yBodyRot),
                    "body and head follow the moving target before release");
            tick.invoke(echo, level, now + 15);
            check(first.getHealth() == first.getMaxHealth() && first.getZ() == 13.5, "no damage during hook windup");
            tick.invoke(echo, level, now + 16);
            for (var enemy : List.of(first, second, sidestep)) {
                check(echo.distanceTo(enemy) < 2.0 && enemy.hasEffect(ModEffects.HOOK_STUN)
                        && enemy.hasEffect(ModEffects.HOOK_ARMOR_BREAK), "targets arrive under hook control");
                check(close(enemy.getMaxHealth() - enemy.getHealth(), 5.25), "the pull hits each target immediately after armor break");
            }
            tick.invoke(echo, level, now + 17);
            check(echo.rage() == 21 && angerBursts.size() == 2, "one injury and one three-target attack send two initial marks");
            check(close(second.getZ(), 8.95), "a locked target moving into point-blank range is hit without being pushed away");
            check(!escape.hasEffect(ModEffects.HOOK_STUN) && !outsider.hasEffect(ModEffects.HOOK_STUN),
                    "grace ends past 5.5 and cannot acquire an unmarked distant bystander");
            check(oldDirection.getX() == 15 && oldDirection.getHealth() == oldDirection.getMaxHealth(), "old hook direction cannot pull");
            check(angerBursts.getFirst().particle() == ModParticles.VIKING_HURT_ANGER
                    && angerBursts.get(1).particle() == ModParticles.VIKING_ANGER,
                    "injury and outgoing damage preserve separate lifetime profiles");
            long burstTime = level.getGameTime();
            echo.tickRageMarks(level, burstTime);
            check(angerBursts.size() == 2, "secondary marks wait at least one tick");
            echo.tickRageMarks(level, burstTime + 1);
            check(angerBursts.size() == 4, "each rage event adds exactly one mark on the next tick");
            echo.tickRageMarks(level, burstTime + 2);
            for (var firstMark : angerBursts.subList(0, 2)) {
                var siblings = angerBursts.stream().filter(fx -> fx.particle() == firstMark.particle()).toList();
                check(siblings.size() >= 2 && siblings.size() <= 3, "two or three marks per rage event");
                for (var sibling : siblings.subList(1, siblings.size())) {
                    double separation = Math.hypot(sibling.x() - firstMark.x(), sibling.z() - firstMark.z());
                    check(separation > 0.03 && separation < 0.30, "staggered marks use neighboring launch positions");
                }
            }
            for (var fx : angerBursts) {
                double radius = Math.hypot(fx.x() - echo.getX(), fx.z() - echo.getZ());
                check(radius <= echo.getBbWidth() * 0.23 && close(fx.y(), echo.getBoundingBox().maxY + 0.20 * echo.getScale()),
                        "each rage mark originates above the head");
                check(fx.count() == 1 && fx.xDist() == 0 && fx.yDist() == 0 && fx.zDist() == 0 && fx.xMaxSpeed() == 0 && fx.yMaxSpeed() == 0 && fx.zMaxSpeed() == 0,
                        "the packet leaves motion to the vanilla angry-villager provider");
            }
            int emitted = angerBursts.size();
            check(close(first.getMaxHealth() - first.getHealth(), 5.25), "no repeat hit on the recovery frame");

            var obstruction = new net.minecraft.core.BlockPos(8, 240, 11);
            var previousBlock = level.getBlockState(obstruction);
            try {
                first.setPos(8.5, 240, 12);
                tick.invoke(echo, level, now + 159);
                check(echo.skillStatus(now + 159).hookRemaining() == 1, "cannot recast one tick early");
                tick.invoke(echo, level, now + 160);
                check(echo.skillStatus(now + 160).hookRemaining() == 160, "second hook automatically locks at 4 blocks on expiry");
                first.setPos(8.5, 240, 13.5);
                first.damageCooldownTime = 0;
                level.setBlockAndUpdate(obstruction, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                tick.invoke(echo, level, now + 176);
                check(first.getZ() < 13.5 && echo.distanceTo(first) > 3 && close(first.getMaxHealth() - first.getHealth(), 5.25)
                        && angerBursts.size() == emitted, "blocked pull cannot deliver a melee hit or a rage burst");
            } finally {
                level.setBlockAndUpdate(obstruction, previousBlock);
            }
            var full = new CompoundTag();
            full.putInt("Rage", 100);
            full.putBoolean("Enraged", true);
            echo.readMigrationState(full);
            second.damageCooldownTime = 0;
            echo.resolveHits(level, second, List.of());
            check(angerBursts.size() == emitted, "a full meter cannot emit a gain burst");
            var relic = new ItemStack(BuiltInRegistries.ITEM.getValue(EchoWarrior.id("viking_berserker_relic")));
            EchoRelicState.toggleSkill(relic, 4);
            echo.applyRelicState(relic, false);
            second.damageCooldownTime = 0;
            echo.resolveHits(level, second, List.of());
            echo.damageCooldownTime = 0;
            echo.hurtServer(level, level.damageSources().generic(), 2);
            check(echo.rage() == 0 && angerBursts.size() == emitted, "disabled rage produces no attack or injury feedback");

            var furious = (VikingBerserkerEchoEntity)create(level, "echo_warrior:viking_berserker_echo", fixtures);
            furious.setPos(echo.position());
            furious.readMigrationState(full);
            first.setPos(8.5, 240, 12);
            second.setPos(9, 240, 11.5);
            first.damageCooldownTime = 0;
                second.damageCooldownTime = 0;
            float firstHealth = first.getHealth(), secondHealth = second.getHealth();
            furious.setTarget(first);
            tick.invoke(furious, level, now);
            tick.invoke(furious, level, now + 11);
            int refund = 160 - 11 - furious.skillStatus(now + 11).hookRemaining();
            check(first.getHealth() < firstHealth && second.getHealth() < secondHealth
                            && (refund == 10 || refund == 20),
                    "a damaging frenzy hook discounts its own cooldown once across the entire group");
        } finally {
            level.players().remove(observer);
            observer.connection = oldConnection;
            observer.setPos(oldPosition);
        }
    }

    private static void testVikingSweep(ServerLevel level, List<LivingEntity> fixtures, long now) throws ReflectiveOperationException {
        var echo = (VikingBerserkerEchoEntity)create(level, "echo_warrior:viking_berserker_echo", fixtures);
        echo.setPos(8, 220, 8);
        level.getChunkAt(echo.blockPosition());
        List<LivingEntity> pack = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            var mob = create(level, "minecraft:husk", fixtures);
            mob.setPos(8 + (i % 3 - 1) * 0.16, 220, 9.4 + (i / 3) * 0.12);
            mob.getAttribute(Attributes.ARMOR).setBaseValue(0);
            mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
            check(level.addFreshEntity(mob), "spawn sweep fixture");
            pack.add(mob);
        }
        var behind = create(level, "minecraft:husk", fixtures);
        behind.setPos(8, 220, 6);
        behind.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0);
        check(level.addFreshEntity(behind), "spawn rear control");
        var start = echo.getClass().getDeclaredMethod("start", int.class, long.class, int.class, int.class, LivingEntity.class, float.class);
        start.setAccessible(true);
        var tick = echo.getClass().getDeclaredMethod("tickCombat", ServerLevel.class, long.class);
        tick.setAccessible(true);
        LivingEntity primary = pack.getFirst();
        echo.setTarget(primary);
        start.invoke(echo, 1, now, 18, 8, primary, 1F);
        tick.invoke(echo, level, now + 8);
        check(echo.rage() == 30 && close(primary.getMaxHealth() - primary.getHealth(), 7), "sweep primary and 30 rage ceiling");
        for (var enemy : pack.subList(1, pack.size()))
            check(close(enemy.getMaxHealth() - enemy.getHealth(), 2.45), "35% on each secondary");
        check(behind.getHealth() == behind.getMaxHealth(), "axe cannot hit behind");
        var setup = new CompoundTag();
        setup.putInt("Rage", 100);
        setup.putBoolean("Enraged", true);
        setup.putLong("HookReady", now + 160);
        echo.readMigrationState(setup);
        echo.setHealth(5);
        echo.getRandom().setSeed(631);
        List<LivingEntity> siphonVictims = new ArrayList<>();
        for (int i = 0; i < 32; i++) siphonVictims.add(create(level, "minecraft:cow", fixtures));
        echo.resolveHits(level, null, siphonVictims);
        check(echo.getHealth() > 5.25F && echo.attackSpeedMultiplier() <= 2.101F, "multiple independent secondary siphons, at most one haste stack");
        int remaining = echo.skillStatus(now).hookRemaining();
        check(remaining == 150 || remaining == 140, "one enraged attack rolls one hook refund across all victims");
        echo.resolveHits(level, null, List.of());
        check(echo.skillStatus(now).hookRemaining() == remaining, "a miss does not refund Hook Axe");
        var extra = pack.get(1);
        var refunds = new java.util.HashSet<Integer>();
        for (int i = 0; i < 32; i++) {
            echo.readMigrationState(setup);
            extra.setHealth(extra.getMaxHealth());
            extra.damageCooldownTime = 0;
            echo.resolveHits(level, extra, List.of());
            refunds.add(160 - echo.skillStatus(now).hookRemaining());
        }
        check(refunds.equals(java.util.Set.of(10, 20)), "seeded damaging attacks produce both half-second and one-second refunds");
        setup.putLong("HookReady", now + 5);
        echo.readMigrationState(setup);
        extra.damageCooldownTime = 0;
        echo.resolveHits(level, extra, List.of());
        check(echo.skillStatus(now).hookRemaining() == 0, "partial remaining second refunds to ready");
        setup.putInt("HasteStacks", 5);
        echo.readMigrationState(setup);
        check(close(echo.attackSpeedMultiplier(), 2.5), "five stacks add to full rage speed");

        setup.putInt("Rage", 90);
        setup.putBoolean("Enraged", false);
        setup.putLong("HookReady", now + 120);
        echo.readMigrationState(setup);
        primary.damageCooldownTime = 0;
        echo.resolveHits(level, primary, List.of());
        check(echo.skillStatus(now).hookRemaining() == 120, "the strike activating frenzy does not retroactively refund Hook Axe");
        behind.setDeltaMovement(Vec3.ZERO);
        tick.invoke(echo, level, now + 7);
        check(behind.getDeltaMovement().horizontalDistanceSqr() == 0, "wave waits for arms to open");
        tick.invoke(echo, level, now + 8);
        check(behind.getDeltaMovement().z < -0.05 && behind.getHealth() == behind.getMaxHealth(), "wave pushes rear enemy outward without damage");
        behind.setDeltaMovement(Vec3.ZERO);
        tick.invoke(echo, level, now + 9);
        check(behind.getDeltaMovement().horizontalDistanceSqr() == 0, "wave fires only once");
        tick.invoke(echo, level, now + 20);
        check(echo.hurtServer(level, level.damageSources().generic(), 2), "blessing immunity ends with animation");
    }
    private static void testBleeding(ServerLevel level, long now, LivingEntity target) {
        for (boolean wound : new boolean[]{false, true}) {
            EchoCombatState state = EchoCombatState.of(target);
            UUID strong = UUID.randomUUID(), weak = UUID.randomUUID();
            state.apply(wound, new EchoCombatState.Bleed(strong, null, null, 8, now + 40, 1), now);
            state.apply(wound, new EchoCombatState.Bleed(weak, null, null, 3, now + 80, 1), now);
            check(state.strongest(wound, now + 39).damage() == 8, "strongest active source");
            state.apply(wound, new EchoCombatState.Bleed(weak, null, null, 4, now + 100, 1), now + 39);
            check(state.strongest(wound, now + 41).damage() == 4, "weak hit cannot extend strong source");
            EchoCombatState restored = new EchoCombatState();
            restored.load(state.save());
            check(restored.strongest(wound, now + 41).damage() == 4 && restored.strongest(wound, now + 101) == null,
                    "per-source expiry and snapshot round trip");
            state.clear(wound);
            state.apply(wound, new EchoCombatState.Bleed(strong, null, null, 3, now + 80, 1), now);
            CompoundTag tag = state.save();
            tag.putLong(wound ? "NextObsidian" : "NextLeaf", -1L); // Due even at game time 0/1; zero means unset.
            state.load(tag);
            target.damageCooldownTime = 0;
            target.setHealth(target.getMaxHealth());
            float before = target.getHealth();
            boolean ticked = EchoBleeding.tick(level, target, wound);
            check(ticked && close(before - target.getHealth(), 3), "real periodic damage wound=" + wound + " time=" + now + " actual=" + (before - target.getHealth()));
            check(!EchoBleeding.tick(level, target, wound), "refresh never adds a second tick at same time");
            var effect = wound ? ModEffects.OBSIDIAN_WOUND : ModEffects.BLEEDING;
            target.addEffect(new MobEffectInstance(effect, 80));
            target.removeEffect(effect);
            check(state.strongest(wound, now) == null, "cleansing cannot resurrect old sources on reapplication");
            state.clear(wound);
        }
    }


    private static void testGuandaoTooltipSnapshot(ServerLevel level, List<LivingEntity> fixtures) throws ReflectiveOperationException {
        var guandao = (GuandaoWarriorEchoEntity)create(level, "echo_warrior:guandao_warrior_echo", fixtures);
        var stacks = GuandaoWarriorEchoEntity.class.getDeclaredMethod("setValorStacks", int.class);
        var multiplier = GuandaoWarriorEchoEntity.class.getDeclaredMethod("valorDamageMultiplier");
        stacks.setAccessible(true);
        multiplier.setAccessible(true);
        guandao.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(30);
        check(close(guandao.skillTooltipAttackDamage(), 30), "tooltip uses current attack at zero Valor");
        guandao.addEffect(new MobEffectInstance(ModEffects.WEAPONS_RAISED, 100));
        check(close(guandao.skillTooltipAttackDamage(), 39), "tooltip includes effective attack attribute buffs");
        stacks.invoke(guandao, 5);
        check(guandao.getValorStacks() == 5 && close((Double)multiplier.invoke(guandao), 1.3),
                "active Growing Valor retains its combat multiplier");
        check(close(guandao.skillTooltipAttackDamage(), 39), "tooltip excludes separate final damage passives");
        guandao.removeEffect(ModEffects.WEAPONS_RAISED);
        check(close(guandao.skillTooltipAttackDamage(), 30), "tooltip updates when attack buff expires");
    }

    private static void testFormation(ServerLevel level, List<LivingEntity> fixtures) {
        LivingEntity recipient = create(level, "echo_warrior:aztec_warrior_echo", fixtures);
        var attack = recipient.getAttribute(Attributes.ATTACK_DAMAGE);
        attack.setBaseValue(10);
        attack.addTransientModifier(new AttributeModifier(EchoWarrior.id("skill_test_add"), 5, AttributeModifier.Operation.ADD_VALUE));
        attack.addTransientModifier(new AttributeModifier(EchoWarrior.id("skill_test_multi"), 0.2, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        recipient.addEffect(new MobEffectInstance(ModEffects.WEAPONS_RAISED, 100));
        check(close(attack.getValue(), 23.4), "formation includes other additive and multiplicative gains");
        recipient.addEffect(new MobEffectInstance(ModEffects.WEAPONS_RAISED, 100));
        check(close(attack.getValue(), 23.4), "same-name aura does not stack");
        recipient.removeEffect(ModEffects.WEAPONS_RAISED);
        check(close(attack.getValue(), 18), "formation removes cleanly");
    }


    private static void testFriendlyCombatMemory(ServerLevel level, ServerPlayer owner, List<LivingEntity> fixtures)
            throws ReflectiveOperationException {
        var other = create(level, "minecraft:cow", fixtures);
        var board = level.getScoreboard();
        var team = board.addPlayerTeam("ew" + UUID.randomUUID().toString().substring(0, 10));
        var oldPosition = owner.position();
        int oldTicks = owner.tickCount;
        other.setPos(17, 220, 16);
        level.getChunkAt(other.blockPosition());
        check(level.addFreshEntity(other), "place combat memory control");
        try {
            owner.setPos(16, 220, 16);
            owner.tickCount = 12;
            board.addPlayerToTeam(owner.getScoreboardName(), team);
            for (String id : List.of("roman_legionary", "aztec_warrior", "egyptian_archer", "guandao_warrior",
                    "japanese_samurai", "viking_berserker")) {
                var hero = create(level, "echo_warrior:" + id + "_echo", fixtures);
                hero.setPos(owner.position());
                ((EchoWarriorEntity)hero).bindTo(owner, UUID.randomUUID());
                hero.tickCount = 12;
                board.addPlayerToTeam(hero.getScoreboardName(), team);
                var select = hero.getClass().getDeclaredMethod("selectProtectiveTarget", LivingEntity.class);
                Object[] args = {owner};
                select.setAccessible(true);
                for (int channel = 0; channel < 3; channel++) {
                    hero.setLastHurtByMob(null);
                    owner.setLastHurtByMob(null);
                    owner.setLastHurtMob(null);
                    board.addPlayerToTeam(other.getScoreboardName(), team);
                    rememberHit(channel, hero, owner, other);
                    board.removePlayerFromTeam(other.getScoreboardName(), team);
                    check(select.invoke(hero, args) != other, id + " ignored a formerly friendly hit, channel " + channel);
                    rememberHit(channel, hero, owner, other);
                    check(select.invoke(hero, args) == other, id + " accepted a new hostile hit, channel " + channel);
                }
            }
        } finally {
            board.removePlayerTeam(team);
            owner.setLastHurtByMob(null);
            owner.setLastHurtMob(null);
            owner.setPos(oldPosition);
            owner.tickCount = oldTicks;
        }
    }

    private static void rememberHit(int channel, LivingEntity hero, ServerPlayer owner, LivingEntity other) {
        switch (channel) {
            case 0 -> hero.setLastHurtByMob(other);
            case 1 -> owner.setLastHurtByMob(other);
            case 2 -> owner.setLastHurtMob(other);
            default -> throw new AssertionError(channel);
        }
    }

    private static void testLegionPlayerRelease(ServerLevel level, ServerPlayer owner, List<LivingEntity> fixtures)
            throws ReflectiveOperationException {
        var roman = (RomanLegionaryEchoEntity)create(level, "echo_warrior:roman_legionary_echo", fixtures);
        var monster = create(level, "minecraft:husk", fixtures);
        var attacker = testPlayer(level, "LegionAttacker");
        var charge = roman.getClass().getDeclaredField("legionEnduresUntil");
        charge.setAccessible(true);
        var cancel = roman.getClass().getDeclaredMethod("cancelLegionEndures");
        cancel.setAccessible(true);
        var finish = roman.getClass().getDeclaredMethod("finishLegionEndures", ServerLevel.class);
        finish.setAccessible(true);
        var scoreboard = level.getScoreboard();
        var team = scoreboard.addPlayerTeam("ew" + UUID.randomUUID().toString().substring(0, 10));
        ItemStack summoner = new ItemStack(com.yuriscat.echowarrior.ModItems.TEST_ECHO_SUMMONER);
        UUID summonerId = com.yuriscat.echowarrior.item.TestEchoSummonerItem.getOrCreateSummonerId(summoner);
        var data = com.yuriscat.echowarrior.binding.EchoBindingSavedData.get(level.getServer());
        var entries = data.getClass().getDeclaredField("bindings");
        entries.setAccessible(true);
        var bindings = (java.util.Map<?, ?>)entries.get(data);
        level.players().add(owner);
        try {
            roman.bindTo(owner, summonerId);
            roman.setBindingGeneration(com.yuriscat.echowarrior.binding.EchoBindingSystem.activate(level, summoner, owner, roman));
            check(owner.getUUID().equals(roman.getOwnerUuid()), "fixture has an authoritative controller");
            roman.setPos(16, 220, 16);
            monster.setPos(17, 220, 16);
            level.getChunkAt(monster.blockPosition());
            check(level.addFreshEntity(monster), "place Legion release control");
            charge.setLong(roman, level.getGameTime() + 100);
            check(!roman.canReceiveLegionRelease(attacker) && roman.canReceiveLegionRelease(monster),
                    "bystander excluded from damage and knockback, monster remains eligible");
            roman.setPermanentlyInvulnerable(true);
            roman.hurtServer(level, level.damageSources().playerAttack(attacker), 3);
            check(!roman.canReceiveLegionRelease(attacker), "rejected damage never enrolls a player");
            roman.setPermanentlyInvulnerable(false);
            check(!roman.canAttack(attacker), "an attack on the companion alone cannot start owner retaliation");
            EchoPvp.record(owner, level.damageSources().playerAttack(attacker));
            check(roman.canAttack(attacker) == owner.canHarmPlayer(attacker), "owner retaliation respects server PvP");
            check(EchoAssistPolicy.allowsStoredTarget(level, attacker, summonerId, owner.getUUID(), 2)
                    == owner.canHarmPlayer(attacker), "stored projectile and bleeding sources recheck owner retaliation");
            TunerConfig.withTestValues(Map.of("pvpStyle", 0d), () -> {
                check(!roman.canAttack(attacker) && !EchoAssistPolicy.allowsStoredTarget(level, attacker, summonerId,
                        owner.getUUID(), 2) && roman.canAttack(monster), "cooperation protects players, not monsters");
            });
            roman.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, 0));
            roman.setAbsorptionAmount(4);
            roman.damageCooldownTime = 0;
            float health = roman.getHealth();
            roman.hurtServer(level, level.damageSources().playerAttack(attacker), 3);
            check(roman.getHealth() == health && (roman.getAbsorptionAmount() < 4) == attacker.canHarmPlayer(owner),
                    "attacker consumed absorption only with server PvP enabled");
            check(roman.canReceiveLegionRelease(attacker) == owner.canHarmPlayer(attacker), "effective hit respects PvP");
            scoreboard.addPlayerToTeam(owner.getScoreboardName(), team);
            scoreboard.addPlayerToTeam(attacker.getScoreboardName(), team);
            check(!roman.canReceiveLegionRelease(attacker), "joining the owner's team before release protects the attacker");
            team.setAllowFriendlyFire(false);
            roman.damageCooldownTime = 0;
            float protectedHealth = roman.getHealth(), protectedAbsorption = roman.getAbsorptionAmount();
            roman.hurtServer(level, level.damageSources().playerAttack(attacker), 3);
            check(roman.getHealth() == protectedHealth && roman.getAbsorptionAmount() == protectedAbsorption,
                    "friendly player hit preserves both health and absorption with friendly fire off");
            check(!EchoAssistPolicy.allowsDamage(roman, level.damageSources().playerAttack(attacker)),
                    "server team friendly-fire rule protects its companion");
            team.setAllowFriendlyFire(true);
            check(EchoAssistPolicy.allowsDamage(roman, level.damageSources().playerAttack(attacker)) == attacker.canHarmPlayer(owner),
                    "server PvP permission controls incoming friendly damage");
            scoreboard.removePlayerFromTeam(attacker.getScoreboardName(), team);
            float before = monster.getHealth();
            finish.invoke(roman, level);
            check(monster.getHealth() < before && monster.getDeltaMovement().horizontalDistanceSqr() > 0,
                    "Legion still damages and knocks back a monster that never hit it");
            charge.setLong(roman, level.getGameTime() + 100);
            check(!roman.canReceiveLegionRelease(attacker), "previous charge cannot authorize a player");
            roman.damageCooldownTime = 0;
            roman.hurtServer(level, level.damageSources().playerAttack(attacker), 3);
            check(roman.canReceiveLegionRelease(attacker) == owner.canHarmPlayer(attacker), "second charge enrolls independently");
            cancel.invoke(roman);
            check(!roman.canReceiveLegionRelease(attacker), "cancel clears current attackers");
        } finally {
            bindings.remove(summonerId);
            data.setDirty();
            level.players().remove(owner);
            scoreboard.removePlayerTeam(team);
        }
    }

    private static void testFuelTable(ServerLevel level, ServerPlayer owner, Map<?, ?> bindings) {
        var custom = new ItemStack(Items.IRON_SWORD);
        custom.setDamageValue(3);
        custom.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("named fuel"));
        custom.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.UNBREAKING), 1);
        check(SummonerFuel.value(custom) == 37 && SummonerFuel.value(new ItemStack(Items.IRON_SWORD)) == 37
                && !SummonerFuel.isFuel(ItemStack.EMPTY) && !SummonerFuel.isFuel(new ItemStack(Items.DIAMOND)),
                "fuel uses the registry ID regardless of name, damage or enchantments");
        check(SummonerFuel.fits(89963, 37) && !SummonerFuel.fits(89964, 37)
                && !SummonerFuel.fits(90001, Integer.MAX_VALUE), "conversion requires the full value to fit");
        TunerConfig.withTestValues(TunerSchema.withFuels(Map.of(), Map.of()), () ->
                check(!SummonerFuel.isFuel(custom) && !SummonerFuel.isFuel(new ItemStack(Items.SOUL_SAND))
                        && !SummonerFuel.isFuel(new ItemStack(Items.SOUL_SOIL))
                        && !SummonerFuel.isFuel(new ItemStack(Items.ROTTEN_FLESH))
                        && SummonerFuel.inputTooltip().size() == 2, "empty fuel table disables defaults and updates the hint"));
        TunerConfig.withTestValues(TunerSchema.withFuels(Map.of(), Map.of("missing_mod:absent", 12,
                "minecraft:paper", 3)), () -> check(SummonerFuel.inputTooltip().size() == 3,
                "unregistered items are omitted from the fuel hint"));
        TunerConfig.withTestValues(TunerSchema.withFuels(Map.of(), Map.of("minecraft:stick", 1, "minecraft:coal", 2,
                "minecraft:paper", 3, "minecraft:leather", 4, "minecraft:iron_ingot", 5, "minecraft:gold_ingot", 6,
                "minecraft:diamond", 7, "minecraft:redstone", 8)), () -> check(SummonerFuel.inputTooltip().size() == 9,
                "long fuel hints show six entries and a remainder"));
        var physical = new ItemStack(com.yuriscat.echowarrior.ModItems.TEST_ECHO_SUMMONER);
        var id = TestEchoSummonerItem.getOrCreateSummonerId(physical);
        var inventory = owner.getInventory();
        var oldStack = inventory.getItem(0);
        var oldMenu = owner.containerMenu;
        int oldTick = owner.tickCount;
        try {
            inventory.setItem(0, physical);
            owner.tickCount = 1;
            var menu = new SummonerMenu(93, inventory, 0, physical);
            owner.containerMenu = menu;
            var paper = new ItemStack(Items.PAPER, 3);
            paper.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("named stack"));
            check(menu.insertIntoOpenSummoner(paper) && paper.isEmpty()
                    && !menu.insertIntoOpenSummoner(new ItemStack(Items.PAPER))
                    && !menu.insertIntoOpenSummoner(custom.copy()) && !menu.getSlot(EchoGear.WEAPON).hasItem(),
                    "fuel ID permits a named stack without merging mismatched components or falling back to gear");
            owner.tickCount = 5;
            menu.broadcastChanges();
            menu.broadcastChanges();
            check(SummonerFuel.amount(physical) == 17 && menu.getSlot(SummonerMenu.FUEL_SLOT).getItem().getCount() == 2,
                    "duplicate menu broadcasts consume only one fuel item");
            TunerConfig.withTestValues(TunerSchema.withFuels(Map.of(), Map.of()), () -> {
                check(!menu.getSlot(SummonerMenu.FUEL_SLOT).mayPlace(new ItemStack(Items.PAPER))
                        && menu.insertIntoOpenSummoner(custom.copy()) && menu.getSlot(EchoGear.WEAPON).hasItem(),
                        "disabled fuel cannot be restocked and does not block equipment");
                menu.clicked(SummonerMenu.FUEL_SLOT, 1, net.minecraft.world.inventory.ContainerInput.PICKUP, owner);
                check(menu.getCarried().getCount() == 1 && menu.getSlot(SummonerMenu.FUEL_SLOT).getItem().getCount() == 1
                        && SummonerFuel.amount(physical) == 17, "withdraw disabled fuel without changing balance");
            });
        } finally {
            owner.containerMenu = oldMenu;
            inventory.setItem(0, oldStack);
            owner.tickCount = oldTick;
            bindings.remove(id);
        }
    }

    private static void testTunerRules(ServerLevel level, ServerPlayer owner, List<LivingEntity> fixtures)
            throws ReflectiveOperationException {
        var a = new EchoPvp();
        var b = new EchoPvp();
        UUID one = owner.getUUID(), two = UUID.randomUUID(), third = UUID.randomUUID();
        a.hit(1, one, two, b, 20);
        check(a.active(1, two, 20) && !b.active(1, one, 20) && !a.active(1, third, 20), "only the aggressor is eligible");
        b.hit(1, two, one, a, 70);
        a.hit(1, one, two, b, 119);
        check(a.active(1, two, 119) && b.active(1, one, 119)
                && !a.active(1, two, 120) && !b.active(1, one, 120), "one shared, non-renewable five-second window");
        a.hit(2, one, two, null, 120);
        a.hit(2, one, two, null, 319);
        check(a.active(2, two, 518) && !a.active(2, two, 519) && !a.active(0, two, 319),
                "conflict renews for ten seconds, cooperation cannot retaliate");
        check(!a.prune(2, 518, third) && a.prune(2, 519, null), "expired windows are collected without affecting other fights");
        b.hit(2, two, one, null, 600);
        check(b.prune(2, 601, one) && !b.active(2, one, 601), "no retaliation against a respawned opponent");

        var hero = (RomanLegionaryEchoEntity)create(level, "echo_warrior:roman_legionary_echo", fixtures);
        var server = level.getServer();
        var data = com.yuriscat.echowarrior.binding.EchoBindingSavedData.get(server);
        var field = data.getClass().getDeclaredField("bindings");
        field.setAccessible(true);
        var bindings = (Map<?, ?>)field.get(data);
        var first = new ItemStack(com.yuriscat.echowarrior.ModItems.TEST_ECHO_SUMMONER);
        var second = first.copy();
        var id = TestEchoSummonerItem.getOrCreateSummonerId(first);
        var secondId = TestEchoSummonerItem.getOrCreateSummonerId(second);
        var relic = new ItemStack(BuiltInRegistries.ITEM.getValue(EchoWarrior.id("roman_legionary_relic")));
        long now = level.getGameTime();
        try {
            TunerConfig.withTestValues(TunerSchema.withFuels(Map.of("capacity", 90000d, "summonCost", 0d,
                    "healCost", 0d, "healAmount", 1.5, "healPeriod", 0.5, "maxSame", 1d, "death", 2d, "respawn", 86400d),
                    Map.of("minecraft:rotten_flesh", 11, "minecraft:soul_soil", 73, "minecraft:soul_sand", 64,
                            "minecraft:iron_sword", 37, "minecraft:paper", 17)), () -> {
                SummonerFuel.setAmount(first, 88000);
                check(SummonerFuel.amount(first) == 88000 && SummonerFuel.summonCost(100) == 0
                        && SummonerFuel.value(new ItemStack(Items.ROTTEN_FLESH)) == 11
                        && SummonerFuel.value(new ItemStack(Items.SOUL_SOIL)) == 73
                        && SummonerFuel.value(new ItemStack(Items.SOUL_SAND)) == 64, "custom fuel and zero-cost summon");
                testFuelTable(level, owner, bindings);
                EchoRelicProgress.addExperience(relic, 39);
                TestEchoSummonerItem.setRelicStack(first, relic);
                TestEchoSummonerItem.setRelicStack(second, relic.copy());
                hero.bindTo(owner, id);
                hero.setBindingGeneration(EchoBindingSystem.activate(level, first, owner, hero));
                var candidate = EchoBindingSystem.registerOrSynchronize(level, second);
                check(!EchoBindingSystem.canAddControllerEcho(server, one, secondId)
                        && EchoBindingSystem.canAddControllerEcho(server, one, id), "same-species cap excludes its own binding");
                TestEchoSummonerItem.setRelicStack(candidate.summonerState(),
                        new ItemStack(BuiltInRegistries.ITEM.getValue(EchoWarrior.id("aztec_warrior_relic"))));
                check(EchoBindingSystem.canAddControllerEcho(server, one, secondId), "different heroes remain available");
                TunerConfig.withTestValues(Map.of("maxLivingEchoesPerController", 1d), () -> {
                    check(!EchoBindingSystem.canAddControllerEcho(server, one, secondId)
                            && EchoBindingSystem.isActive(level, id), "total limit keeps the current hero");
                    var spare = first.copy();
                    check(SummonerFuel.consume(spare, 100) && SummonerFuel.amount(spare) == 87900, "preserve over-capacity fuel");
                });
                hero.tickCount = 200;
                hero.setHealth(hero.getMaxHealth() - 2);
                check(!EchoCombatState.readyToHeal(hero, now, now - 9) && EchoCombatState.readyToHeal(hero, now, now - 10),
                        "half-second healing interval");
                check(EchoBindingSystem.tryNaturalHealing(level, id, hero, relic)
                        && close(hero.getHealth(), hero.getMaxHealth() - 0.5)
                        && SummonerFuel.amount(EchoBindingSystem.authoritativeSummoner(level, id)) == 88000,
                        "configurable recovery and free healing");
                EchoBindingSystem.onLivingDeath(hero);
                EchoBindingSystem.onLivingDeath(hero);
                var after = EchoBindingSystem.relic(level, id).copy();
                check(EchoRelicProgress.level(after) == 2 && EchoRelicProgress.experience(after) == 0,
                        "death penalty applied once per binding generation");
                check(EchoBindingSystem.respawnWait(after, now) == 86400
                        && EchoBindingSystem.respawnWait(after, now + 1727999) == 1
                        && EchoBindingSystem.respawnWait(after, now + 1728000) == 0, "relic cooldown survives copying and expires exactly");
                check(TestEchoSummonerItem.summonFromMenu(owner, first) == TestEchoSummonerItem.SummonResult.COOLDOWN,
                        "authoritative relic cooldown precedes spawning");
                EchoRelicProgress.applyDeathPenalty(after, 2);
                EchoRelicProgress.applyDeathPenalty(after, 2);
                check(EchoRelicProgress.level(after) == 1, "death has a level-one floor");
            });
            testReplacedSummonCredit(level, owner, fixtures, second);
        } finally {
            bindings.remove(id);
            bindings.remove(secondId);
            data.setDirty();
        }
        EchoWarrior.LOGGER.info("TUNER RULES SELFTEST PASSED pvp=3 cooldown=86400 same=1 healing=0.5s fuel=88000");
    }

    /** Level up away from the WAIT anchor, then replace the relic before a delayed kill resolves. */
    private static void testReplacedSummonCredit(ServerLevel level, ServerPlayer owner,
            List<LivingEntity> fixtures, ItemStack summoner) {
        var hero = (JapaneseSamuraiEchoEntity)create(level, "echo_warrior:japanese_samurai_echo", fixtures);
        var relic = new ItemStack(BuiltInRegistries.ITEM.getValue(EchoWarrior.id("japanese_samurai_relic")));
        EchoRelicState.setActivityMode(relic, EchoRelicState.ActivityMode.WAIT);
        hero.setPos(8, 252, 8);
        level.getChunkAt(hero.blockPosition());
        UUID id = TestEchoSummonerItem.getOrCreateSummonerId(summoner);
        TestEchoSummonerItem.setRelicStack(summoner, relic);
        EchoBindingSystem.commitPhysicalStack(level, summoner);
        hero.bindTo(owner, id);
        hero.setBindingGeneration(EchoBindingSystem.activate(level, summoner, owner, hero));
        hero.applyRelicState(relic, true);
        check(level.addFreshEntity(hero), "load waiting samurai");
        hero.setHealth(8);
        float maximum = hero.getMaxHealth();
        var victim = create(level, "minecraft:husk", fixtures);
        victim.setPos(12, 252, 8);
        hero.setPos(11, 252, 8);
        hero.setTarget(victim);
        var hit = level.damageSources().mobAttack(hero);
        EchoExperienceSystem.afterDeath(create(level, "minecraft:husk", fixtures), hit, 17);
        check(EchoRelicProgress.level(EchoBindingSystem.relic(level, id)) == 2
                && hero.getMaxHealth() > maximum && close(hero.getHealth(), 8 + hero.getMaxHealth() - maximum),
                "level-up grants only the extra base health");
        check(hero.getTarget() == victim && saveEntity(level, hero).getDoubleOr("ActivityAnchorX", 0) == 8,
                "level-up keeps the combat target and original wait anchor");
        check(victim.hurtServer(level, hit, 2), "the outgoing hero really hit the victim before replacement");
        check(EchoBindingSystem.dismiss(level.getServer(), id, "credit_test"), "dismiss the old generation");
        var next = (RomanLegionaryEchoEntity)create(level, "echo_warrior:roman_legionary_echo", fixtures);
        var fresh = new ItemStack(BuiltInRegistries.ITEM.getValue(EchoWarrior.id("roman_legionary_relic")));
        next.setPos(8, 252, 8);
        var bag = EchoGear.contents(summoner);
        bag.setItem(0, new ItemStack(com.yuriscat.echowarrior.ModItems.VICTORS_LAUREL_ACCESSORY));
        bag.setItem(SummonerMenu.RELIC_SLOT, fresh);
        summoner.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(bag.getItems()));
        EchoBindingSystem.commitPhysicalStack(level, summoner);
        next.bindTo(owner, id);
        next.setBindingGeneration(EchoBindingSystem.activate(level, summoner, owner, next));
        next.applyRelicState(fresh, false);
        check(level.addFreshEntity(next), "load replacement with victory laurel");
        next.setHealth(10);
        EchoExperienceSystem.afterDeath(victim, level.damageSources().fall(), 5);
        EchoExperienceSystem.afterDeath(create(level, "minecraft:husk", fixtures), hit, 5);
        check(next.getHealth() == 10 && EchoRelicProgress.experience(EchoBindingSystem.relic(level, id)) == 0,
                "stale direct and environmental kills cannot pay the replacement or trigger its laurel");
        EchoExperienceSystem.afterDeath(create(level, "minecraft:husk", fixtures), level.damageSources().mobAttack(next), 5);
        check(next.getHealth() > 10 && EchoRelicProgress.experience(EchoBindingSystem.relic(level, id)) == 5,
                "the current generation still earns XP and victory healing");
        testEchoWearAndMending(level, fixtures, next, id);
        EchoWarrior.LOGGER.info("TUNER CREDIT SELFTEST PASSED wait=preserved health=delta stale=direct-environment laurel=isolated");
    }

    private static void testEchoWearAndMending(ServerLevel level, List<LivingEntity> fixtures,
            RomanLegionaryEchoEntity next, UUID id) {
        java.util.function.IntFunction<ItemStack> gear = slot -> EchoGear.contents(EchoBindingSystem.authoritativeSummoner(level, id)).getItem(slot);
        var sword = new ItemStack(Items.DIAMOND_SWORD);
        var chest = new ItemStack(Items.DIAMOND_CHESTPLATE);
        var mending = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.MENDING);
        sword.enchant(mending, 1);
        chest.enchant(mending, 1);
        sword.setDamageValue(3);
        chest.setDamageValue(5);
        check(EchoBindingSystem.spendGear(level, next, 12, ItemStack.EMPTY, sword)
                && EchoBindingSystem.spendGear(level, next, 9, ItemStack.EMPTY, chest), "equip damaged Mending items");
        next.refreshGear();
        java.util.function.IntConsumer award = amount -> EchoExperienceSystem.afterDeath(
                create(level, "minecraft:husk", fixtures), level.damageSources().mobAttack(next), amount);
        award.accept(5);
        // 3 / 2 + 5 / 2 costs 3 XP, whichever item is repaired first.
        check(gear.apply(9).getDamageValue() == 0 && gear.apply(12).getDamageValue() == 0
                && EchoRelicProgress.experience(EchoBindingSystem.relic(level, id)) == 7,
                "split Mending across real items, round each cost down and credit only the remainder");
        Runnable hit = () -> {
            next.beginStrike();
            check(next.strike(level, create(level, "minecraft:husk", fixtures), level.damageSources().mobAttack(next), 2),
                    "weapon durability fixture hit");
            next.hurtArmor(level.damageSources().generic(), 8);
        };
        TunerConfig.withTestValues(Map.of("weaponWear", 0d, "armorWear", 0d), hit);
        check(gear.apply(12).getDamageValue() == 0 && gear.apply(9).getDamageValue() == 0, "zero wear");
        TunerConfig.withTestValues(Map.of("weaponWear", 200d, "armorWear", 50d), hit);
        check(gear.apply(12).getDamageValue() == 2 && gear.apply(9).getDamageValue() == 1,
                "weapon and armor wear scale independently");
        var protectedSword = gear.apply(12).copy();
        var protectedChest = gear.apply(9).copy();
        var unbreaking = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.UNBREAKING);
        protectedSword.enchant(unbreaking, 3);
        protectedChest.enchant(unbreaking, 3);
        check(EchoBindingSystem.spendGear(level, next, 12, gear.apply(12), protectedSword)
                && EchoBindingSystem.spendGear(level, next, 9, gear.apply(9), protectedChest), "equip Unbreaking");
        var saved = EchoGearConfig.get();
        try {
            EchoGearConfig.applyLocal(new EchoGearConfig.Settings(Map.of("equipmentEnchantments", 0d)));
            next.refreshGear();
            check(!next.getMainHandItem().isEnchanted(), "disabled enchantments are absent on the working weapon");
            TunerConfig.withTestValues(Map.of("equipmentEnchantments", 0d, "weaponWear", 200d, "armorWear", 50d), () -> {
                hit.run();
                award.accept(2);
            });
            check(gear.apply(12).getDamageValue() == 4 && gear.apply(9).getDamageValue() == 2
                    && gear.apply(12).isEnchanted() && gear.apply(9).isEnchanted()
                    && EchoRelicProgress.experience(EchoBindingSystem.relic(level, id)) == 9,
                    "disable Unbreaking and Mending together, keep original enchants and wear settings");
        } finally {
            EchoGearConfig.applyLocal(saved);
            next.refreshGear();
        }
        check(next.getMainHandItem().isEnchanted(), "enchantments return when re-enabled");
        award.accept(1);
        check(gear.apply(12).getDamageValue() + gear.apply(9).getDamageValue() == 4
                && EchoRelicProgress.experience(EchoBindingSystem.relic(level, id)) == 9,
                "one XP repairs two durability before leveling");
        var maxed = EchoBindingSystem.relic(level, id);
        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                maxed, tag -> tag.putInt("EchoWarriorLevel", EchoRelicProgress.maxLevel()));
        EchoBindingSystem.persistRelic(level, id, maxed);
        check(EchoRelicProgress.level(maxed) == EchoRelicProgress.maxLevel(), "Mending at level cap fixture");
        award.accept(5);
        check(gear.apply(12).getDamageValue() == 0 && gear.apply(9).getDamageValue() == 0, "Mending at level cap");
        // Compare two equal, large costs on the same real piece. Avoid relying on a specific RNG sequence.
        TunerConfig.withTestValues(Map.of("armorWear", 100d), () -> next.hurtArmor(level.damageSources().generic(), 800));
        int protectedWear = gear.apply(9).getDamageValue();
        check(protectedWear > 0 && protectedWear < 200, "vanilla Unbreaking reduces armor wear");
        try {
            EchoGearConfig.applyLocal(new EchoGearConfig.Settings(Map.of("equipmentEnchantments", 0d)));
            next.refreshGear();
            TunerConfig.withTestValues(Map.of("armorWear", 100d, "equipmentEnchantments", 0d),
                    () -> next.hurtArmor(level.damageSources().generic(), 800));
            check(gear.apply(9).getDamageValue() == protectedWear + 200, "disabled Unbreaking costs full armor wear");
        } finally {
            EchoGearConfig.applyLocal(saved);
            next.refreshGear();
        }
        EchoWarrior.LOGGER.info("ECHO WEAR SELFTEST PASSED zero=true independent=true enchantments=toggle mending=split-cap");
    }

    private static void testLiveLegionArmor(ServerLevel level, List<LivingEntity> fixtures) throws ReflectiveOperationException {
        var roman = (RomanLegionaryEchoEntity)create(level, "echo_warrior:roman_legionary_echo", fixtures);
        ItemStack relic = new ItemStack(BuiltInRegistries.ITEM.getValue(EchoWarrior.id("roman_legionary_relic")));
        EchoRelicProgress.addExperience(relic, 11385);
        var until = RomanLegionaryEchoEntity.class.getDeclaredField("legionEnduresUntil");
        until.setAccessible(true);
        until.setLong(roman, level.getGameTime() + 100);
        roman.applyRelicState(relic, false);
        check(close(roman.getAttributeValue(Attributes.ARMOR), 30), "active level-100 Legion armor");
        EchoRelicProgress.addExperience(relic, 215);
        roman.applyRelicState(relic, false);
        check(close(roman.getAttributeValue(Attributes.ARMOR), 30.1), "level-up refreshes active armor above vanilla cap");
    }

    private static void testCurse(ServerLevel level, List<LivingEntity> fixtures) throws ReflectiveOperationException {
        var aztec = (AztecWarriorEchoEntity)create(level, "echo_warrior:aztec_warrior_echo", fixtures);
        LivingEntity target = create(level, "minecraft:zombie", fixtures);
        aztec.addEffect(new MobEffectInstance(MobEffects.SPEED, 100));
        aztec.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100));
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1));
        target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100));
        target.setRemainingFireTicks(100);
        target.setTicksFrozen(100);
        EchoCombatState.of(target).restrictReach(level.getGameTime());
        check(aztec.curseEffectCount(target) == 4, "types counted once; fire, freeze and hidden reach excluded");
        target.getAttribute(Attributes.ARMOR).setBaseValue(30);
        target.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 100));
        ItemStack relic = new ItemStack(BuiltInRegistries.ITEM.getValue(EchoWarrior.id("aztec_warrior_relic")));
        EchoRelicProgress.addExperience(relic, 11385);
        check(EchoRelicProgress.level(relic) == 100, "curse fixture level");
        var method = AztecWarriorEchoEntity.class.getDeclaredMethod("applyOffensiveCurse", ServerLevel.class, LivingEntity.class, ItemStack.class);
        method.setAccessible(true);
        target.setDeltaMovement(0.03, 0, -0.02);
        Vec3 beforeMotion = target.getDeltaMovement();
        float before = target.getHealth();
        method.invoke(aztec, level, target, relic);
        check(close(before - target.getHealth(), 6.4), "flat 8 magic bypasses armor, retains resistance");
        check(target.getDeltaMovement().equals(beforeMotion), "curse creates no extra knockback");
        LivingEntity witch = create(level, "minecraft:witch", fixtures);
        witch.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100));
        witch.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100));
        before = witch.getHealth();
        method.invoke(aztec, level, witch, relic);
        check(close(before - witch.getHealth(), 1.2), "curse respects the witch's native magic resistance");
    }

    private static void testReach(ServerLevel level, LivingEntity zombie, LivingEntity target) {
        zombie.setPos(0, 100, 0);
        target.setPos(1.1, 100, 0);
        Mob mob = (Mob)zombie;
        check(mob.isWithinMeleeAttackRange(target), "range fixture initially reachable");
        EchoCombatState.of(zombie).restrictReach(level.getGameTime());
        check(!mob.isWithinMeleeAttackRange(target), "80% external reach reduction");
        check(!EchoMeleeReach.allowsDamage(target, level.damageSources().mobAttack(mob)), "delayed hit guarded");
        target.setPos(0.5, 100, 0);
        check(mob.isWithinMeleeAttackRange(target), "body contact still permits melee");
        check(EchoMeleeReach.allowsDamage(target, level.damageSources().mobAttack(mob)), "contact is not invulnerability");
        check(!EchoCombatState.of(zombie).reachRestricted(level.getGameTime() + 40), "hidden effect expires at two seconds");
    }

    private static void testArrows(ServerLevel level, List<LivingEntity> fixtures, LivingEntity villager)
            throws ReflectiveOperationException {
        var archer = (EgyptianArcherEchoEntity)create(level, "echo_warrior:egyptian_archer_echo", fixtures);
        var type = BuiltInRegistries.ENTITY_TYPE.getValue(EchoWarrior.id("egyptian_archer_arrow"));
        var launchLevel = EgyptianArcherArrowEntity.class.getDeclaredField("launchLevel");
        launchLevel.setAccessible(true);
        for (int value : new int[]{100, 150}) {
            var arrow = (EgyptianArcherArrowEntity)type.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            try {
                arrow.configure(archer, EchoRelicState.EgyptianArrowMode.CONE, 10, false);
                launchLevel.setInt(arrow, value);
                archer.discard(); // Older Projectile.setOwner(null) does not clear its cached owner.
                check(arrow.getOwner() == null, "source removal fixture really resolves no projectile owner");
                float friendlyHealth = villager.getHealth();
                arrow.onHitEntity(new net.minecraft.world.phys.EntityHitResult(villager));
                check(villager.getHealth() == friendlyHealth, "in-flight ownerless arrow preserves Protect");
                LivingEntity target = create(level, "minecraft:zombie", fixtures);
                target.getAttribute(Attributes.ARMOR).setBaseValue(20);
                float before = target.getHealth();
                arrow.onHitEntity(new net.minecraft.world.phys.EntityHitResult(target));
                check(close(before - target.getHealth(), value == 100 ? 9.76 : 11),
                        "real cone armor and overflow at level " + value + " actual=" + (before - target.getHealth()));
            } finally { arrow.discard(); }
        }
        var arrow = (EgyptianArcherArrowEntity)type.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        try {
            arrow.configure(archer, EchoRelicState.EgyptianArrowMode.LEAF, 10, false);
            archer.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(100);
            archer.discard();
            check(arrow.getOwner() == null, "leaf source removal fixture");
            LivingEntity target = create(level, "minecraft:zombie", fixtures);
            arrow.onHitEntity(new net.minecraft.world.phys.EntityHitResult(target));
            check(EchoCombatState.of(target).strongest(false, level.getGameTime()).damage() == 2,
                    "leaf uses launch attack, including after source unloading");
        } finally { arrow.discard(); }
    }

    private static CompoundTag saveEntity(ServerLevel level, net.minecraft.world.entity.Entity entity) {
        var output = net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess());
        entity.saveWithoutId(output);
        return output.buildResult();
    }
    private static void loadEntity(ServerLevel level, net.minecraft.world.entity.Entity entity, CompoundTag tag) {
        entity.load(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), tag));
    }

    private static LivingEntity create(ServerLevel level, String id, List<LivingEntity> fixtures) {
        var type = BuiltInRegistries.ENTITY_TYPE.getValue(net.minecraft.resources.Identifier.parse(id));
        var entity = (LivingEntity)type.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        check(entity != null, "registered factory " + id);
        entity.setPos(0, 100, 0);
        fixtures.add(entity);
        return entity;
    }
    private static boolean close(double a, double b) { return Math.abs(a - b) < 0.001; }
    private static void check(boolean condition, String message) {
        if (!condition) throw new IllegalStateException("Skill update: " + message);
    }
}
