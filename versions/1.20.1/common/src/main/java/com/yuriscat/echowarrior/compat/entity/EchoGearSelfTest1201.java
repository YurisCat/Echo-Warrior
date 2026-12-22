package com.yuriscat.echowarrior.compat.entity;

import com.yuriscat.echowarrior.compat.EchoHeroType1201;
import com.yuriscat.echowarrior.compat.EchoWarrior1201;
import com.yuriscat.echowarrior.compat.ModContent1201;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSavedData1201;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSavedData1201.Binding;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSystem1201;
import com.yuriscat.echowarrior.compat.item.EchoGear1201;
import com.yuriscat.echowarrior.compat.item.EchoRelicState1201;
import com.yuriscat.echowarrior.compat.item.SummonerData1201;
import com.yuriscat.echowarrior.compat.mixin.EchoGearInvoker1201;
import com.yuriscat.echowarrior.item.EchoGearConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.EntityHitResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.yuriscat.echowarrior.compat.entity.SkillUpdateSelfTest1201.create;

/** Packaged-server checks: exercise vanilla's real equipment diff, including the removed copy. */
final class EchoGearSelfTest1201 {
    private EchoGearSelfTest1201() {}

    static void run(ServerLevel level, ServerPlayer owner, List<LivingEntity> fixtures) {
        var data = EchoBindingSavedData1201.get(level.getServer());
        var previous = EchoGearConfig.get();
        try {
            defaults();
            for (var type : EchoHeroType1201.values()) {
                var binding = data.register(new ItemStack(ModContent1201.ECHO_SUMMONER));
                try {
                    var echo = (EchoWarriorEntity1201)create(level, "echo_warrior:" + type.id() + "_echo", fixtures);
                    var slots = new ArrayList<>(binding.contents());
                    var relic = new ItemStack(ModContent1201.relic(type));
                    if (type == EchoHeroType1201.EGYPTIAN_ARCHER
                            && EchoRelicState1201.skillEnabled(relic, EgyptianArcherEchoEntity1201.SKILL_CHARIOT_VOLLEY))
                        EchoRelicState1201.toggleSkill(relic, EgyptianArcherEchoEntity1201.SKILL_CHARIOT_VOLLEY);
                    slots.set(SummonerData1201.RELIC_SLOT, relic);
                    check(binding.commitContents(binding.stateRevision(), slots), "relic");
                    echo.bindTo(owner, binding.summonerId());
                    echo.setBindingGeneration(binding.activate(owner.getUUID(), echo.livingEntity().getUUID(),
                            EchoBindingSystem1201.snapshot(echo)));
                    check(binding.matches(echo.livingEntity().getUUID(), echo.getBindingGeneration()), "live generation " + type.id());
                    echo.applyBindingState(binding, true);
                    inheritance(level, binding, echo, fixtures);
                    if (echo instanceof RomanLegionaryEchoEntity1201 roman) {
                        melee(level, binding, roman, fixtures);
                        fantasy(level, binding, roman, fixtures);
                    } else if (echo instanceof EgyptianArcherEchoEntity1201 archer) {
                        bow(level, binding, archer, fixtures);
                    }
                } finally { data.remove(binding.summonerId()); }
            }
            var control = create(level, "minecraft:husk", fixtures);
            double armor = control.getAttributeValue(Attributes.ARMOR);
            control.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
            scan(control);
            equal(control.getAttributeValue(Attributes.ARMOR), armor + 8, "vanilla mob gains full armor");
            control.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
            scan(control);
            equal(control.getAttributeValue(Attributes.ARMOR), armor, "vanilla mob removes full armor");
            EchoWarrior1201.LOGGER.info("SUMMONER GEAR SELFTEST PASSED heroes=6 equipmentDiff=real mobControl=full nbt=health wear=atomic");
        } finally { EchoGearConfig.applyLocal(previous); }
    }

    private static void defaults() { EchoGearConfig.applyLocal(new EchoGearConfig.Settings(Map.of())); }
    private static void scan(LivingEntity mob) { ((EchoGearInvoker1201)mob).echoWarrior1201$detectEquipmentUpdates(); }
    private static void equip(Binding binding, EchoWarriorEntity1201 echo, ItemStack chest, ItemStack weapon) {
        equip(binding, echo, List.of(ItemStack.EMPTY, chest, ItemStack.EMPTY, ItemStack.EMPTY, weapon));
    }
    private static void equip(Binding binding, EchoWarriorEntity1201 echo, List<ItemStack> gear) {
        var slots = new ArrayList<>(binding.contents());
        for (int i = 0; i < gear.size(); i++) slots.set(EchoGear1201.START + i, gear.get(i));
        check(binding.commitEquipment(binding.stateRevision(), slots), "gear commit " + gear);
        echo.refreshGear();
        scan(echo.livingEntity());
    }

