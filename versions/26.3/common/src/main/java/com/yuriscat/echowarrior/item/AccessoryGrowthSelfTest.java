package com.yuriscat.echowarrior.item;

import com.yuriscat.echowarrior.EchoWarrior;
import com.yuriscat.echowarrior.ModEffects;
import com.yuriscat.echowarrior.ModItems;
import com.yuriscat.echowarrior.ModTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import com.yuriscat.echowarrior.ModDamageTypes;
import com.yuriscat.echowarrior.binding.EchoBindingSystem;
import com.yuriscat.echowarrior.entity.SkillUpdateSelfTest;
import com.yuriscat.echowarrior.integration.mobenchants.MobEnchantSelfTest;
import com.yuriscat.echowarrior.entity.EchoWarriorEntity;
import com.yuriscat.echowarrior.menu.SummonerMenu;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Real registered attributes, damage hooks, periodic healing and dismissed menu previews. */
public final class AccessoryGrowthSelfTest {
    private AccessoryGrowthSelfTest() { }

    public static void run(ServerLevel level) {
        List<LivingEntity> fixtures = new ArrayList<>();
        try {
            for (String hero : new String[]{"roman_legionary", "aztec_warrior", "egyptian_archer", "guandao_warrior", "japanese_samurai"}) {
                EchoWarriorEntity echo = (EchoWarriorEntity)create(level, "echo_warrior:" + hero + "_echo", fixtures);
                LivingEntity living = echo.livingEntity();
                double startHealth = living.getAttributeBaseValue(Attributes.MAX_HEALTH);
                double startAttack = living.getAttributeBaseValue(Attributes.ATTACK_DAMAGE);
                for (int lv : new int[]{1, 30, 100}) {
                    double h = startHealth * (1 + (lv - 1) / 29.0);
                    double a = startAttack * (1 + (lv - 1) / 29.0);
                    living.getAttribute(Attributes.MAX_HEALTH).setBaseValue(h);
                    living.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(a);
                    living.setHealth(7);
                    List<ItemStack> tank = items("heart_sprout_amber", "feast_ham", "peacemaker", "fractured_crystal_blade");
                    EchoAccessorySystem.apply(echo, tank);
                    check(close(living.getMaxHealth(), h * 2.15), hero + " level " + lv + " additive health");
                    check(close(living.getAttributeValue(Attributes.ATTACK_DAMAGE), a), "opposite attack percentages cancel");
                    EchoAccessorySystem.apply(echo, tank);
                    check(close(living.getMaxHealth(), h * 2.15) && close(living.getHealth(), 7), "reapply neither compounds nor heals");
                    List<ItemStack> offense = items("battle_worn_whetstone", "mountain_burden_blade", "fractured_crystal_blade",
                            "twin_oath_badge", "battle_blindfold", "memory_ritual_knife");
                    EchoAccessorySystem.apply(echo, offense);
                    check(close(living.getAttributeValue(Attributes.ATTACK_DAMAGE), a * 2.6), "six distinct attack bonuses add");
                    EchoAccessorySystem.apply(echo, items("hollow_bird_bone"));
                    check(close(living.getMaxHealth(), h * 0.75), "negative health scales");
                    EchoAccessorySystem.apply(echo, List.of());
                    check(close(living.getMaxHealth(), h) && close(living.getAttributeValue(Attributes.ATTACK_DAMAGE), a)
                            && close(living.getHealth(), 7), "unequip restores base without healing");
                    EchoAccessorySystem.apply(echo, tank);
                    living.setHealth(living.getMaxHealth());
                    EchoAccessorySystem.apply(echo, List.of());
                    check(close(living.getHealth(), h), "removing health clamps to new maximum");
                }
            }
            testComposition(level, fixtures);
            testHealing(level, fixtures);
            testNaturalHealingFuel(level, fixtures);
            testMenu(level);
            testVikingRecipes(level);
            testVikingAccessories(level, fixtures);
            EchoWarrior.LOGGER.info("ACCESSORY GROWTH SELFTEST PASSED heroes=5 levels=1,30,100 stacking=additive healing=fractional windows=preserved menu=preview formation=30pct");
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Accessory fixture reflection failed", ex);
        } finally {
            for (LivingEntity fixture : fixtures) fixture.discard();
        }
    }

