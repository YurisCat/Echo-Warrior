package com.yuriscat.echowarrior.compat.entity;

import com.yuriscat.echowarrior.item.DiscountedTradeSelfTest;
import com.yuriscat.echowarrior.ai.EchoMeleeSectorSelfTest;
import com.yuriscat.echowarrior.compat.item.EchoAccessorySystem1211;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.inventory.MerchantMenu;
import com.yuriscat.echowarrior.compat.item.DiscountedMerchant1211;
import com.yuriscat.echowarrior.compat.item.EchoSummonerItem1211;
import com.yuriscat.echowarrior.compat.network.CreativeSummonerInsertionPayload1211;
import com.yuriscat.echowarrior.compat.progress.EchoExperienceSystem1211;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.level.GameRules;

import com.yuriscat.echowarrior.config.TunerConfig;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.enchantment.Enchantments;
import com.yuriscat.echowarrior.item.EchoGearConfig;
import com.yuriscat.echowarrior.config.TunerSchema;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSystem1211;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSavedData1211;
import com.yuriscat.echowarrior.compat.item.SummonerFuel1211;
import com.yuriscat.echowarrior.compat.ModContent1211;
import java.util.Map;
import net.minecraft.world.item.Items;

import com.yuriscat.echowarrior.ai.EchoGoalFixture;
import com.yuriscat.echowarrior.ai.EchoMeleeGoal;
import com.yuriscat.echowarrior.compat.EchoWarrior1211;
import com.yuriscat.echowarrior.compat.ModDamageTypes1211;
import com.yuriscat.echowarrior.compat.ModEffects1211;
import com.yuriscat.echowarrior.compat.item.EchoRelicProgress1211;
import com.yuriscat.echowarrior.compat.item.EchoRelicState1211;
import com.yuriscat.echowarrior.compat.item.EchoSkillScaling1211;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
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
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import com.yuriscat.echowarrior.compat.ModParticles1211;
import java.util.HashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;


/** Registered entities, real attribute/effect/damage Mixins, save payloads and range predicates. */
public final class SkillUpdateSelfTest1211 {
    private SkillUpdateSelfTest1211() { }