    private static void inheritance(ServerLevel level, Binding binding, EchoWarriorEntity1201 echo, List<LivingEntity> fixtures) {
        var mob = echo.livingEntity();
        double armor = mob.getAttributeValue(Attributes.ARMOR), attack = mob.getAttributeValue(Attributes.ATTACK_DAMAGE);
        var plate = new ItemStack(Items.DIAMOND_CHESTPLATE);
        var sword = new ItemStack(Items.DIAMOND_SWORD);
        equip(binding, echo, plate, sword);
        var label = echo.heroType().id();
        for (int tick = 0; tick < 3; tick++) {
            echo.refreshGear();
            scan(mob);
            equal(mob.getAttributeValue(Attributes.ARMOR), armor + 4, label + " armor once");
            equal(mob.getAttributeValue(Attributes.ATTACK_DAMAGE), attack + (echo instanceof EgyptianArcherEchoEntity1201 ? 0 : 3),
                    label + " weapon once");
            equal(echo.weaponRate(), 1, label + " sword speed");
        }
        if (echo instanceof EgyptianArcherEchoEntity1201) {
            equal(echo.gearState().archerBonus(false), 3, "archer melee weapon");
            equal(echo.gearState().archerBonus(true), 0, "archer bow unaffected by sword");
        }
        CompoundTag stored = mob.saveWithoutId(new CompoundTag());
        for (String key : List.of("ArmorItems", "HandItems")) for (var tag : stored.getList(key, 10))
            check(!((CompoundTag)tag).contains("id"), "no second inventory in mob NBT");
        var chest = mob.getItemBySlot(EquipmentSlot.CHEST);
        long revision = binding.stateRevision();
        var custom = new AttributeModifier(UUID.randomUUID(), "view", 18, AttributeModifier.Operation.ADDITION);
        chest.addAttributeModifier(Attributes.ARMOR, custom, EquipmentSlot.CHEST);
        scan(mob);
        echo.flushGear();
        check(binding.stateRevision() == revision, "modifier-only callback leaves real item alone");
        equal(mob.getAttributeValue(Attributes.ARMOR), armor + 4, label + " rewritten view");
        mob.getAttribute(Attributes.ARMOR).addTransientModifier(custom);
        mob.getMainHandItem().setDamageValue(1);
        chest.setDamageValue(2);
        EchoBindingSystem1201.track(echo); // A same-tick migration must flush both views before replacement.
        check(binding.stateRevision() == revision + 1 && binding.gear().get(4).getDamageValue() == 1
                && binding.gear().get(1).getDamageValue() == 2, "one revision per combined cost");
        check(!binding.gear().get(1).getOrCreateTag().contains("AttributeModifiers"), "rewritten view never leaks to NBT");
        equip(binding, echo, ItemStack.EMPTY, ItemStack.EMPTY);
        equal(mob.getAttributeValue(Attributes.ARMOR), armor + 18, "unrelated modifier survives copy removal");
        mob.getAttribute(Attributes.ARMOR).removeModifier(custom.getId());
        equal(mob.getAttributeValue(Attributes.ARMOR), armor, label + " remove armor");
        equal(mob.getAttributeValue(Attributes.ATTACK_DAMAGE), attack, label + " remove weapon");
        var health = new ItemStack(Items.IRON_CHESTPLATE);
        health.addAttributeModifier(Attributes.MAX_HEALTH,
                new AttributeModifier(UUID.randomUUID(), "hearts", 16, AttributeModifier.Operation.ADDITION), EquipmentSlot.CHEST);
        float base = mob.getMaxHealth();
        equip(binding, echo, health, ItemStack.EMPTY);
        equal(mob.getMaxHealth(), base + 8, "maximum health gear");
        mob.setHealth(base + 6);
        var restored = create(level, "echo_warrior:" + label + "_echo", fixtures);
        restored.load(mob.saveWithoutId(new CompoundTag()));
        equal(restored.getHealth(), base + 6, label + " chunk reload preserves injured health above base");
        equip(binding, echo, ItemStack.EMPTY, ItemStack.EMPTY);
        equal(mob.getHealth(), base, "unequip clamps health");
    }