    private static void testNaturalHealingFuel(ServerLevel level, List<LivingEntity> fixtures) throws ReflectiveOperationException {
        record Recovery(float missing, int fuelAfter, double debtAfter, boolean healed) {}
        var recoveries = List.of(
                new Recovery(0, 3, 0, false),
                new Recovery(0.25F, 3, 0.34, true),
                new Recovery(0.5F, 2, 0.02, true),
                new Recovery(1, 1, 0.38, true),
                new Recovery(0.5F, 1, 0.38, false), // Only 0.62 fuel is spendable.
                new Recovery(0.25F, 1, 0.72, true));
        var owner = player(level);
        for (EchoHeroType type : EchoHeroType.values()) {
            var living = create(level, "echo_warrior:" + type.id() + "_echo", fixtures);
            var relic = item(type.id() + "_relic");
            CustomData.update(DataComponents.CUSTOM_DATA, relic, tag -> tag.putInt("EchoWarriorTraitMask", EchoTrait.LAZY.mask()));
            var stack = summoner(items("viking_antler_comb"), relic);
            var binding = EchoBindingSystem.registerOrSynchronize(level, stack);
            ((EchoWarriorEntity)living).bindTo(owner, binding.summonerId());
            var tick = living.getClass().getDeclaredMethod("tickNaturalHealing", ServerLevel.class, ItemStack.class);
            var lastHeal = living.getClass().getDeclaredField("lastNaturalHealAt");
            tick.setAccessible(true);
            lastHeal.setAccessible(true);
            living.tickCount = 200;
            float max = living.getMaxHealth();
            long now = level.getGameTime();
            living.setHealth(max - 0.25F);
            lastHeal.setLong(living, now - 40);
            tick.invoke(living, level, relic);
            check(living.getHealth() == max - 0.25F && lastHeal.getLong(living) == now - 40,
                    type.id() + " cannot heal on empty fuel");
            SummonerFuel.setAmount(binding.summonerState(), 3);
            for (var sample : recoveries) {
                living.setHealth(max - sample.missing());
                lastHeal.setLong(living, now - 40);
                tick.invoke(living, level, relic);
                var ledger = binding.summonerState();
                double debt = ledger.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag()
                        .getDoubleOr("EchoWarriorFuelFraction", 0);
                check(living.getHealth() == (sample.healed() ? max : max - sample.missing())
                        && lastHeal.getLong(living) == (sample.healed() ? now : now - 40)
                        && SummonerFuel.amount(ledger) == sample.fuelAfter() && close(debt, sample.debtAfter()),
                        type.id() + " natural recovery " + sample + ", fuel=" + SummonerFuel.amount(ledger) + " debt=" + debt);
            }
            // An ordinary one-point recovery costs exactly two fuel, even with a larger injury.
            var bareStack = summoner(List.of(), item(type.id() + "_relic"));
            SummonerFuel.setAmount(bareStack, 2);
            var bare = EchoBindingSystem.registerOrSynchronize(level, bareStack);
            ((EchoWarriorEntity)living).bindTo(owner, bare.summonerId());
            living.setHealth(max - 2);
            lastHeal.setLong(living, now - 40);
            tick.invoke(living, level, TestEchoSummonerItem.relicStack(bare.summonerState()));
            check(living.getHealth() == max - 1 && SummonerFuel.amount(bare.summonerState()) == 0,
                    type.id() + " one-point recovery spends exact balance");
        }
        EchoWarrior.LOGGER.info("NATURAL HEALING FUEL SELFTEST PASSED heroes=6 hp=0/0.25/0.5/1 lazy+comb=1.36 insufficient=paused");
    }

    private static void testVikingRecipes(ServerLevel level) {
        Item empty = Items.AIR, craft = ModItems.CRAFT_LEGACY, courage = ModItems.COURAGE_LEGACY, fortitude = ModItems.FORTITUDE_LEGACY;
        Item gold = Items.GOLD_INGOT, nugget = Items.GOLD_NUGGET, iron = Items.IRON_INGOT, bone = Items.BONE;
        checkRecipe(level, ModItems.VIKING_OATH_ARM_RING_ACCESSORY, nugget, craft, nugget, courage, empty, courage, gold, gold, gold);
        checkRecipe(level, ModItems.VIKING_THORS_HAMMER_ACCESSORY, courage, Items.LIGHTNING_ROD.weathering().unaffected(), courage, empty, iron, empty, empty, iron, empty);
        checkRecipe(level, ModItems.VIKING_CLOAK_PIN_ACCESSORY, empty, iron, empty, iron, craft, iron, empty, Items.IRON_NUGGET, empty);
        checkRecipe(level, ModItems.VIKING_TORTOISE_BROOCH_ACCESSORY, empty, empty, empty, fortitude, craft, fortitude, gold, gold, gold);
        checkRecipe(level, ModItems.VIKING_ANTLER_COMB_ACCESSORY, empty, empty, empty, bone, craft, bone, bone, bone, bone);
    }