    private static void testDiscountedTrade(ServerLevel level, ServerPlayer player, Merchant villager) {
        var original = new MerchantOffer(new ItemCost(Items.EMERALD, 10), new ItemStack(Items.DIAMOND), 8, 1, 0.0F);
        var offers = villager.getOffers();
        offers.clear();
        offers.add(original);
        var oldConnection = player.connection;
        player.connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND),
                player, CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
            @Override public void send(Packet<?> packet) { }
        };
        villager.setTradingPlayer(player);
        try {
            var session = new DiscountedMerchant1211(villager);
            var menu = new MerchantMenu(43, player.getInventory(), session);
            int before = player.getInventory().countItem(Items.DIAMOND);
            menu.getSlot(0).set(new ItemStack(Items.EMERALD, 24));
            menu.clicked(2, 0, ClickType.QUICK_MOVE, player);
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
                    DiscountedMerchant1211::new, trade -> trade.clicked(2, 0, ClickType.QUICK_MOVE, player));
        } finally {
            villager.setTradingPlayer(null);
            player.getInventory().clearContent();
            player.connection = oldConnection;
        }
    }

    public static void run(ServerLevel level) {
        List<LivingEntity> fixtures = new ArrayList<>();
        try {
            long now = level.getGameTime();
            var owner = new ServerPlayer(level.getServer(), level,
                    new com.mojang.authlib.GameProfile(UUID.randomUUID(), "SkillUpdateTest"),
                    net.minecraft.server.level.ClientInformation.createDefault());
            LivingEntity villager = create(level, "minecraft:villager", fixtures);
            testDiscountedTrade(level, owner, (Merchant)villager);
            LivingEntity golem = create(level, "minecraft:iron_golem", fixtures);
            LivingEntity cow = create(level, "minecraft:cow", fixtures);
            LivingEntity wolf = create(level, "minecraft:wolf", fixtures);
            ((TamableAnimal)wolf).tame(owner);
            LivingEntity horse = create(level, "minecraft:horse", fixtures);
            ((net.minecraft.world.entity.animal.horse.AbstractHorse)horse).setTamed(true);
            LivingEntity zombie = create(level, "minecraft:zombie", fixtures);
            LivingEntity warden = create(level, "minecraft:warden", fixtures);
            var guandao = (Mob)create(level, "echo_warrior:guandao_warrior_echo", fixtures);
            EchoMeleeSectorSelfTest.checkCombo(level, guandao, warden, () -> warden.invulnerableTime = 0);
            var reflectionBindings = EchoBindingSavedData1211.get(level.getServer());
            var mirrorId = UUID.randomUUID();
            reflectionBindings.getOrCreate(mirrorId).setAccessories(List.of(new ItemStack(ModContent1211.SPIKED_ARMOR_ACCESSORY)));
            try {
                var defender = (EchoWarriorEntity1211)guandao;
                defender.bindTo(owner, mirrorId);
                LivingEntity enemy = create(level, "minecraft:husk", fixtures);
                EchoMeleeSectorSelfTest.checkReflection(level, guandao, owner, wolf, enemy,
                        (source, previous) -> EchoAccessorySystem1211.reflectMeleeDamage(defender, level, source, previous),
                        ModDamageTypes1211.source(level, net.minecraft.world.damagesource.DamageTypes.ARROW, enemy),
                        ModDamageTypes1211.source(level, net.minecraft.world.damagesource.DamageTypes.EXPLOSION, enemy),
                        ModDamageTypes1211.source(level, ModDamageTypes1211.SPIKED_ARMOR_REFLECTION, enemy));
            } finally {
                reflectionBindings.remove(mirrorId);
            }
            EchoMeleeSectorSelfTest.checkApproach((Mob)create(level, "echo_warrior:aztec_warrior_echo", fixtures),
                    create(level, "minecraft:husk", fixtures), create(level, "minecraft:husk", fixtures), true);
            check(EchoAssistPolicy1211.isProtected(wolf) && EchoAssistPolicy1211.isProtected(horse), "offline-owned pet and tamed mount");
            check(!EchoAssistPolicy1211.isProtected(cow), "farm animal remains a valid target");
            check(!EchoAssistPolicy1211.allowsStoredTarget(level, wolf, null, owner.getUUID(), 2),
                    "unloaded source still cannot hurt its owner's pet in All");
            check(!EchoAssistPolicy1211.allowsStoredTarget(level, villager, null, null, 1)
                    && EchoAssistPolicy1211.allowsStoredTarget(level, villager, null, null, 2),
                    "unloaded source still respects Assist mode");

            EchoBrainMigrationSelfTest.checkFormats();
            for (String hero : new String[]{"roman_legionary", "aztec_warrior", "egyptian_archer", "guandao_warrior", "japanese_samurai", "viking_berserker"}) {
                EchoWarriorEntity1211 echo = (EchoWarriorEntity1211)create(level, "echo_warrior:" + hero + "_echo", fixtures);
                EchoBrainMigrationSelfTest.checkLoad(echo.livingEntity());
                ItemStack relic = new ItemStack(BuiltInRegistries.ITEM.get(EchoWarrior1211.id(hero + "_relic")));
                check(EchoRelicState1211.assistMode(relic) == EchoRelicState1211.AssistMode.SAFE, "old relic defaults to Protect");
                echo.bindTo(owner, UUID.randomUUID());
                echo.applyRelicState(relic, false);
                Mob mob = (Mob)echo.livingEntity();
                check(!EchoAccessorySystem1211.canReflectTo(echo, level.damageSources().playerAttack(owner), owner)
                        && !EchoAccessorySystem1211.canReflectTo(echo, level.damageSources().thorns(zombie), zombie)
                        && !EchoAccessorySystem1211.canReflectTo(echo, level.damageSources().mobAttack(mob), mob)
                        && EchoAccessorySystem1211.canReflectTo(echo, level.damageSources().mobAttack(zombie), zombie),
                        hero + " reflection blocks owner, thorns and self but allows a hostile melee attacker");
                for (EchoRelicState1211.AssistMode mode : EchoRelicState1211.AssistMode.values()) {
                    EchoRelicState1211.setAssistMode(relic, mode);
                    check(EchoRelicState1211.assistMode(relic.copy()) == mode, "relic copy retains Assist");
                    echo.applyRelicState(relic, false);
                    check(echo.assistMode() == mode && EchoAssistPolicy1211.followsOwner(echo) == (mode != EchoRelicState1211.AssistMode.OFF),
                            hero + " owner-follow switch");
                    for (LivingEntity protectedTarget : List.of(villager, golem, wolf, horse)) {
                        check(EchoAssistPolicy1211.allowsTarget(echo, protectedTarget) == (mode == EchoRelicState1211.AssistMode.ALL),
                                hero + " protected list in " + mode);
                        if (mode != EchoRelicState1211.AssistMode.ALL) {
                            check(!mob.canAttack(protectedTarget), "target acquisition guard");
                            float before = protectedTarget.getHealth();
                            protectedTarget.invulnerableTime = 0;
                            protectedTarget.hurt(ModDamageTypes1211.source(level,
                                    ModDamageTypes1211.SPIKED_ARMOR_REFLECTION, mob, owner), 3);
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
            testProtection(level, fixtures);
            testViking(level, owner, fixtures);
            testFormation(level, fixtures);
            testGuandaoReach(level, fixtures);
            testGuandaoTooltipSnapshot(level, fixtures);
            testLiveLegionArmor(level, fixtures);
            testLegionPlayerRelease(level, owner, fixtures);
            testTunerRules(level, owner, fixtures);
            testSameOwnerShieldStart(level, fixtures);
            // Existing wear assertions expect a guaranteed point for every eligible hit.
            TunerConfig.withTestValues(Map.of("weaponWear", 100d, "armorWear", 100d), () -> {
                try {
                    GearCombatSelfTest1211.run(level, owner, fixtures);
                } catch (ReflectiveOperationException failure) {
                    throw new IllegalStateException("Gear reflection fixture failed", failure);
                }
            });
            testFriendlyCombatMemory(level, owner, fixtures);
            if (Boolean.getBoolean("echoWarrior.ftbTeamFixture")) testFtbTeamCombat(level, fixtures);
            testCurse(level, fixtures);
            testReach(level, zombie, cow);
            testArrows(level, fixtures, villager);
            EchoCombatState1211.of(zombie).apply(true, new EchoCombatState1211.Bleed(UUID.randomUUID(), null, null, 7, now + 120, 1), now);
            LivingEntity restored = create(level, "minecraft:zombie", fixtures);
            loadEntity(level, restored, saveEntity(level, zombie));
            check(EchoCombatState1211.of(restored).strongest(true, now).damage() == 7
                    && EchoCombatState1211.of(restored).reachRestricted(now), "real entity NBT retains bleed and hidden timer");
            check(close(EchoSkillScaling1211.legionArmor(100), 22) && close(EchoSkillScaling1211.legionArmor(200), 32), "armor growth beyond 100");
            check(close(EchoSkillScaling1211.legionRelease(100), 2), "200% accumulated release at level 100");
            check(close(EchoSkillScaling1211.remainingArmor(EchoSkillScaling1211.conePenetration(150)), 0)
                    && close(EchoSkillScaling1211.penetrationDamage(EchoSkillScaling1211.conePenetration(150)), 1.1), "overflow penetration");
            check(EchoSkillScaling1211.conePierceChance(200) > 1, "pierce chance has no artificial cap");
            EchoWarrior1211.LOGGER.info("SKILL UPDATE SELFTEST PASSED heroes=6 assist=3 sources=independent curse=flat reach=contact armor=uncapped tooltip=attributes-only");
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Skill update reflection fixture failed: " + failure + "; cause=" + failure.getCause(), failure);
        } finally {
            for (LivingEntity fixture : fixtures) fixture.discard();
        }
    }

    private static void testProtection(ServerLevel level, List<LivingEntity> fixtures) {
        var attacker = create(level, "minecraft:skeleton", fixtures);
        var guandao = create(level, "echo_warrior:guandao_warrior_echo", fixtures);
        var roman = create(level, "echo_warrior:roman_legionary_echo", fixtures);
        var viking = create(level, "echo_warrior:viking_berserker_echo", fixtures);
        for (var hero : List.of(guandao, roman, viking)) {
            hero.getAttribute(Attributes.ARMOR).setBaseValue(0);
            hero.setYBodyRot(0);
            hero.setHealth(hero.getMaxHealth());
        }
        var arrow = net.minecraft.world.entity.EntityType.ARROW.create(level);
        arrow.setDeltaMovement(0, 0, 1);
        guandao.setHealth(guandao.getMaxHealth() / 2);
        float before = guandao.getHealth();
        guandao.hurt(level.damageSources().arrow(arrow, attacker), 8);
        arrow.discard();
        check(close(before - guandao.getHealth(), 3.4), "arrow + growing valor HP " + (before - guandao.getHealth()));
        attacker.setPos(0, 100, 1);
        before = roman.getHealth();
        roman.hurt(level.damageSources().mobAttack(attacker), 8);
        check(close(before - roman.getHealth(), 4), "front bulwark HP " + (before - roman.getHealth()));
        attacker.setPos(0, 100, -1);
        before = viking.getHealth();
        viking.hurt(level.damageSources().mobAttack(attacker), 8);
        check(close(before - viking.getHealth(), 6), "rear protection HP " + (before - viking.getHealth()));
        attacker.addEffect(new MobEffectInstance(ModEffects1211.SHIELDS_RAISED, 100));
        before = attacker.getHealth();
        attacker.hurt(level.damageSources().generic(), 4);
        check(close(before - attacker.getHealth(), 3.4), "formation ally HP " + (before - attacker.getHealth()));
        EchoWarrior1211.LOGGER.info("ECHO PROTECTION SELFTEST PASSED arrow=3.4 front=4 rear=6 ally=3.4");
    }

    private static void testViking(ServerLevel level, ServerPlayer owner, List<LivingEntity> fixtures) throws ReflectiveOperationException {
        var echo = (VikingBerserkerEchoEntity1211)create(level, "echo_warrior:viking_berserker_echo", fixtures);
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
            cow.invulnerableTime = 0;
            before = cow.getHealth();
            echo.strike(level, cow);
            check(close(before - cow.getHealth(), 7), "ordinary creature takes normal Viking damage");
            if (i == 3) check(echo.rage() == 50 && close(echo.attackSpeedMultiplier(), 1.5), "half rage attack speed");
        }
        check(echo.rage() == 100 && echo.enraged() && close(echo.attackSpeedMultiplier(), 2), "ten hits enter rage at double speed");
        long now = level.getGameTime();
        check(!echo.hurt(level.damageSources().mobAttack(raider), 9), "blessing protects immediately on activation");
        echo.setHealth(10);
        echo.tickRage(now + 20);
        check(echo.rage() == 95 && Math.abs(echo.getHealth() - 10.32F) < 0.001, "rage regeneration uses max HP");
        cow.invulnerableTime = 0;
        echo.strike(level, cow);
        check(echo.rage() == 100 && echo.enraged(), "combat refills active rage");
        var snapshot = new CompoundTag();
        echo.writeMigrationState(snapshot);
        var restored = (VikingBerserkerEchoEntity1211)create(level, "echo_warrior:viking_berserker_echo", fixtures);
        restored.readMigrationState(snapshot);
        check(restored.enraged() && restored.rage() == 100, "bound reconstruction retains rage");
        check(!restored.hurt(level.damageSources().generic(), 4), "reconstruction retains remaining blessing immunity");
        var attack = level.damageSources().mobAttack(raider);
        echo.setYBodyRot(0);
        raider.setPos(0, 160, -1);
        check(close(echo.applySkillProtection(attack, 8), 4), "rage rear melee protection");
        for (int i = 2; i <= 21; i++) echo.tickRage(now + 20L * i);
        check(!echo.enraged() && echo.rage() == 0 && echo.attackSpeedMultiplier() == 1, "twenty seconds exhaust full rage and stacks");
        check(close(echo.applySkillProtection(attack, 8), 6), "normal rear melee protection");
        raider.setPos(0, 160, 1);
        check(close(echo.applySkillProtection(attack, 8), 8), "front damage never protected");
        var arrow = net.minecraft.world.entity.EntityType.ARROW.create(level);
        arrow.setDeltaMovement(0, 0, 1);
        check(close(echo.applySkillProtection(level.damageSources().arrow(arrow, raider), 8), 4), "incoming rear arrow uses travel direction");
        VikingControl1211.apply(raider, true, EchoSkillScaling1211.vikingArmorBreak(7));
        check(raider.getEffect(ModEffects1211.HOOK_STUN).getDuration() == 20 && raider.getEffect(ModEffects1211.HOOK_ARMOR_BREAK).getAmplifier() == 3,
                "hook stun and attack-scaled armor break");
        check(close(EchoSkillScaling1211.vikingLeapDamage(14), 17.5), "attack-scaled leap");
        check(close(EchoSkillScaling1211.vikingPlunderChance(7, false), 0.05)
                        && close(EchoSkillScaling1211.vikingPlunderChance(7, true), 0.00625)
                        && close(EchoSkillScaling1211.vikingPlunderChance(14, false), 0.06)
                        && close(EchoSkillScaling1211.vikingPlunderChance(14, true), 0.0075),
                "first and repeat plunder rolls both scale at half their former rates");

        for (String id : new String[]{"sheep", "evoker", "ravager"}) {
            var mob = create(level, "minecraft:" + id, fixtures);
            var original = level.getServer().reloadableRegistries().getLootTable(mob.getLootTable());
            var table = VikingPlunder1211.buildTable(level, original);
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
        EchoCombatState1211.of(untouched).recordPlunder(first);
        var reloaded = create(level, "minecraft:cow", fixtures);
        loadEntity(level, reloaded, saveEntity(level, untouched));
        var history = EchoCombatState1211.of(reloaded);
        check(history.plunderedBy(second, true) && !history.plunderedBy(second, false) && history.plunderedBy(first, false),
                "shared and individual plunder history survives entity save");
        check(!EchoCombatState1211.of(create(level, "minecraft:cow", fixtures)).plunderedBy(first, true), "another victim starts fresh");
        var boss = create(level, "minecraft:wither", fixtures);
        check(!VikingPlunder1211.eligibleTarget(boss, false) && VikingPlunder1211.eligibleTarget(boss, true)
                && VikingPlunder1211.eligibleTarget(cow, false) && !VikingPlunder1211.eligibleTarget(owner, true), "boss toggle and player exclusion");
        EchoWarrior1211.LOGGER.info("VIKING COMBAT SELFTEST PASSED sweep=35% rage-cap=30 speed=1-2.5 siphon=per-victim haste=per-swing blessing=20/8 plunder=shared-personal-boss hook-impact=75% rage-particles=1,1 cast-facing=tracked hook-range=4/5.5 hook-refund=10/20 axe-reach=75% hook-ledge=2");
    }

    private static void testVikingAxeReach(ServerLevel level, List<LivingEntity> fixtures, long now) throws ReflectiveOperationException {
        var echo = (VikingBerserkerEchoEntity1211)create(level, "echo_warrior:viking_berserker_echo", fixtures);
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
        target.invulnerableTime = 0;
        start.invoke(echo, 4, now + 90, 24, 16, target, 1F);
        float health = target.getHealth();
        echo.strike(level, target);
        check(close(health - target.getHealth(), EchoSkillScaling1211.vikingLeapDamage(7)), "Blood Rush retains its own contact distance");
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
        var tick = VikingBerserkerEchoEntity1211.class.getDeclaredMethod("tickCombat", ServerLevel.class, long.class);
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
                var echo = (VikingBerserkerEchoEntity1211)create(level, "echo_warrior:viking_berserker_echo", fixtures);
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
                check(level.noCollision(mob, mob.getBoundingBox()) && mob.hasEffect(ModEffects1211.HOOK_STUN) == cast,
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
        var echo = (VikingBerserkerEchoEntity1211)create(level, "echo_warrior:viking_berserker_echo", fixtures);
        double baseSpeed = echo.getAttributeValue(Attributes.MOVEMENT_SPEED);
        check(echo.hurt(level.damageSources().generic(), 2), "Blood Rush requires actual damage");
        check(close(echo.getAttributeValue(Attributes.MOVEMENT_SPEED), baseSpeed * 1.8), "Blood Rush starts at +80%");
        var saved = new CompoundTag();
        echo.writeMigrationState(saved);
        var restored = (VikingBerserkerEchoEntity1211)create(level, "echo_warrior:viking_berserker_echo", fixtures);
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
        var halfway = VikingBerserkerEchoEntity1211.SkillStatus.fromSnapshot(saved, now + 50);
        check(halfway.rage() == 0 && !halfway.enraged() && halfway.hookRemaining() == 110 && halfway.rushRemaining() == 50,
                "unloaded Viking skill indicators follow world time");
        check(close(VikingBerserkerEchoEntity1211.SkillStatus.cooldownProgress(2, 70, 50), 0.5)
                        && close(VikingBerserkerEchoEntity1211.SkillStatus.cooldownProgress(1, 80, 0), 0.5)
                        && close(VikingBerserkerEchoEntity1211.SkillStatus.cooldownProgress(4, 60, 50), 1),
                "each cooldown fills only its own skill icon");
    }

    private static void testVikingHookImpact(ServerLevel level, ServerPlayer observer, List<LivingEntity> fixtures, long now) throws ReflectiveOperationException {
        var echo = (VikingBerserkerEchoEntity1211)create(level, "echo_warrior:viking_berserker_echo", fixtures);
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
        observer.connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND), observer,
                CommonListenerCookie.createInitial(observer.getGameProfile(), false)) {
            @Override public void send(Packet<?> packet) {
                if (packet instanceof ClientboundLevelParticlesPacket fx && (fx.getParticle() == ModParticles1211.VIKING_ANGER
                        || fx.getParticle() == ModParticles1211.VIKING_HURT_ANGER))
                    angerBursts.add(fx);
            }
        };
        observer.setPos(echo.position());
        level.players().add(observer);
        try {
            echo.hurt(level.damageSources().generic(), 2);
            echo.hurt(level.damageSources().generic(), 2);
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
                check(echo.distanceTo(enemy) < 2.0 && enemy.hasEffect(ModEffects1211.HOOK_STUN)
                        && enemy.hasEffect(ModEffects1211.HOOK_ARMOR_BREAK), "targets arrive under hook control");
                check(close(enemy.getMaxHealth() - enemy.getHealth(), 5.25), "the pull hits each target immediately after armor break");
            }
            tick.invoke(echo, level, now + 17);
            check(echo.rage() == 21 && angerBursts.size() == 2, "one injury and one three-target attack send two initial marks");
            check(close(second.getZ(), 8.95), "a locked target moving into point-blank range is hit without being pushed away");
            check(!escape.hasEffect(ModEffects1211.HOOK_STUN) && !outsider.hasEffect(ModEffects1211.HOOK_STUN),
                    "grace ends past 5.5 and cannot acquire an unmarked distant bystander");
            check(oldDirection.getX() == 15 && oldDirection.getHealth() == oldDirection.getMaxHealth(), "old hook direction cannot pull");
            check(angerBursts.getFirst().getParticle() == ModParticles1211.VIKING_HURT_ANGER
                    && angerBursts.get(1).getParticle() == ModParticles1211.VIKING_ANGER,
                    "injury and outgoing damage preserve separate lifetime profiles");
            long burstTime = level.getGameTime();
            echo.tickRageMarks(level, burstTime);
            check(angerBursts.size() == 2, "secondary marks wait at least one tick");
            echo.tickRageMarks(level, burstTime + 1);
            check(angerBursts.size() == 4, "each rage event adds exactly one mark on the next tick");
            echo.tickRageMarks(level, burstTime + 2);
            for (var firstMark : angerBursts.subList(0, 2)) {
                var siblings = angerBursts.stream().filter(fx -> fx.getParticle() == firstMark.getParticle()).toList();
                check(siblings.size() >= 2 && siblings.size() <= 3, "two or three marks per rage event");
                for (var sibling : siblings.subList(1, siblings.size())) {
                    double separation = Math.hypot(sibling.getX() - firstMark.getX(), sibling.getZ() - firstMark.getZ());
                    check(separation > 0.03 && separation < 0.30, "staggered marks use neighboring launch positions");
                }
            }
            for (var fx : angerBursts) {
                double radius = Math.hypot(fx.getX() - echo.getX(), fx.getZ() - echo.getZ());
                check(radius <= echo.getBbWidth() * 0.23 && close(fx.getY(), echo.getBoundingBox().maxY + 0.20 * echo.getScale()),
                        "each rage mark originates above the head");
                check(fx.getCount() == 1 && fx.getXDist() == 0 && fx.getYDist() == 0 && fx.getZDist() == 0 && fx.getMaxSpeed() == 0,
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
                first.invulnerableTime = 0;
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
            second.invulnerableTime = 0;
            echo.resolveHits(level, second, List.of());
            check(angerBursts.size() == emitted, "a full meter cannot emit a gain burst");
            var relic = new ItemStack(BuiltInRegistries.ITEM.get(EchoWarrior1211.id("viking_berserker_relic")));
            EchoRelicState1211.toggleSkill(relic, 4);
            echo.applyRelicState(relic, false);
            second.invulnerableTime = 0;
            echo.resolveHits(level, second, List.of());
            echo.invulnerableTime = 0;
            echo.hurt(level.damageSources().generic(), 2);
            check(echo.rage() == 0 && angerBursts.size() == emitted, "disabled rage produces no attack or injury feedback");

            var furious = (VikingBerserkerEchoEntity1211)create(level, "echo_warrior:viking_berserker_echo", fixtures);
            furious.setPos(echo.position());
            furious.readMigrationState(full);
            first.setPos(8.5, 240, 12);
            second.setPos(9, 240, 11.5);
            first.invulnerableTime = second.invulnerableTime = 0;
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
        var echo = (VikingBerserkerEchoEntity1211)create(level, "echo_warrior:viking_berserker_echo", fixtures);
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
            extra.invulnerableTime = 0;
            echo.resolveHits(level, extra, List.of());
            refunds.add(160 - echo.skillStatus(now).hookRemaining());
        }
        check(refunds.equals(java.util.Set.of(10, 20)), "seeded damaging attacks produce both half-second and one-second refunds");
        setup.putLong("HookReady", now + 5);
        echo.readMigrationState(setup);
        extra.invulnerableTime = 0;
        echo.resolveHits(level, extra, List.of());
        check(echo.skillStatus(now).hookRemaining() == 0, "partial remaining second refunds to ready");
        setup.putInt("HasteStacks", 5);
        echo.readMigrationState(setup);
        check(close(echo.attackSpeedMultiplier(), 2.5), "five stacks add to full rage speed");

        setup.putInt("Rage", 90);
        setup.putBoolean("Enraged", false);
        setup.putLong("HookReady", now + 120);
        echo.readMigrationState(setup);
        primary.invulnerableTime = 0;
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
        check(echo.hurt(level.damageSources().generic(), 2), "blessing immunity ends with animation");
    }
    private static void testBleeding(ServerLevel level, long now, LivingEntity target) {
        for (boolean wound : new boolean[]{false, true}) {
            EchoCombatState1211 state = EchoCombatState1211.of(target);
            UUID strong = UUID.randomUUID(), weak = UUID.randomUUID();
            state.apply(wound, new EchoCombatState1211.Bleed(strong, null, null, 8, now + 40, 1), now);
            state.apply(wound, new EchoCombatState1211.Bleed(weak, null, null, 3, now + 80, 1), now);
            check(state.strongest(wound, now + 39).damage() == 8, "strongest active source");
            state.apply(wound, new EchoCombatState1211.Bleed(weak, null, null, 4, now + 100, 1), now + 39);
            check(state.strongest(wound, now + 41).damage() == 4, "weak hit cannot extend strong source");
            EchoCombatState1211 restored = new EchoCombatState1211();
            restored.load(state.save());
            check(restored.strongest(wound, now + 41).damage() == 4 && restored.strongest(wound, now + 101) == null,
                    "per-source expiry and snapshot round trip");
            state.clear(wound);
            state.apply(wound, new EchoCombatState1211.Bleed(strong, null, null, 3, now + 80, 1), now);
            CompoundTag tag = state.save();
            tag.putLong(wound ? "NextObsidian" : "NextLeaf", -1L); // Due even at game time 0/1; zero means unset.
            state.load(tag);
            target.invulnerableTime = 0;
            target.setHealth(target.getMaxHealth());
            float before = target.getHealth();
            boolean ticked = EchoBleeding1211.tick(level, target, wound);
            check(ticked && close(before - target.getHealth(), 3), "real periodic damage wound=" + wound + " time=" + now + " actual=" + (before - target.getHealth()));
            check(!EchoBleeding1211.tick(level, target, wound), "refresh never adds a second tick at same time");
            var effect = wound ? ModEffects1211.OBSIDIAN_WOUND : ModEffects1211.BLEEDING;
            target.addEffect(new MobEffectInstance(effect, 80));
            target.removeEffect(effect);
            check(state.strongest(wound, now) == null, "cleansing cannot resurrect old sources on reapplication");
            state.clear(wound);
        }
    }


    private static void testGuandaoReach(ServerLevel level, List<LivingEntity> fixtures) {
        var hero = (GuandaoWarriorEchoEntity1211)create(level, "echo_warrior:guandao_warrior_echo", fixtures);
        var target = create(level, "minecraft:husk", fixtures);
        var relic = new ItemStack(BuiltInRegistries.ITEM.get(EchoWarrior1211.id("guandao_warrior_relic")));
        // Single-target mode exercises the registered goal without a world-wide sector query.
        EchoRelicState1211.toggleSkill(relic, GuandaoWarriorEchoEntity1211.SKILL_CRESCENT_BLADE);
        hero.applyRelicState(relic, false);
        hero.setPos(8.5, 160, 8.5);
        hero.setYBodyRot(0);
        target.setPos(8.5, 160, 10.7);
        hero.setTarget(target);
        var attack = EchoGoalFixture.installed(hero, EchoMeleeGoal.class);
        check(!hero.isWithinMeleeAttackRange(target) && attack.canUse(), "Guandao starts at pursuit stop beyond vanilla reach");
        float before = target.getHealth();
        attack.start();
        target.setPos(8.5, 160, 11.9);
        for (int tick = 0; tick < 9; tick++) attack.tick();
        check(target.getHealth() == before, "Guandao windup cannot hit early");
        attack.tick();
        check(target.getHealth() < before && !attack.canUse(), "Guandao hits at 3.4 and keeps cooldown");

        target.invulnerableTime = 0;
        before = target.getHealth();
        attack.start();
        target.setPos(8.5, 160, 12.1);
        check(!attack.canStartAgainstCurrentTarget(), "Guandao rejects 3.6 outside radius plus half width");
        for (int tick = 0; tick <= 9; tick++) attack.tick();
        check(target.getHealth() == before, "Guandao rechecks reach at impact");
        target.setPos(8.5, 164, 10.7);
        check(!attack.canStartAgainstCurrentTarget(), "Guandao cannot hit across disjoint vertical boxes");
        target.setPos(8.5, 160, 10.7);
        check(attack.canStartAgainstCurrentTarget(), "Guandao reacquires a legal target");
        EchoCombatState1211.of(hero).restrictReach(level.getGameTime());
        check(!attack.canStartAgainstCurrentTarget(), "Guandao respects temporary reach reduction");
        target.setPos(8.5, 160, 9.0);
        check(attack.canStartAgainstCurrentTarget(), "Guandao can still hit at contact");
        attack.stop();
        EchoWarrior1211.LOGGER.info("GUANDAO REACH SELFTEST PASSED start=2.2 hit=3.4 reject=3.6 vertical=checked restricted=checked");
    }

    private static void testGuandaoTooltipSnapshot(ServerLevel level, List<LivingEntity> fixtures) throws ReflectiveOperationException {
        var guandao = (GuandaoWarriorEchoEntity1211)create(level, "echo_warrior:guandao_warrior_echo", fixtures);
        var stacks = GuandaoWarriorEchoEntity1211.class.getDeclaredMethod("setValorStacks", int.class);
        var multiplier = GuandaoWarriorEchoEntity1211.class.getDeclaredMethod("valorDamageMultiplier");
        stacks.setAccessible(true);
        multiplier.setAccessible(true);
        guandao.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(30);
        check(close(guandao.skillTooltipAttackDamage(), 30), "tooltip uses current attack at zero Valor");
        guandao.addEffect(new MobEffectInstance(ModEffects1211.WEAPONS_RAISED, 100));
        check(close(guandao.skillTooltipAttackDamage(), 39), "tooltip includes effective attack attribute buffs");
        stacks.invoke(guandao, 5);
        check(guandao.getValorStacks() == 5 && close((Double)multiplier.invoke(guandao), 1.3),
                "active Growing Valor retains its combat multiplier");
        check(close(guandao.skillTooltipAttackDamage(), 39), "tooltip excludes separate final damage passives");
        guandao.removeEffect(ModEffects1211.WEAPONS_RAISED);
        check(close(guandao.skillTooltipAttackDamage(), 30), "tooltip updates when attack buff expires");
    }

    private static void testFormation(ServerLevel level, List<LivingEntity> fixtures) {
        LivingEntity recipient = create(level, "echo_warrior:aztec_warrior_echo", fixtures);
        var attack = recipient.getAttribute(Attributes.ATTACK_DAMAGE);
        attack.setBaseValue(10);
        attack.addTransientModifier(new AttributeModifier(EchoWarrior1211.id("skill_test_add"), 5, AttributeModifier.Operation.ADD_VALUE));
        attack.addTransientModifier(new AttributeModifier(EchoWarrior1211.id("skill_test_multi"), 0.2, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        recipient.addEffect(new MobEffectInstance(ModEffects1211.WEAPONS_RAISED, 100));
        check(close(attack.getValue(), 23.4), "formation includes other additive and multiplicative gains");
        recipient.addEffect(new MobEffectInstance(ModEffects1211.WEAPONS_RAISED, 100));
        check(close(attack.getValue(), 23.4), "same-name aura does not stack");
        recipient.removeEffect(ModEffects1211.WEAPONS_RAISED);
        check(close(attack.getValue(), 18), "formation removes cleanly");
    }


    private static ServerPlayer teamTestPlayer(ServerLevel level, String digits, String name) {
        UUID id = UUID.fromString("00000000-0000-4000-8000-00000000000" + digits);
        var player = new ServerPlayer(level.getServer(), level, new com.mojang.authlib.GameProfile(id, name),
                net.minecraft.server.level.ClientInformation.createDefault());
        player.connection = new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND), player,
                CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
            @Override public void send(Packet<?> packet) { }
        };
        return player;
    }

    private static void testFtbTeamCombat(ServerLevel level, List<LivingEntity> fixtures) throws ReflectiveOperationException {
        var owner = teamTestPlayer(level, "1", "EchoTeamTest0");
        var member = teamTestPlayer(level, "2", "EchoTeamTest1");
        var ally = teamTestPlayer(level, "3", "EchoTeamTest2");
        var invited = teamTestPlayer(level, "4", "EchoTeamTest3");
        check(FtbTeamRelations.areAllied(owner.getUUID(), member.getUUID()), "real FTB party member");
        check(FtbTeamRelations.areAllied(ally.getUUID(), owner.getUUID()), "reverse one-way FTB alliance");
        check(!FtbTeamRelations.areAllied(owner.getUUID(), invited.getUUID()), "an invitation alone is not an alliance");
        var roman = (RomanLegionaryEchoEntity1211)create(level, "echo_warrior:roman_legionary_echo", fixtures);
        roman.bindTo(owner, UUID.randomUUID());
        var otherEcho = (RomanLegionaryEchoEntity1211)create(level, "echo_warrior:roman_legionary_echo", fixtures);
        otherEcho.bindTo(ally, UUID.randomUUID());
        var pet = (TamableAnimal)create(level, "minecraft:wolf", fixtures);
        pet.tame(member);
        for (LivingEntity friendly : List.of(member, ally, otherEcho, pet)) {
            check(!roman.canAttack(friendly), "FTB ally excluded from live combat");
            check(!EchoAssistPolicy1211.allowsStoredTarget(level, friendly, null, owner.getUUID(), 2),
                    "FTB ally protected in All mode even with unloaded source");
        }
        roman.tickCount = 8;
        float before = roman.getHealth();
        roman.hurt(level.damageSources().playerAttack(member), 3);
        check(roman.getHealth() < before, "friendly fire accepted by the test server remains effective");
        var select = roman.getClass().getDeclaredMethod("selectProtectiveTarget", ServerLevel.class, LivingEntity.class);
        select.setAccessible(true);
        check(select.invoke(roman, level, owner) != member, "friendly damage cannot trigger self-defense");
        level.players().add(owner);
        try {
            EchoPvp1211.record(owner, level.damageSources().playerAttack(invited));
            check(roman.canAttack(invited) == owner.canHarmPlayer(invited), "unaccepted invitation leaves opponent eligible");
        } finally { level.players().remove(owner); }
        testFtbCombatTransition(level, owner, member, roman, pet, fixtures);
    }


    private static void testFtbCombatTransition(ServerLevel level, ServerPlayer owner, ServerPlayer member,
            RomanLegionaryEchoEntity1211 roman, TamableAnimal pet, List<LivingEntity> fixtures) throws ReflectiveOperationException {
        // Only the isolated FTB smoke world registers these player IDs. Use the mod's join/leave operations.
        String apiPackage = "dev.ftb.mods.ftbteams.api.";
        Object api = Class.forName(apiPackage + "FTBTeamsAPI").getMethod("api").invoke(null);
        Object manager = Class.forName(apiPackage + "FTBTeamsAPI$API").getMethod("getManager").invoke(api);
        var lookup = Class.forName(apiPackage + "TeamManager").getMethod("getTeamForPlayerID", UUID.class);
        Object party = ((java.util.Optional<?>)lookup.invoke(manager, owner.getUUID())).orElseThrow();
        var leave = party.getClass().getMethod("leave", UUID.class);
        var join = party.getClass().getMethod("join", ServerPlayer.class);
        var select = roman.getClass().getDeclaredMethod("selectProtectiveTarget", ServerLevel.class, LivingEntity.class);
        select.setAccessible(true);
        var update = roman.getClass().getDeclaredMethod("updateCombatTarget", ServerLevel.class, LivingEntity.class, long.class);
        update.setAccessible(true);
        var until = roman.getClass().getDeclaredField("legionEnduresUntil");
        until.setAccessible(true);
        var archer = (EgyptianArcherEchoEntity1211)create(level, "echo_warrior:egyptian_archer_echo", fixtures);
        var relic = new ItemStack(BuiltInRegistries.ITEM.get(EchoWarrior1211.id("egyptian_archer_relic")));
        EchoRelicState1211.setAssistMode(relic, EchoRelicState1211.AssistMode.ALL);
        var data = com.yuriscat.echowarrior.compat.binding.EchoBindingSavedData1211.get(level.getServer());
        var binding = data.getOrCreate(UUID.randomUUID());
        binding.setRelic(relic);
        archer.bindTo(owner, binding.summonerId());
        archer.setBindingGeneration(binding.activate(owner.getUUID(), archer.getUUID(), level.dimension().location().toString(),
                archer.getX(), archer.getY(), archer.getZ(), archer.getHealth()));
        archer.applyRelicState(relic, false);
        check(owner.getUUID().equals(archer.getOwnerUuid()), "projectile fixture has an authoritative owner at launch");
        var arrow = (EgyptianArcherArrowEntity1211)BuiltInRegistries.ENTITY_TYPE.get(EchoWarrior1211.id("egyptian_archer_arrow")).create(level);
        var bolt = java.util.Objects.requireNonNull(net.minecraft.world.entity.EntityType.ARROW.create(level));
        boolean pvp = level.getServer().isPvpAllowed();
        owner.setPos(roman.position());
        member.setPos(roman.getX() + 1, roman.getY(), roman.getZ());
        level.players().add(owner);
        try {
            check(roman.getTarget() == null, "legionary is idle after the friendly hit");
            update.invoke(roman, level, owner, level.getGameTime());
            check(roman.getTarget() != member, "no target acquired while both players are in the party");
            leave.invoke(party, member.getUUID());
            check(!FtbTeamRelations.areAllied(owner.getUUID(), member.getUUID()), "party departure visible immediately");
            update.invoke(roman, level, owner, level.getGameTime());
            check(roman.getTarget() != member, "a hit made as an FTB teammate cannot start combat on departure");
            level.getServer().setPvpAllowed(true);
            var secondOwner = teamTestPlayer(level, "7", "OtherCommander");
            level.players().add(secondOwner);
            try {
                testOverlappingLegionCharges(level, owner, secondOwner, member, party, join, leave, fixtures);
            } finally {
                level.players().remove(secondOwner);
            }
            until.setLong(roman, level.getGameTime() + 100);
            bolt.setOwner(member);
            roman.invulnerableTime = 0;
            check(roman.hurt(level.damageSources().arrow(bolt, member), 4), "enemy player's projectile damages the legionary");
            check(roman.canReceiveLegionRelease(member), "projectile enrolls its shooter");
            check(select.invoke(roman, level, owner) == member, "enemy shooter can trigger self-defense");
            roman.setTarget(member);
            level.getServer().setPvpAllowed(false);
            check(!roman.canReceiveLegionRelease(member), "turning PvP off during the charge blocks retaliation");
            level.getServer().setPvpAllowed(true);
            arrow.configure(archer, EchoRelicState1211.EgyptianArrowMode.LEAF, 8, false);
            EchoBleeding1211.apply(level, pet, archer, false, 8);
            check(!EchoCombatState1211.of(pet).sources(false).isEmpty(), "enemy pet has an active bleed before regrouping");
            archer.discard();
            check(arrow.getOwner() == null && arrow.canHitEntity(pet), "detached arrow can still hit the enemy pet before regrouping");
            join.invoke(party, member);
            check(FtbTeamRelations.areAllied(owner.getUUID(), member.getUUID()), "party rejoin visible immediately");
            check(!roman.canReceiveLegionRelease(member) && select.invoke(roman, level, owner) != member,
                    "rejoining drops an existing opponent from self-defense and shield release");
            until.setLong(roman, 0L);
            update.invoke(roman, level, owner, level.getGameTime());
            check(roman.getTarget() == null,
                    "party rejoin clears the live combat target at the next target update");
            float health = pet.getHealth();
            var motion = pet.getDeltaMovement();
            check(!arrow.canHitEntity(pet), "arrow passes through the new ally at collision selection");
            arrow.onHitEntity(new net.minecraft.world.phys.EntityHitResult(pet));
            check(!EchoBleeding1211.tick(level, pet, false) && EchoCombatState1211.of(pet).sources(false).isEmpty(),
                    "rejoining removes an ongoing bleed from an unloaded caster");
            check(pet.getHealth() == health && pet.getDeltaMovement().equals(motion), "new ally keeps health and motion");
            var hostile = create(level, "minecraft:cow", fixtures);
            float controlHealth = hostile.getHealth();
            arrow.onHitEntity(new net.minecraft.world.phys.EntityHitResult(hostile));
            check(hostile.getHealth() < controlHealth, "same arrow remains live for a subsequent hostile target");
            EchoWarrior1211.LOGGER.info("FTB COMBAT TRANSITION PASSED projectile=shooter pvp=off-on party=leave-join arrow=pass-through bleed=removed");
        } finally {
            level.getServer().setPvpAllowed(pvp);
            level.players().remove(owner);
            data.remove(binding.summonerId());
            bolt.discard();
            arrow.discard();
            if (!FtbTeamRelations.areAllied(owner.getUUID(), member.getUUID())) join.invoke(party, member);
        }
    }

    private static void testSameOwnerShieldStart(ServerLevel level, List<LivingEntity> fixtures)
            throws ReflectiveOperationException {
        var data = com.yuriscat.echowarrior.compat.binding.EchoBindingSavedData1211.get(level.getServer());
        var bindingIds = new ArrayList<UUID>();
        var guards = new ArrayList<RomanLegionaryEchoEntity1211>();
        var monsters = new ArrayList<LivingEntity>();
        var owner = teamTestPlayer(level, "8", "ShieldOwner");
        var otherOwner = teamTestPlayer(level, "9", "OtherShieldOwner");
        level.players().add(owner);
        level.players().add(otherOwner);
        try {
            // Stay in tracked chunk (0, 0), above the Viking combat fixtures at Y=220.
            int arenaY = 270;
            owner.setPos(8, arenaY, 8);
            otherOwner.setPos(owner.position());
            level.getChunkAt(owner.blockPosition());
            for (int i = 0; i < 3; i++) {
                var controller = i < 2 ? owner : otherOwner;
                var hero = (RomanLegionaryEchoEntity1211)create(level, "echo_warrior:roman_legionary_echo", fixtures);
                hero.setPos(8 + i, arenaY, 8);
                var relic = new ItemStack(BuiltInRegistries.ITEM.get(EchoWarrior1211.id("roman_legionary_relic")));
                var binding = data.getOrCreate(UUID.randomUUID());
                binding.setRelic(relic);
                bindingIds.add(binding.summonerId());
                hero.bindTo(controller, binding.summonerId());
                hero.setBindingGeneration(binding.activate(controller.getUUID(), hero.getUUID(), level.dimension().location().toString(),
                        hero.getX(), hero.getY(), hero.getZ(), hero.getHealth()));
                hero.applyRelicState(relic, false);
                hero.setHealth(hero.getMaxHealth() / 2);
                check(level.addFreshEntity(hero), "place same-owner legionary in the server world");
                guards.add(hero);
            }
            for (int i = 0; i < 2; i++) {
                var mob = create(level, "minecraft:husk", fixtures);
                mob.setPos(8 + i, arenaY, 10);
                check(level.addFreshEntity(mob), "place activation control for same-owner legionaries");
                monsters.add(mob);
            }
            var first = guards.get(0);
            var second = guards.get(1);
            check(first.getOwner() == owner && second.getOwner() == owner, "both legionaries resolve the same controller");
            int visibleMonsters = level.getEntitiesOfClass(net.minecraft.world.entity.monster.Monster.class,
                    first.getBoundingBox().inflate(6), first::canAttack).size();
            check(visibleMonsters == 2, "both hostile controls are visible to normal skill selection: " + visibleMonsters);
            check(data.get(bindingIds.get(0)).legionCooldownEnd() <= level.getGameTime(), "first relic is off cooldown");
            var tick = first.getClass().getDeclaredMethod("tickCombatSkills", ServerLevel.class, LivingEntity.class, boolean.class, long.class);
            tick.setAccessible(true);
            long now = level.getGameTime();
            tick.invoke(first, level, owner, true, now);
            check(first.isLegionEnduresActive(), "first shield starts with two monsters and half health");
            var waitingBinding = data.get(bindingIds.get(1));
            long previousCooldown = waitingBinding.legionCooldownEnd();
            tick.invoke(second, level, owner, true, now);
            check(!second.isLegionEnduresActive() && waitingBinding.legionCooldownEnd() == previousCooldown,
                    "same-owner shield waits without spending its cooldown");
            var independent = guards.get(2);
            check(independent.getOwner() == otherOwner, "independent shield has its own controller");
            tick.invoke(independent, level, otherOwner, true, now);
            check(first.isLegionEnduresActive() && independent.isLegionEnduresActive(), "different owners can shield together");

            var canStart = second.getClass().getDeclaredMethod("canStartLegionEndures", ServerLevel.class,
                    LivingEntity.class, waitingBinding.getClass(), long.class);
            canStart.setAccessible(true);
            first.setPos(8, arenaY + 31, 8);
            check(!(boolean)canStart.invoke(second, level, owner, waitingBinding, now), "same owner inside the 32-block area");
            first.setPos(8, arenaY + 36, 8);
            check((boolean)canStart.invoke(second, level, owner, waitingBinding, now), "same owner outside the 32-block area");
            first.setPos(8, arenaY, 8);

            // Expire the first shield in this synchronous test and run its normal release path.
            var until = first.getClass().getDeclaredField("legionEnduresUntil");
            until.setAccessible(true);
            until.setLong(first, now);
            tick.invoke(first, level, owner, true, now);
            check(!first.isLegionEnduresActive() && until.getLong(first) == 0L, "first shield finished releasing");
            monsters.get(1).setPos(9, arenaY + 36, 10);
            tick.invoke(second, level, owner, true, now);
            check(!second.isLegionEnduresActive() && waitingBinding.legionCooldownEnd() == previousCooldown,
                    "the waiting legionary saves its skill if there are no longer two threats");
            monsters.get(1).setPos(9, arenaY, 10);
            tick.invoke(second, level, owner, true, now);
            check(second.isLegionEnduresActive() && waitingBinding.legionCooldownEnd() == now + 400,
                    "the next eligible update starts the second shield and its normal cooldown");
            // A bare status effect on an unbound legionary would miss the previous duplicate reduction.
            owner.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
            var formation = first.getClass().getDeclaredMethod("tickFormation", ServerLevel.class, LivingEntity.class, boolean.class);
            formation.setAccessible(true);
            formation.invoke(first, level, owner, true);
            var recipient = (RomanLegionaryEchoEntity1211)create(level, "echo_warrior:roman_legionary_echo", fixtures);
            recipient.setPos(first.position());
            recipient.bindTo(owner, UUID.randomUUID());
            recipient.setYBodyRot(0);
            recipient.getAttribute(Attributes.ARMOR).setBaseValue(0);
            recipient.addEffect(new MobEffectInstance(ModEffects1211.SHIELDS_RAISED, 100));
            check(first.isFormationActive() && recipient.getOwner() == owner, "active shield formation with same owner");
            float before = recipient.getHealth();
            check(recipient.hurt(level.damageSources().mobAttack(monsters.get(0)), 8)
                            && close(before - recipient.getHealth(), 3.4),
                    "legionary frontal protection and formation apply exactly once");
            EchoWarrior1211.LOGGER.info("LEGION FORMATION DAMAGE PASSED raw=8 frontal=0.5 formation=0.85 loss=3.4");
            EchoWarrior1211.LOGGER.info("LEGION SHIELD HANDOFF PASSED same-owner=wait other-owner=concurrent "
                    + "radius=32 cooldown=start-only threats=rechecked");
        } finally {
            for (var hero : guards) hero.discard();
            for (var mob : monsters) mob.discard();
            for (UUID id : bindingIds) data.remove(id);
            level.players().remove(otherOwner);
            level.players().remove(owner);
        }
    }

    private static void testOverlappingLegionCharges(ServerLevel level, ServerPlayer owner, ServerPlayer secondOwner, ServerPlayer member,
            Object party, java.lang.reflect.Method join, java.lang.reflect.Method leave, List<LivingEntity> fixtures)
            throws ReflectiveOperationException {
        var first = (RomanLegionaryEchoEntity1211)create(level, "echo_warrior:roman_legionary_echo", fixtures);
        var second = (RomanLegionaryEchoEntity1211)create(level, "echo_warrior:roman_legionary_echo", fixtures);
        first.bindTo(owner, UUID.randomUUID());
        second.bindTo(secondOwner, UUID.randomUUID());
        var other = teamTestPlayer(level, "4", "EchoTeamTest3");
        var bystander = teamTestPlayer(level, "5", "EchoTeamTest4");
        var charge = first.getClass().getDeclaredField("legionEnduresUntil");
        var finish = first.getClass().getDeclaredMethod("finishLegionEndures", ServerLevel.class);
        var cancel = first.getClass().getDeclaredMethod("cancelLegionEndures");
        charge.setAccessible(true);
        finish.setAccessible(true);
        cancel.setAccessible(true);
        long end = level.getGameTime() + 100;
        var memberHit = level.damageSources().playerAttack(member);
        var otherHit = level.damageSources().playerAttack(other);
        EchoPvp1211.record(owner, memberHit);
        EchoPvp1211.record(owner, otherHit);
        EchoPvp1211.record(secondOwner, memberHit);
        EchoPvp1211.record(secondOwner, otherHit);
        check(second.hurt(otherHit, 3), "second legionary really took a hit before charging");
        charge.setLong(first, end);
        charge.setLong(second, end);
        check(!second.canReceiveLegionRelease(other), "a hit before charging does not enroll its player");
        check(first.hurt(memberHit, 4), "first opponent hurts first legionary during charge");
        float health = first.getHealth();
        check(!first.hurt(level.damageSources().playerAttack(bystander), 1) && first.getHealth() == health,
                "smaller hit was rejected during the vanilla hurt cooldown");
        first.invulnerableTime = 0;
        check(first.hurt(otherHit, 3), "second opponent hurts first legionary during the same charge");
        second.invulnerableTime = 0;
        check(second.hurt(memberHit, 4), "one opponent also hurts the second legionary");
        check(first.canReceiveLegionRelease(member) && first.canReceiveLegionRelease(other)
                && !first.canReceiveLegionRelease(bystander), "first charge remembers only both actual contributors");
        check(second.canReceiveLegionRelease(member) && !second.canReceiveLegionRelease(other)
                && !second.canReceiveLegionRelease(bystander), "overlapping charge has its own list");
        var replacement = teamTestPlayer(level, "2", "EchoTeamTest1");
        check(first.canReceiveLegionRelease(replacement), "replacement player object with same UUID keeps eligibility");
        check(!first.canReceiveLegionRelease(teamTestPlayer(level, "6", "EchoTeamTest1")),
                "a matching display name with another UUID cannot inherit eligibility");
        join.invoke(party, member);
        check(!first.canReceiveLegionRelease(member) && first.canReceiveLegionRelease(other)
                && second.canReceiveLegionRelease(member), "joining the first owner's party affects only that opponent and owner");
        finish.invoke(first, level);
        charge.setLong(first, end);
        first.invulnerableTime = 0;
        health = first.getHealth();
        check(first.hurt(memberHit, 3) && first.getHealth() < health, "friendly damage lands in the next charge");
        leave.invoke(party, member.getUUID());
        check(!first.canReceiveLegionRelease(member) && !first.canReceiveLegionRelease(other)
                && second.canReceiveLegionRelease(member), "a new charge discards old and friendly hits independently");
        first.invulnerableTime = 0;
        check(first.hurt(otherHit, 4) && first.canReceiveLegionRelease(other), "next charge can enroll new damage");
        cancel.invoke(first);
        check(!first.canReceiveLegionRelease(other) && second.canReceiveLegionRelease(member),
                "canceling one shield leaves the other active");
        level.players().remove(secondOwner);
        try {
            check(second.getOwner() == null && !second.canReceiveLegionRelease(member),
                    "without a resolvable controller an enrolled player cannot receive shield retaliation");
        } finally {
            level.players().add(secondOwner);
        }
        check(second.canReceiveLegionRelease(member), "controller availability is checked again");
        EchoWarrior1211.LOGGER.info("LEGION OVERLAP SELFTEST PASSED shields=2 opponents=2 cooldown=ignored "
                + "identity=uuid team=per-player next-charge=clean cancel=isolated controller=checked");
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
                ((EchoWarriorEntity1211)hero).bindTo(owner, UUID.randomUUID());
                hero.tickCount = 12;
                board.addPlayerToTeam(hero.getScoreboardName(), team);
                boolean legacyRoman = hero instanceof RomanLegionaryEchoEntity1211;
                var select = legacyRoman
                        ? hero.getClass().getDeclaredMethod("selectProtectiveTarget", ServerLevel.class, LivingEntity.class)
                        : hero.getClass().getDeclaredMethod("selectProtectiveTarget", LivingEntity.class);
                Object[] args = legacyRoman ? new Object[]{level, owner} : new Object[]{owner};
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
        var roman = (RomanLegionaryEchoEntity1211)create(level, "echo_warrior:roman_legionary_echo", fixtures);
        var monster = create(level, "minecraft:husk", fixtures);
        var attacker = new ServerPlayer(level.getServer(), level,
                    new com.mojang.authlib.GameProfile(UUID.randomUUID(), "LegionAttacker"),
                    net.minecraft.server.level.ClientInformation.createDefault());
        var charge = roman.getClass().getDeclaredField("legionEnduresUntil");
        charge.setAccessible(true);
        var cancel = roman.getClass().getDeclaredMethod("cancelLegionEndures");
        cancel.setAccessible(true);
        var finish = roman.getClass().getDeclaredMethod("finishLegionEndures", ServerLevel.class);
        finish.setAccessible(true);
        var scoreboard = level.getScoreboard();
        var team = scoreboard.addPlayerTeam("ew" + UUID.randomUUID().toString().substring(0, 10));
        level.players().add(owner);
        try {
            roman.bindTo(owner, UUID.randomUUID());
            roman.setPos(16, 220, 16);
            monster.setPos(17, 220, 16);
            level.getChunkAt(monster.blockPosition());
            check(level.addFreshEntity(monster), "place Legion release control");
            charge.setLong(roman, level.getGameTime() + 100);
            check(!roman.canReceiveLegionRelease(attacker) && roman.canReceiveLegionRelease(monster),
                    "bystander excluded from damage and knockback, monster remains eligible");
            roman.setInvulnerable(true);
            roman.hurt(level.damageSources().playerAttack(attacker), 3);
            check(!roman.canReceiveLegionRelease(attacker), "rejected damage never enrolls a player");
            roman.setInvulnerable(false);
            check(!roman.canAttack(attacker), "a direct attack on the hero alone cannot start retaliation");
            EchoPvp1211.record(owner, level.damageSources().playerAttack(attacker));
            check(roman.canAttack(attacker) == owner.canHarmPlayer(attacker), "owner retaliation respects PvP");
            check(EchoAssistPolicy1211.allowsStoredTarget(level, attacker, null, owner.getUUID(), 2)
                    == owner.canHarmPlayer(attacker), "projectile and bleed recheck owner retaliation");
            TunerConfig.withTestValues(Map.of("pvpStyle", 0d), () -> {
                check(!roman.canAttack(attacker) && roman.canAttack(monster), "cooperation protects players only");
            });
            roman.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, 0));
            roman.setAbsorptionAmount(4);
            roman.invulnerableTime = 0;
            float health = roman.getHealth();
            roman.hurt(level.damageSources().playerAttack(attacker), 3);
            check(roman.getHealth() == health && (roman.getAbsorptionAmount() < 4) == attacker.canHarmPlayer(owner), "absorption only lost with PvP");
            check(roman.canReceiveLegionRelease(attacker) == owner.canHarmPlayer(attacker), "effective hit respects PvP");
            scoreboard.addPlayerToTeam(owner.getScoreboardName(), team);
            scoreboard.addPlayerToTeam(attacker.getScoreboardName(), team);
            check(!roman.canReceiveLegionRelease(attacker), "joining the owner's team before release protects the attacker");
            team.setAllowFriendlyFire(false);
            roman.invulnerableTime = 0;
            float protectedHealth = roman.getHealth(), protectedAbsorption = roman.getAbsorptionAmount();
            roman.hurt(level.damageSources().playerAttack(attacker), 3);
            check(roman.getHealth() == protectedHealth && roman.getAbsorptionAmount() == protectedAbsorption,
                    "friendly player hit preserves both health and absorption with friendly fire off");
            check(!EchoAssistPolicy1211.allowsDamage(roman, level.damageSources().playerAttack(attacker)),
                    "server team friendly-fire rule protects its companion");
            team.setAllowFriendlyFire(true);
            check(EchoAssistPolicy1211.allowsDamage(roman, level.damageSources().playerAttack(attacker)) == attacker.canHarmPlayer(owner),
                    "server PvP permission controls incoming friendly damage");
            scoreboard.removePlayerFromTeam(attacker.getScoreboardName(), team);
            float before = monster.getHealth();
            finish.invoke(roman, level);
            check(monster.getHealth() < before && monster.getDeltaMovement().horizontalDistanceSqr() > 0,
                    "Legion still damages and knocks back a monster that never hit it");
            charge.setLong(roman, level.getGameTime() + 100);
            check(!roman.canReceiveLegionRelease(attacker), "previous charge cannot authorize a player");
            roman.invulnerableTime = 0;
            roman.hurt(level.damageSources().playerAttack(attacker), 3);
            check(roman.canReceiveLegionRelease(attacker) == owner.canHarmPlayer(attacker), "second charge enrolls independently");
            cancel.invoke(roman);
            check(!roman.canReceiveLegionRelease(attacker), "cancel clears current attackers");
        } finally {
            level.players().remove(owner);
            scoreboard.removePlayerTeam(team);
        }
    }

    private static void testFuelTable(ServerLevel level) {
        var custom = new ItemStack(Items.IRON_SWORD);
        custom.setDamageValue(3);
        custom.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("named fuel"));
        custom.enchant(level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getHolderOrThrow(net.minecraft.world.item.enchantment.Enchantments.UNBREAKING), 1);
        check(SummonerFuel1211.value(custom) == 37 && SummonerFuel1211.value(new ItemStack(Items.IRON_SWORD)) == 37
                && !SummonerFuel1211.isFuel(ItemStack.EMPTY) && !SummonerFuel1211.isFuel(new ItemStack(Items.DIAMOND)),
                "fuel uses the registry ID regardless of name, damage or enchantments");
        check(SummonerFuel1211.fits(89963, 37) && !SummonerFuel1211.fits(89964, 37)
                && !SummonerFuel1211.fits(90001, Integer.MAX_VALUE), "conversion requires the full value to fit");
        TunerConfig.withTestValues(TunerSchema.withFuels(Map.of(), Map.of()), () ->
                check(!SummonerFuel1211.isFuel(custom) && !SummonerFuel1211.isFuel(new ItemStack(Items.SOUL_SAND))
                        && !SummonerFuel1211.isFuel(new ItemStack(Items.SOUL_SOIL))
                        && !SummonerFuel1211.isFuel(new ItemStack(Items.ROTTEN_FLESH))
                        && SummonerFuel1211.inputTooltip().size() == 2, "empty fuel table disables defaults and updates the hint"));
        TunerConfig.withTestValues(TunerSchema.withFuels(Map.of(), Map.of("missing_mod:absent", 12,
                "minecraft:paper", 3)), () -> check(SummonerFuel1211.inputTooltip().size() == 3,
                "unregistered items are omitted from the fuel hint"));
        TunerConfig.withTestValues(TunerSchema.withFuels(Map.of(), Map.of("minecraft:stick", 1, "minecraft:coal", 2,
                "minecraft:paper", 3, "minecraft:leather", 4, "minecraft:iron_ingot", 5, "minecraft:gold_ingot", 6,
                "minecraft:diamond", 7, "minecraft:redstone", 8)), () -> check(SummonerFuel1211.inputTooltip().size() == 9,
                "long fuel hints show six entries and a remainder"));
    }

    private static void testTunerRules(ServerLevel level, ServerPlayer owner, List<LivingEntity> fixtures)
            throws ReflectiveOperationException {
        var target = new ItemStack(ModContent1211.ECHO_SUMMONER);
        var other = target.copy();
        var fuel = new ItemStack(Items.SOUL_SAND);
        var targetId = EchoSummonerItem1211.getOrCreateSummonerId(target);
        var request = new CreativeSummonerInsertionPayload1211(1, 36, targetId, fuel);
        check(!request.matchesTarget(other), "unbound creative slot rejects an existing identity");
        EchoSummonerItem1211.getOrCreateSummonerId(other);
        check(request.matchesTarget(target.copy())
                && !request.matchesTarget(other) && !request.matchesTarget(ItemStack.EMPTY),
                "creative requests cannot follow a slot to a different summoner");

        var a = new EchoPvp1211();
        var b = new EchoPvp1211();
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

        var hero = (RomanLegionaryEchoEntity1211)create(level, "echo_warrior:roman_legionary_echo", fixtures);
        var server = level.getServer();
        var data = EchoBindingSavedData1211.get(server);
        var first = data.getOrCreate(UUID.randomUUID());
        var second = data.getOrCreate(UUID.randomUUID());
        UUID id = first.summonerId(), secondId = second.summonerId();
        var relic = new ItemStack(BuiltInRegistries.ITEM.get(EchoWarrior1211.id("roman_legionary_relic")));
        long now = level.getGameTime();
        try {
            TunerConfig.withTestValues(TunerSchema.withFuels(Map.of("capacity", 90000d, "summonCost", 0d,
                    "healCost", 0d, "healAmount", 1.5, "healPeriod", 0.5, "maxSame", 1d, "death", 2d, "respawn", 86400d),
                    Map.of("minecraft:rotten_flesh", 11, "minecraft:soul_soil", 73, "minecraft:soul_sand", 64,
                            "minecraft:iron_sword", 37, "minecraft:paper", 17)), () -> {
                first.setFuel(88000);
                check(first.fuel() == 88000 && SummonerFuel1211.summonCost(100) == 0
                        && SummonerFuel1211.value(new ItemStack(Items.ROTTEN_FLESH)) == 11
                        && SummonerFuel1211.value(new ItemStack(Items.SOUL_SOIL)) == 73
                        && SummonerFuel1211.value(new ItemStack(Items.SOUL_SAND)) == 64, "custom fuel and zero-cost summon");
                testFuelTable(level);
                EchoRelicProgress1211.addExperience(relic, 39);
                equipRelic(first, relic);
                equipRelic(second, relic.copy());
                hero.bindTo(owner, id);
                hero.bindTo(owner, id, first.activate(one, hero.getUUID(), level.dimension().location().toString(),
                        hero.getX(), hero.getY(), hero.getZ(), hero.getHealth()));
                check(!EchoBindingSystem1211.canAddControllerEcho(server, one, secondId)
                        && EchoBindingSystem1211.canAddControllerEcho(server, one, id), "same-hero cap excludes its own binding");
                equipRelic(second, new ItemStack(BuiltInRegistries.ITEM.get(EchoWarrior1211.id("aztec_warrior_relic"))));
                check(EchoBindingSystem1211.canAddControllerEcho(server, one, secondId), "different heroes remain available");
                TunerConfig.withTestValues(Map.of("maxLivingEchoesPerController", 1d), () -> {
                    check(!EchoBindingSystem1211.canAddControllerEcho(server, one, secondId)
                            && first.active(), "total limit keeps the current hero");
                    check(first.consumeFuel(100) && first.fuel() == 87900, "preserve over-capacity fuel");
                });
                hero.tickCount = 200;
                hero.setHealth(hero.getMaxHealth() - 2);
                check(!EchoCombatState1211.readyToHeal(hero, now, now - 9) && EchoCombatState1211.readyToHeal(hero, now, now - 10),
                        "half-second healing interval");
                check(EchoBindingSystem1211.tryNaturalHealing(level, id, hero, relic)
                        && close(hero.getHealth(), hero.getMaxHealth() - 0.5) && first.fuel() == 87900,
                        "configurable recovery and free healing");
                testTunerExperience(level, fixtures, hero, first);
                EchoBindingSystem1211.deactivate(hero);
                EchoBindingSystem1211.deactivate(hero);
                var after = EchoBindingSystem1211.relic(level, id).copy();
                check(EchoRelicProgress1211.level(after) == 2 && EchoRelicProgress1211.experience(after) == 0,
                        "death penalty applied once per binding generation");
                check(EchoBindingSystem1211.respawnWait(after, now) == 86400
                        && EchoBindingSystem1211.respawnWait(after, now + 1727999) == 1
                        && EchoBindingSystem1211.respawnWait(after, now + 1728000) == 0, "relic cooldown survives copying and expires exactly");
                EchoRelicProgress1211.applyDeathPenalty(after, 2);
                EchoRelicProgress1211.applyDeathPenalty(after, 2);
                check(EchoRelicProgress1211.level(after) == 1, "death has a level-one floor");
            });
            testReplacedSummonCredit(level, owner, fixtures, second);
            EchoWarrior1211.LOGGER.info("TUNER GAMEPLAY SELFTEST PASSED pvp=brief-conflict-coop limits=checked fuel=wide healing=10t death=once cooldown=86400 xp=single-credit");
        } finally {
            data.remove(id);
            data.remove(secondId);
        }
    }

    /** Observe a real damage callback, then supply the exact XP amount observed by the loot hook. */
    private static void testTunerExperience(ServerLevel level, List<LivingEntity> fixtures,
            RomanLegionaryEchoEntity1211 hero, EchoBindingSavedData1211.Binding binding) {
        hero.setPos(8, 255, 8);
        level.getChunkAt(hero.blockPosition());
        check(level.addFreshEntity(hero), "load the participating hero");
        var victim = create(level, "minecraft:husk", fixtures);
        var other = create(level, "minecraft:husk", fixtures);
        victim.setPos(9, 255, 8);
        var hit = level.damageSources().mobAttack(hero);
        var finisher = level.damageSources().mobAttack(other);
        int before = EchoRelicProgress1211.experience(binding.relic());
        var area = victim.getBoundingBox().inflate(3);
        int orbs = level.getEntitiesOfClass(ExperienceOrb.class, area).size();
        check(victim.hurt(hit, 2), "real hit before non-hero finisher");
        EchoExperienceSystem1211.afterDeath(victim, finisher, 5);
        check(EchoRelicProgress1211.experience(binding.relic()) == before, "assists are opt-in");
        TunerConfig.withTestValues(Map.of("assistXP", 1d), () -> {
            victim.invulnerableTime = 0;
            check(victim.hurt(hit, 2), "actual hit recorded before assist");
            EchoExperienceSystem1211.afterDeath(victim, finisher, 5);
            int assisted = level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT) ? 5 : 0;
            check(EchoRelicProgress1211.experience(binding.relic()) == before + assisted, "assist credits the participating relic once");
            victim.invulnerableTime = 0;
            check(victim.hurt(hit, 2), "real hit before direct kill");
            EchoExperienceSystem1211.afterDeath(victim, hit, 5);
            check(EchoRelicProgress1211.experience(binding.relic()) == before + assisted + 5, "killer never receives a second assist");
            check(level.getEntitiesOfClass(ExperienceOrb.class, area).size() == orbs, "observed XP never creates duplicate orbs");
        });
    }

    private static void equipRelic(EchoBindingSavedData1211.Binding binding, ItemStack relic) {
        binding.setRelic(relic);
    }

    /** Level up away from the WAIT anchor, then replace the relic before a delayed kill resolves. */
    private static void testReplacedSummonCredit(ServerLevel level, ServerPlayer owner,
            List<LivingEntity> fixtures, EchoBindingSavedData1211.Binding binding) {
        var hero = (JapaneseSamuraiEchoEntity1211)create(level, "echo_warrior:japanese_samurai_echo", fixtures);
        var relic = new ItemStack(BuiltInRegistries.ITEM.get(EchoWarrior1211.id("japanese_samurai_relic")));
        EchoRelicState1211.setActivityMode(relic, EchoRelicState1211.ActivityMode.WAIT);
        hero.setPos(8, 252, 8);
        level.getChunkAt(hero.blockPosition());
        UUID id = binding.summonerId();
        equipRelic(binding, relic);
        hero.bindTo(owner, id, binding.activate(owner.getUUID(), hero.getUUID(), level.dimension().location().toString(),
                hero.getX(), hero.getY(), hero.getZ(), hero.getHealth()));
        hero.applyRelicState(relic, true);
        check(level.addFreshEntity(hero), "load waiting samurai");
        hero.setHealth(8);
        float maximum = hero.getMaxHealth();
        var victim = create(level, "minecraft:husk", fixtures);
        victim.setPos(12, 252, 8);
        hero.setPos(11, 252, 8);
        hero.setTarget(victim);
        var hit = level.damageSources().mobAttack(hero);
        EchoExperienceSystem1211.afterDeath(create(level, "minecraft:husk", fixtures), hit, 17);
        check(EchoRelicProgress1211.level(EchoBindingSystem1211.relic(level, id)) == 2
                && hero.getMaxHealth() > maximum && close(hero.getHealth(), 8 + hero.getMaxHealth() - maximum),
                "level-up grants only the extra base health");
        check(hero.getTarget() == victim && saveEntity(level, hero).getDouble("ActivityAnchorX") == 8,
                "level-up keeps the combat target and original wait anchor");
        check(victim.hurt(hit, 2), "the outgoing hero really hit the victim before replacement");
        check(EchoBindingSystem1211.dismiss(level.getServer(), id), "dismiss the old generation");
        var next = (RomanLegionaryEchoEntity1211)create(level, "echo_warrior:roman_legionary_echo", fixtures);
        var fresh = new ItemStack(BuiltInRegistries.ITEM.get(EchoWarrior1211.id("roman_legionary_relic")));
        next.setPos(8, 252, 8);
        equipRelic(binding, fresh);
        var laurel = new ItemStack(ModContent1211.VICTORS_LAUREL_ACCESSORY);
        binding.setAccessories(List.of(laurel));
        next.bindTo(owner, id, binding.activate(owner.getUUID(), next.getUUID(), level.dimension().location().toString(),
                next.getX(), next.getY(), next.getZ(), next.getHealth()));
        next.applyRelicState(fresh, false);
        check(level.addFreshEntity(next), "load replacement with victory laurel");
        next.setHealth(10);
        EchoExperienceSystem1211.afterDeath(victim, level.damageSources().fall(), 5);
        EchoExperienceSystem1211.afterDeath(create(level, "minecraft:husk", fixtures), hit, 5);
        check(next.getHealth() == 10 && EchoRelicProgress1211.experience(EchoBindingSystem1211.relic(level, id)) == 0,
                "stale direct and environmental kills cannot pay the replacement or trigger its laurel");
        EchoExperienceSystem1211.afterDeath(create(level, "minecraft:husk", fixtures), level.damageSources().mobAttack(next), 5);
        check(next.getHealth() > 10 && EchoRelicProgress1211.experience(EchoBindingSystem1211.relic(level, id)) == 5,
                "the current generation still earns XP and victory healing");
        testEchoWearAndMending(level, fixtures, next, id);
        EchoWarrior1211.LOGGER.info("TUNER CREDIT SELFTEST PASSED wait=preserved health=delta stale=direct-environment laurel=isolated");
    }

    private static void testEchoWearAndMending(ServerLevel level, List<LivingEntity> fixtures,
            RomanLegionaryEchoEntity1211 next, UUID id) {
        java.util.function.IntFunction<ItemStack> gear = slot -> EchoBindingSystem1211.gear(level, id).get(slot - 8);
        var sword = new ItemStack(Items.DIAMOND_SWORD);
        var chest = new ItemStack(Items.DIAMOND_CHESTPLATE);
        var mending = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.MENDING);
        sword.enchant(mending, 1);
        chest.enchant(mending, 1);
        sword.setDamageValue(3);
        chest.setDamageValue(5);
        check(EchoBindingSystem1211.spendGear(level, next, 12, ItemStack.EMPTY, sword)
                && EchoBindingSystem1211.spendGear(level, next, 9, ItemStack.EMPTY, chest), "equip damaged Mending items");
        next.refreshGear();
        java.util.function.IntConsumer award = amount -> EchoExperienceSystem1211.afterDeath(
                create(level, "minecraft:husk", fixtures), level.damageSources().mobAttack(next), amount);
        award.accept(5);
        // 3 / 2 + 5 / 2 costs 3 XP, whichever item is repaired first.
        check(gear.apply(9).getDamageValue() == 0 && gear.apply(12).getDamageValue() == 0
                && EchoRelicProgress1211.experience(EchoBindingSystem1211.relic(level, id)) == 7,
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
        var unbreaking = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.UNBREAKING);
        protectedSword.enchant(unbreaking, 3);
        protectedChest.enchant(unbreaking, 3);
        check(EchoBindingSystem1211.spendGear(level, next, 12, gear.apply(12), protectedSword)
                && EchoBindingSystem1211.spendGear(level, next, 9, gear.apply(9), protectedChest), "equip Unbreaking");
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
                    && EchoRelicProgress1211.experience(EchoBindingSystem1211.relic(level, id)) == 9,
                    "disable Unbreaking and Mending together, keep original enchants and wear settings");
        } finally {
            EchoGearConfig.applyLocal(saved);
            next.refreshGear();
        }
        check(next.getMainHandItem().isEnchanted(), "enchantments return when re-enabled");
        award.accept(1);
        check(gear.apply(12).getDamageValue() + gear.apply(9).getDamageValue() == 4
                && EchoRelicProgress1211.experience(EchoBindingSystem1211.relic(level, id)) == 9,
                "one XP repairs two durability before leveling");
        var maxed = EchoBindingSystem1211.relic(level, id);
        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                maxed, tag -> tag.putInt("EchoWarriorLevel", EchoRelicProgress1211.maxLevel()));
        EchoBindingSystem1211.persistRelic(level, id, maxed);
        check(EchoRelicProgress1211.level(maxed) == EchoRelicProgress1211.maxLevel(), "Mending at level cap fixture");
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
        EchoWarrior1211.LOGGER.info("ECHO WEAR SELFTEST PASSED zero=true independent=true enchantments=toggle mending=split-cap");
    }

    private static void testLiveLegionArmor(ServerLevel level, List<LivingEntity> fixtures) throws ReflectiveOperationException {
        var roman = (RomanLegionaryEchoEntity1211)create(level, "echo_warrior:roman_legionary_echo", fixtures);
        ItemStack relic = new ItemStack(BuiltInRegistries.ITEM.get(EchoWarrior1211.id("roman_legionary_relic")));
        EchoRelicProgress1211.addExperience(relic, 11385);
        var until = RomanLegionaryEchoEntity1211.class.getDeclaredField("legionEnduresUntil");
        until.setAccessible(true);
        until.setLong(roman, level.getGameTime() + 100);
        roman.applyRelicState(relic, false);
        check(close(roman.getAttributeValue(Attributes.ARMOR), 30), "active level-100 Legion armor");
        EchoRelicProgress1211.addExperience(relic, 215);
        roman.applyRelicState(relic, false);
        check(close(roman.getAttributeValue(Attributes.ARMOR), 30.1), "level-up refreshes active armor above vanilla cap");
    }

    private static void testCurse(ServerLevel level, List<LivingEntity> fixtures) throws ReflectiveOperationException {
        var aztec = (AztecWarriorEchoEntity1211)create(level, "echo_warrior:aztec_warrior_echo", fixtures);
        LivingEntity target = create(level, "minecraft:zombie", fixtures);
        aztec.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 100));
        aztec.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100));
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1));
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100));
        target.setRemainingFireTicks(100);
        target.setTicksFrozen(100);
        EchoCombatState1211.of(target).restrictReach(level.getGameTime());
        check(aztec.curseEffectCount(target) == 4, "types counted once; fire, freeze and hidden reach excluded");
        target.getAttribute(Attributes.ARMOR).setBaseValue(30);
        target.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100));
        ItemStack relic = new ItemStack(BuiltInRegistries.ITEM.get(EchoWarrior1211.id("aztec_warrior_relic")));
        EchoRelicProgress1211.addExperience(relic, 11385);
        check(EchoRelicProgress1211.level(relic) == 100, "curse fixture level");
        var method = AztecWarriorEchoEntity1211.class.getDeclaredMethod("applyOffensiveCurse", ServerLevel.class, LivingEntity.class, ItemStack.class);
        method.setAccessible(true);
        target.setDeltaMovement(0.03, 0, -0.02);
        Vec3 beforeMotion = target.getDeltaMovement();
        float before = target.getHealth();
        method.invoke(aztec, level, target, relic);
        check(close(before - target.getHealth(), 6.4), "flat 8 magic bypasses armor, retains resistance");
        check(target.getDeltaMovement().equals(beforeMotion), "curse creates no extra knockback");
        LivingEntity witch = create(level, "minecraft:witch", fixtures);
        witch.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100));
        witch.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100));
        before = witch.getHealth();
        method.invoke(aztec, level, witch, relic);
        check(close(before - witch.getHealth(), 1.2), "curse respects the witch's native magic resistance");
    }

    private static void testReach(ServerLevel level, LivingEntity zombie, LivingEntity target) {
        zombie.setPos(0, 100, 0);
        target.setPos(1.1, 100, 0);
        Mob mob = (Mob)zombie;
        check(mob.isWithinMeleeAttackRange(target), "range fixture initially reachable");
        EchoCombatState1211.of(zombie).restrictReach(level.getGameTime());
        check(!mob.isWithinMeleeAttackRange(target), "80% external reach reduction");
        check(!EchoMeleeReach1211.allowsDamage(target, level.damageSources().mobAttack(mob)), "delayed hit guarded");
        target.setPos(0.5, 100, 0);
        check(mob.isWithinMeleeAttackRange(target), "body contact still permits melee");
        check(EchoMeleeReach1211.allowsDamage(target, level.damageSources().mobAttack(mob)), "contact is not invulnerability");
        check(!EchoCombatState1211.of(zombie).reachRestricted(level.getGameTime() + 40), "hidden effect expires at two seconds");
    }

    private static void testArrows(ServerLevel level, List<LivingEntity> fixtures, LivingEntity villager)
            throws ReflectiveOperationException {
        var archer = (EgyptianArcherEchoEntity1211)create(level, "echo_warrior:egyptian_archer_echo", fixtures);
        var type = BuiltInRegistries.ENTITY_TYPE.get(EchoWarrior1211.id("egyptian_archer_arrow"));
        var launchLevel = EgyptianArcherArrowEntity1211.class.getDeclaredField("launchLevel");
        launchLevel.setAccessible(true);
        for (int value : new int[]{100, 150}) {
            var arrow = (EgyptianArcherArrowEntity1211)type.create(level);
            try {
                arrow.configure(archer, EchoRelicState1211.EgyptianArrowMode.CONE, 10, false);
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
        var arrow = (EgyptianArcherArrowEntity1211)type.create(level);
        try {
            arrow.configure(archer, EchoRelicState1211.EgyptianArrowMode.LEAF, 10, false);
            archer.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(100);
            archer.discard();
            check(arrow.getOwner() == null, "leaf source removal fixture");
            LivingEntity target = create(level, "minecraft:zombie", fixtures);
            arrow.onHitEntity(new net.minecraft.world.phys.EntityHitResult(target));
            check(EchoCombatState1211.of(target).strongest(false, level.getGameTime()).damage() == 2,
                    "leaf uses launch attack, including after source unloading");
        } finally { arrow.discard(); }
    }

    private static CompoundTag saveEntity(ServerLevel level, LivingEntity entity) {
        return entity.saveWithoutId(new CompoundTag());
    }
    private static void loadEntity(ServerLevel level, LivingEntity entity, CompoundTag tag) {
        entity.load(tag);
    }

    static LivingEntity create(ServerLevel level, String id, List<LivingEntity> fixtures) {
        var type = BuiltInRegistries.ENTITY_TYPE.get(net.minecraft.resources.ResourceLocation.parse(id));
        var entity = (LivingEntity)type.create(level);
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