    private static void melee(ServerLevel level, Binding binding, RomanLegionaryEchoEntity1201 hero, List<LivingEntity> fixtures) {
        var state = hero.gearState();
        double rawAttack = hero.getAttributeValue(Attributes.ATTACK_DAMAGE);
        double rawArmor = hero.getAttributeValue(Attributes.ARMOR);
        var compound = new ItemStack(Items.IRON_SWORD);
        compound.addAttributeModifier(Attributes.ATTACK_DAMAGE,
                new AttributeModifier(UUID.randomUUID(), "flat", 4, AttributeModifier.Operation.ADDITION), EquipmentSlot.MAINHAND);
        compound.addAttributeModifier(Attributes.ATTACK_DAMAGE,
                new AttributeModifier(UUID.randomUUID(), "base", 0.5, AttributeModifier.Operation.MULTIPLY_BASE), EquipmentSlot.MAINHAND);
        equal(EchoGear1201.extra(compound, Attributes.ATTACK_DAMAGE, 10, EquipmentSlot.MAINHAND), 9, "flat and multiply-base modifiers");
        var adjusted = new ItemStack(Items.IRON_SWORD);
        adjusted.addAttributeModifier(Attributes.ATTACK_DAMAGE,
                new AttributeModifier(UUID.randomUUID(), "test-power", 8, AttributeModifier.Operation.ADDITION), EquipmentSlot.MAINHAND);
        adjusted.addAttributeModifier(Attributes.ATTACK_SPEED,
                new AttributeModifier(UUID.randomUUID(), "test-speed", -3.2, AttributeModifier.Operation.ADDITION), EquipmentSlot.MAINHAND);
        equip(binding, hero, new ItemStack(Items.DIAMOND_CHESTPLATE), adjusted);
        equal(hero.weaponRate(), 0.75, "0.8 weapon at 50% speed inheritance");
        equal(hero.getAttributeValue(Attributes.ATTACK_DAMAGE), rawAttack + 4, "custom weapon");
        EchoGearConfig.applyLocal(new EchoGearConfig.Settings(Map.of("armorInheritance", 25.0,
                "weaponDamageInheritance", 75.0, "weaponSpeedInheritance", 100.0)));
        state.beforeTick();
        equal(hero.weaponRate(), 0.5, "live speed update");
        equal(hero.getAttributeValue(Attributes.ATTACK_DAMAGE), rawAttack + 6, "live weapon update");
        equal(hero.getAttributeValue(Attributes.ARMOR), rawArmor + 2, "live armor update");
        defaults();
        state.beforeTick();
        hero.getItemBySlot(EquipmentSlot.CHEST).setDamageValue(2);
        hero.getMainHandItem().setDamageValue(1);
        var changed = new ArrayList<>(binding.contents());
        changed.set(EchoGear1201.WEAPON, new ItemStack(Items.BOW));
        check(binding.commitEquipment(binding.stateRevision(), changed), "concurrent replacement");
        long revision = binding.stateRevision();
        hero.flushGear();
        check(binding.stateRevision() == revision && binding.gear().get(1).getDamageValue() == 0
                && binding.gear().get(4).is(Items.BOW), "stale equipment charge rejected atomically");
        check(hero.getMainHandItem().isEmpty(), "ranged weapon stays in melee summoner only");
        equal(hero.getAttributeValue(Attributes.ATTACK_DAMAGE), rawAttack, "no ranged bonus for melee hero");
        for (Item type : List.of(Items.IRON_SWORD, Items.IRON_AXE)) {
            for (String mode : List.of("restore", "party", "balanced")) {
                var weapon = new ItemStack(type);
                weapon.enchant(Enchantments.FIRE_ASPECT, 1);
                equip(binding, hero, ItemStack.EMPTY, weapon);
                state.beginStrike();
                int lit = 0;
                for (int i = 0; i < 3; i++) {
                    var enemy = create(level, "minecraft:husk", fixtures);
                    check(state.strike(enemy, level.damageSources().mobAttack(hero), 3, mode), "linked melee hit");
                    if (enemy.isOnFire()) lit++;
                }
                check(lit == (mode.equals("party") || mode.equals("restore") && type == Items.IRON_SWORD ? 3 : 1),
                        "proc count " + type + " / " + mode + " actual=" + lit);
                check(binding.gear().get(4).getDamageValue() == (type == Items.IRON_SWORD ? 1 : 2), "exactly one swing cost");
            }
        }
        var sword = new ItemStack(Items.IRON_SWORD);
        sword.enchant(Enchantments.FIRE_ASPECT, 1);
        var armor = new ItemStack(Items.IRON_CHESTPLATE);
        armor.enchant(Enchantments.ALL_DAMAGE_PROTECTION, 3);
        EchoGearConfig.applyLocal(new EchoGearConfig.Settings(Map.of("equipmentEnchantments", 0.0, "modSpecialEffects", 0.0)));
        equip(binding, hero, armor, sword);
        var victim = create(level, "minecraft:husk", fixtures);
        state.beginStrike();
        check(state.strike(victim, level.damageSources().mobAttack(hero), 3) && !victim.isOnFire(), "disabled effects");
        check(!hero.getMainHandItem().isEnchanted() && !hero.getItemBySlot(EquipmentSlot.CHEST).isEnchanted(), "hidden enchantment views");
        hero.hurtArmor(level.damageSources().mobAttack(victim), 8);
        check(binding.gear().get(1).getDamageValue() == 2 && binding.gear().get(4).getDamageValue() == 1
                && binding.gear().get(1).isEnchanted() && binding.gear().get(4).isEnchanted(), "disabled enchantments survive wear");
        defaults();
        hero.refreshGear();
        check(EnchantmentHelper.getDamageProtection(hero.getArmorSlots(), level.damageSources().mobAttack(victim)) == 3,
                "restored protection reads working armor slots");
        equip(binding, hero, ItemStack.EMPTY, ItemStack.EMPTY);
        double base = hero.getAttributeValue(Attributes.ATTACK_DAMAGE);
        sword.setDamageValue(sword.getMaxDamage() - 1);
        equip(binding, hero, ItemStack.EMPTY, sword);
        state.beginStrike();
        check(state.strike(create(level, "minecraft:husk", fixtures), level.damageSources().mobAttack(hero), 3), "last weapon use");
        check(binding.gear().get(4).isEmpty() && hero.getMainHandItem().isEmpty(), "broken weapon removed immediately");
        equal(hero.getAttributeValue(Attributes.ATTACK_DAMAGE), base, "broken weapon cannot grant attack");
        EchoWarrior1201.LOGGER.info("SUMMONER AREA SELFTEST PASSED sword=3/3/1 axe=1/3/1 wear=per-phase disabled=preserved");
    }