    private static void checkRecipe(ServerLevel level, EchoAccessoryItem expected, Item... slots) {
        var input = CraftingInput.of(3, 3, java.util.Arrays.stream(slots).map(item -> item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item)).toList());
        var recipe = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
        var result = recipe.value().assemble(input);
        var recyclerTag = switch (expected.type().rarity()) {
            case COMMON -> ModTags.RECYCLER_ACCESSORY_COMMON;
            case UNCOMMON -> ModTags.RECYCLER_ACCESSORY_UNCOMMON;
            case RARE -> ModTags.RECYCLER_ACCESSORY_RARE;
            default -> throw new AssertionError(expected);
        };
        check(result.is(expected) && result.getCount() == 1 && result.is(ModTags.SUMMONER_ACCESSORIES) && result.is(recyclerTag), "craft/equip/recycle " + expected);
    }

    private static void testVikingAccessories(ServerLevel level, List<LivingEntity> fixtures) {
        var equipment = items("viking_oath_arm_ring", "viking_thors_hammer", "viking_cloak_pin", "viking_tortoise_brooch", "viking_antler_comb");
        var relic = item("viking_berserker_relic");
        var summoner = summoner(equipment, relic);
        SummonerFuel.setAmount(summoner, 100);
        var binding = EchoBindingSystem.registerOrSynchronize(level, summoner);
        var player = player(level);
        var mob = (net.minecraft.world.entity.Mob)create(level, "echo_warrior:viking_berserker_echo", fixtures);
        var echo = (EchoWarriorEntity)mob;
        echo.bindTo(player, binding.summonerId());
        echo.setBindingGeneration(EchoBindingSystem.activate(level, summoner, player, mob));
        EchoAccessorySystem.apply(echo);
        check(close(mob.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0.55), "cloak adds 30 points");
        check(SummonerFuel.summonCost(relic, equipment) == 80 && close(SummonerFuel.healCost(relic, equipment), 1.6), "comb cost and fractions");
        check(SummonerFuel.summonCost(relic, List.of()) == 100, "comb unequipped");
        long now = level.getGameTime();
        check(mob.hurtServer(level, level.damageSources().generic(), 2), "brooch trigger hit");
        var resistance = mob.getEffect(net.minecraft.world.effect.MobEffects.RESISTANCE);
        check(resistance != null && resistance.getDuration() == 60 && resistance.getAmplifier() == 1 && binding.broochReady() == now + 240, "brooch duration and cooldown");
        mob.removeEffect(net.minecraft.world.effect.MobEffects.RESISTANCE);
        mob.damageCooldownTime = 0;
        mob.hurtServer(level, level.damageSources().generic(), 2);
        check(!mob.hasEffect(net.minecraft.world.effect.MobEffects.RESISTANCE), "brooch cannot refresh during cooldown");

        double y = level.getMaxY() - 8;
        mob.setPos(1, y, 1);
        var primary = create(level, "minecraft:creeper", fixtures);
        primary.setPos(2, y, 1);
        level.getChunkAt(primary.blockPosition());
        check(level.addFreshEntity(mob) && level.addFreshEntity(primary), "place arc caster and primary");
        mob.setTarget(primary);
        primary.hurtServer(level, level.damageSources().playerAttack(player), 1);
        primary.damageCooldownTime = 0;
        float before = primary.getHealth();
        var direct = level.damageSources().mobAttack(mob);
        check(primary.hurtServer(level, direct, 2) && close(before - primary.getHealth(), 2.6), "oath multiplies actual damage to owner target");
        VikingAccessoryCombat.flushLightning(level);
        check(binding.hammerReady() == 0, "single target does not consume hammer cooldown");
        var chain = new ArrayList<LivingEntity>();
        for (int i = 1; i <= 5; i++) {
            var target = create(level, "minecraft:creeper", fixtures);
            target.setPos(2 + 3 * i, y, 1);
            level.getChunkAt(target.blockPosition());
            check(level.addFreshEntity(target), "place arc target");
            chain.add(target);
        }
        var bystander = create(level, "minecraft:cow", fixtures);
        bystander.setPos(3, y, 1);
        check(level.addFreshEntity(bystander), "place passive bystander");
        primary.damageCooldownTime = 0;
        primary.hurtServer(level, direct, 1);
        // An area hit made after the primary must share its failed roll.
        chain.get(0).hurtServer(level, direct, 1);
        long failedSeed = 0;
        while (true) {
            mob.getRandom().setSeed(failedSeed);
            if (mob.getRandom().nextFloat() >= 0.25F && mob.getRandom().nextFloat() < 0.25F) break;
            failedSeed++;
        }
        mob.getRandom().setSeed(failedSeed);
        VikingAccessoryCombat.flushLightning(level);
        check(binding.hammerReady() == 0, "a sweep cannot reroll for each victim");
        chain.get(0).setHealth(chain.get(0).getMaxHealth());
        primary.damageCooldownTime = 0;
        primary.hurtServer(level, direct, 1);
        before = primary.getHealth();
        long seed = 0;
        do { mob.getRandom().setSeed(seed++); } while (mob.getRandom().nextFloat() >= 0.25F);
        mob.getRandom().setSeed(seed - 1);
        VikingAccessoryCombat.flushLightning(level);
        float arcDamage = (float)mob.getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.30F;
        for (int tick = 0; tick <= 25; tick++) {
            if (tick == 6) {
                // Exchange the next two creepers after the first hop to check live targeting.
                chain.get(1).setPos(11, y, 1);
                chain.get(2).setPos(8, y, 1);
                java.util.Collections.swap(chain, 1, 2);
            }
            VikingAccessoryCombat.advanceLightning(level, now + tick);
            for (int i = 0; i < chain.size(); i++) {
                var target = chain.get(i);
                float expected = i < Math.min(4, tick / 5) ? arcDamage : 0;
                check(close(target.getMaxHealth() - target.getHealth(), expected), "hammer damage at tick " + tick + " target " + i);
            }
        }
        check(close(before, primary.getHealth()) && close(bystander.getHealth(), bystander.getMaxHealth())
                && binding.hammerReady() == now + 60, "hammer excludes origin and passive mobs and has one cooldown");
        player.setPos(8.5, y, 8.5);
        player.setYRot(0);
        var floor = net.minecraft.core.BlockPos.containing(8.5, y - 1, 10.5);
        var previousFloor = level.getBlockState(floor);
        try {
            level.setBlockAndUpdate(floor, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            MobEnchantSelfTest.verify(mob, player);
            check(TestEchoSummonerItem.dismissBoundSpirit(player, summoner) && mob.isRemoved(), "dismiss during active hammer cooldown");
            check(TestEchoSummonerItem.summonFromMenu(player, summoner) == TestEchoSummonerItem.SummonResult.SUMMONED,
                    "resummon through the normal fuel and spawn checks");
            var next = (net.minecraft.world.entity.Mob)EchoBindingSystem.findLoadedSpirit(level.getServer(), binding.summonerId());
            check(next != null && !next.getUUID().equals(mob.getUUID()) && binding.hammerReady() == now + 60,
                    "new Viking retains original hammer deadline");
            MobEnchantSelfTest.verifyResummoned(next);
            next.setPos(1, y, 1);
            next.setTarget(primary);
            primary.damageCooldownTime = 0;
            check(primary.hurtServer(level, level.damageSources().mobAttack(next), 1), "new Viking hits during cooldown");
            next.getRandom().setSeed(seed - 1);
            chain.getFirst().damageCooldownTime = 0;
            float health = chain.getFirst().getHealth();
            VikingAccessoryCombat.flushLightning(level);
            VikingAccessoryCombat.advanceLightning(level, now + 5);
            check(chain.getFirst().getHealth() == health, "resummoning cannot trigger another arc during cooldown");
        } finally {
            EchoBindingSystem.dismiss(level.getServer(), binding.summonerId(), "selftest");
            level.setBlockAndUpdate(floor, previousFloor);
        }
        EchoWarrior.LOGGER.info("VIKING ACCESSORIES SELFTEST PASSED");
    }

    private static void testComposition(ServerLevel level, List<LivingEntity> fixtures) {
        EchoWarriorEntity echo = (EchoWarriorEntity)create(level, "echo_warrior:roman_legionary_echo", fixtures);
        var living = echo.livingEntity();
        var attack = living.getAttribute(Attributes.ATTACK_DAMAGE);
        attack.setBaseValue(10);
        attack.addTransientModifier(new AttributeModifier(EchoWarrior.id("accessory_test_flat"), 5, AttributeModifier.Operation.ADD_VALUE));
        EchoAccessorySystem.apply(echo, items("battle_worn_whetstone"));
        check(close(attack.getValue(), 17), "accessory uses base, not another modifier's additive bonus");
        living.addEffect(new MobEffectInstance(ModEffects.WEAPONS_RAISED, 100));
        check(close(attack.getValue(), 22.1), "new formation includes accessory and other flat attack");
        EchoAccessorySystem.apply(echo, items("battle_worn_whetstone"));
        check(close(attack.getValue(), 22.1), "reapply under formation does not feed back");
        living.removeEffect(ModEffects.WEAPONS_RAISED);
        check(close(attack.getValue(), 17), "formation removal keeps accessory");
        SimpleContainer contents = new SimpleContainer(6);
        contents.setItem(0, item("battle_blindfold_accessory"));
        contents.setItem(1, item("hawkeye_lens_accessory"));
        check(close(EchoAccessorySystem.proactiveRange(contents, 16, false), 4), "rejected lens rule change remains rejected");
        EchoAccessorySystem.apply(echo, items("fractured_crystal_blade"));
        check(close(living.getAttributeValue(Attributes.ARMOR), 2), "crystal retains fixed -6 armor");
    }

    private static void testHealing(ServerLevel level, List<LivingEntity> fixtures) throws ReflectiveOperationException {
        EchoWarriorEntity echo = (EchoWarriorEntity)create(level, "echo_warrior:roman_legionary_echo", fixtures);
        LivingEntity living = echo.livingEntity();
        var player = player(level);
        ItemStack summoner = summoner(items("blood_pact_fang", "sunwheel_garland", "moondew_bottle"), item("roman_legionary_relic"));
        var binding = EchoBindingSystem.registerOrSynchronize(level, summoner);
        echo.bindTo(player, binding.summonerId());
        living.getAttribute(Attributes.MAX_HEALTH).setBaseValue(132.41379310344828);
        EchoAccessorySystem.apply(echo, items("heart_sprout_amber", "feast_ham", "peacemaker"));
        check(close(living.getMaxHealth(), 284.6896551724138), "healing fixture maximum");
        LivingEntity target = create(level, "minecraft:zombie", fixtures);
        living.setPos(0, 100, 0); target.setPos(1, 100, 0);
        living.setHealth(10);
        long seed = 0;
        for (; seed < 100000; seed++) {
            living.getRandom().setSeed(seed);
            if (living.getRandom().nextFloat() < 0.30F) break;
        }
        check(seed < 100000, "deterministic successful roll found");
        living.getRandom().setSeed(seed);
        var source = level.damageSources().mobAttack(living);
        check(target.hurtServer(level, source, 1), "real direct damage accepted");
        check(close(living.getHealth(), 26.23448275862069), "real damage hook heals using final max health");
        EchoAccessorySystem.afterDamage(target, source, 1, 1, false);
        check(close(living.getHealth(), 26.23448275862069), "same attack window does not heal twice");

        // A distinct projectile is a fresh window, but excluded/blocked/zero damage must not consume it.
        var arrow = (net.minecraft.world.entity.projectile.Projectile)BuiltInRegistries.ENTITY_TYPE
                .getValue(net.minecraft.resources.Identifier.parse("minecraft:arrow"))
                .create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        arrow.setOwner(living);
        var arrowSource = level.damageSources().arrow((net.minecraft.world.entity.projectile.arrow.Arrow)arrow, living);
        float before = living.getHealth();
        living.getRandom().setSeed(seed);
        EchoAccessorySystem.afterDamage(target, arrowSource, 1, 1, true);
        EchoAccessorySystem.afterDamage(target, arrowSource, 0, 0, false);
        EchoAccessorySystem.afterDamage(target, ModDamageTypes.source(level, ModDamageTypes.BLEEDING, arrow, living), 1, 1, false);
        check(close(living.getHealth(), before), "blocked, zero and bleeding do not heal");
        EchoAccessorySystem.afterDamage(target, arrowSource, 1, 1, false);
        check(close(living.getHealth(), before + 16.23448275862069), "eligible distinct projectile heals independently");
        arrow.discard();

        long due = Math.floorMod(living.getUUID().getLeastSignificantBits(), 50L);
        List<ItemStack> both = items("sunwheel_garland", "moondew_bottle");
        living.setHealth(10);
        EchoAccessorySystem.tickPeriodicHealing(level, living, both, due + 1, 0);
        check(close(living.getHealth(), 10), "periodic interval retained");
        EchoAccessorySystem.tickPeriodicHealing(level, living, items("moondew_bottle"), due, 0);
        EchoAccessorySystem.tickPeriodicHealing(level, living, items("sunwheel_garland"), due, 13000);
        check(close(living.getHealth(), 10), "wrong time never heals");
        EchoAccessorySystem.tickPeriodicHealing(level, living, both, due, 0);
        check(close(living.getHealth(), 13.846896551724139), "day uses final max health and heals only once");
        EchoAccessorySystem.tickPeriodicHealing(level, living, both, due + 50, 13000);
        check(close(living.getHealth(), 17.693793103448278), "night heals once with fractional precision");
        var nether = level.getServer().getLevel(net.minecraft.world.level.Level.NETHER);
        check(nether != null, "nether fixture available");
        EchoAccessorySystem.tickPeriodicHealing(nether, living, both, due + 100, 0);
        check(close(living.getHealth(), 17.693793103448278), "dimension without skylight does not heal");
        living.setHealth(living.getMaxHealth() - 0.25F);
        EchoAccessorySystem.tickPeriodicHealing(level, living, both, due, 0);
        check(close(living.getHealth(), living.getMaxHealth()), "periodic recovery clamps at full health");
    }

    private static void testMenu(ServerLevel level) {
        var player = player(level);
        ItemStack relic = item("roman_legionary_relic");
        EchoRelicState.ensureInitialized(relic, player.getRandom(), level.getGameTime());
        EchoRelicProgress.addExperience(relic, 1305);
        ItemStack summoner = summoner(items("heart_sprout_amber", "feast_ham", "peacemaker", "battle_worn_whetstone"), relic);
        player.getInventory().setItem(0, summoner);
        var menu = new SummonerMenu(91, player.getInventory(), 0);
        player.containerMenu = menu;
        menu.broadcastChanges();
        check(menu.spiritMaximumHealth() == 1290, "dismissed menu previews 60 times 2.15");
        double expectedAttack = EchoRelicState.attackDamage(relic) * 0.8;
        check(menu.spiritAttackDamage() == Math.round(expectedAttack * 10), "dismissed attack preview adds positive and negative percentages");
        check(close(menu.skillAttackDamage(), expectedAttack), "new skill tooltip uses accessory-adjusted preview");
        menu.removed(player);
    }

    private static ServerPlayer player(ServerLevel level) {
        return SkillUpdateSelfTest.testPlayer(level, "AccessoryTest");
    }
    private static ItemStack summoner(List<ItemStack> accessories, ItemStack relic) {
        ItemStack result = item("test_echo_summoner");
        var slots = new ArrayList<ItemStack>();
        for (int i = 0; i < 8; i++) slots.add(i < accessories.size() ? accessories.get(i).copy() : ItemStack.EMPTY);
        slots.set(7, relic.copy());
        result.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(slots));
        return result;
    }
    private static ItemStack item(String path) { return new ItemStack(BuiltInRegistries.ITEM.getValue(EchoWarrior.id(path))); }
    private static List<ItemStack> items(String... names) {
        return java.util.Arrays.stream(names).map(name -> item(name + "_accessory")).toList();
    }
    private static LivingEntity create(ServerLevel level, String id, List<LivingEntity> fixtures) {
        var result = (LivingEntity)BuiltInRegistries.ENTITY_TYPE.getValue(net.minecraft.resources.Identifier.parse(id))
                .create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        check(result != null, "registered entity " + id);
        fixtures.add(result);
        return result;
    }
    private static boolean close(double a, double b) { return Math.abs(a - b) < 0.0001; }
    private static void check(boolean ok, String message) {
        if (!ok) throw new IllegalStateException("Accessory growth: " + message);
    }
}