    private static void bow(ServerLevel level, Binding binding, EgyptianArcherEchoEntity1201 hero, List<LivingEntity> fixtures) {
        int interval = hero.rangedAttackInterval();
        var crossbow = new ItemStack(Items.CROSSBOW);
        crossbow.enchant(Enchantments.MULTISHOT, 1);
        crossbow.enchant(Enchantments.QUICK_CHARGE, 2);
        equip(binding, hero, ItemStack.EMPTY, crossbow);
        equal(hero.rangedAttackInterval(), Math.max(24, interval - 10), "quick charge");
        hero.fireBackstepVolley(level, List.of());
        check(binding.gear().get(4).getDamageValue() == 0, "no arrow = no cost");
        var target = create(level, "minecraft:husk", fixtures);
        target.setPos(hero.getX() + 5, hero.getY(), hero.getZ());
        try {
            hero.fireMainShot(level, target, null);
            check(binding.gear().get(4).getDamageValue() == 0, "cancelled shot costs nothing");
            hero.fireMainShot(level, target, target);
            check(binding.gear().get(4).getDamageValue() == 3, "multishot pays per successful projectile");
            hero.fireBackstepVolley(level, List.of(target));
            check(binding.gear().get(4).getDamageValue() == 4, "backstep costs once");
        } finally {
            for (var arrow : level.getEntitiesOfClass(EgyptianArcherArrowEntity1201.class, hero.getBoundingBox().inflate(5),
                    arrow -> arrow.getOwner() == hero)) arrow.discard();
        }
        var bow = new ItemStack(Items.BOW);
        bow.enchant(Enchantments.POWER_ARROWS, 3);
        bow.enchant(Enchantments.FLAMING_ARROWS, 1);
        bow.enchant(Enchantments.PIERCING, 1);
        equip(binding, hero, ItemStack.EMPTY, bow);
        var arrow = ModContent1201.EGYPTIAN_ARCHER_ARROW.create(level);
        var restored = ModContent1201.EGYPTIAN_ARCHER_ARROW.create(level);
        try {
            arrow.configure(hero, EchoRelicState1201.EgyptianArrowMode.OFF, 5, false);
            arrow.setEchoWeapon(hero.gearState().equippedBow());
            equip(binding, hero, ItemStack.EMPTY, ItemStack.EMPTY);
            var enemy = create(level, "minecraft:creeper", fixtures);
            float before = enemy.getHealth();
            arrow.onHitEntity(new EntityHitResult(enemy));
            equal(before - enemy.getHealth(), 6, "Power III at 50% inheritance");
            check(enemy.isOnFire() && !arrow.isRemoved(), "flame and pierce");
            restored.load(arrow.saveWithoutId(new CompoundTag()));
            enemy.invulnerableTime = 0;
            restored.onHitEntity(new EntityHitResult(enemy));
            equal(before - enemy.getHealth(), 6, "NBT retains hit history");
            var next = create(level, "minecraft:creeper", fixtures);
            restored.onHitEntity(new EntityHitResult(next));
            check(next.isOnFire() && restored.isRemoved(), "persisted launch weapon and remaining pierce");
        } finally { arrow.discard(); restored.discard(); }
        EchoWarrior1201.LOGGER.info("SUMMONER BOW SELFTEST PASSED multishot=3 backstep=1 empty=0 quickCharge=2 power=3 flame=true piercing=1");
    }

    private static void fantasy(ServerLevel level, Binding binding, RomanLegionaryEchoEntity1201 hero, List<LivingEntity> fixtures) {
        var gear = new ArrayList<ItemStack>();
        for (String id : List.of("fantasy_armor:ornstein_helmet", "fantasy_armor:ornstein_chestplate",
                "fantasy_armor:ornstein_leggings", "fantasy_armor:ornstein_boots", "fantasy_weapons:weapon_golden_halberd")) {
            var key = new ResourceLocation(id);
            if (!BuiltInRegistries.ITEM.containsKey(key)) return;
            var stack = new ItemStack(BuiltInRegistries.ITEM.get(key));
            check(EchoGear1201.slot(stack) == EchoGear1201.START + gear.size(), "third party slot " + id);
            gear.add(stack);
        }
        double armor = hero.getAttributeValue(Attributes.ARMOR), attack = hero.getAttributeValue(Attributes.ATTACK_DAMAGE);
        double armorBonus = EchoGear1201.armorBonus(gear, Attributes.ARMOR, hero.getAttributeBaseValue(Attributes.ARMOR));
        double damage = EchoGear1201.damage(gear.get(4), false, hero.getAttributeBaseValue(Attributes.ATTACK_DAMAGE));
        check(armorBonus > 0 && damage > 0, "third party modifiers");
        equip(binding, hero, gear);
        for (int i = 0; i < 3; i++) { hero.refreshGear(); scan(hero); }
        equal(hero.getAttributeValue(Attributes.ARMOR), armor + armorBonus, "Fantasy armor not double-applied");
        equal(hero.getAttributeValue(Attributes.ATTACK_DAMAGE), attack + damage
                + EchoGear1201.armorBonus(gear, Attributes.ATTACK_DAMAGE, hero.getAttributeBaseValue(Attributes.ATTACK_DAMAGE)),
                "Fantasy weapon not double-applied");
        var target = create(level, "minecraft:husk", fixtures);
        hero.hurtArmor(level.damageSources().mobAttack(target), 8);
        hero.gearState().beginStrike();
        check(hero.gearState().strike(target, level.damageSources().mobAttack(hero), 3), "third party melee");
        var spent = binding.gear();
        for (int i = 0; i < gear.size(); i++) {
            check(spent.get(i).is(gear.get(i).getItem()), "Fantasy item identity");
            if (gear.get(i).isDamageableItem()) check(spent.get(i).getDamageValue() > 0, "Fantasy wear " + gear.get(i));
        }
        equip(binding, hero, ItemStack.EMPTY, ItemStack.EMPTY);
        equal(hero.getAttributeValue(Attributes.ARMOR), armor, "Fantasy armor removed");
        equal(hero.getAttributeValue(Attributes.ATTACK_DAMAGE), attack, "Fantasy attack removed");
        EchoWarrior1201.LOGGER.info("SUMMONER FANTASY SELFTEST PASSED armor={} damage={} wear={}",
                armorBonus, damage, spent.stream().map(ItemStack::getDamageValue).toList());
    }

    private static void equal(double actual, double expected, String label) {
        check(Math.abs(actual - expected) < 0.001, label + " expected=" + expected + " actual=" + actual);
    }
    private static void check(boolean pass, String message) {
        if (!pass) throw new IllegalStateException("Summoner gear: " + message);
    }
}
