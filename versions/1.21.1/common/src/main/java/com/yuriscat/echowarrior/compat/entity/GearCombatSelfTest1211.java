package com.yuriscat.echowarrior.compat.entity;

import com.yuriscat.echowarrior.compat.EchoWarrior1211;
import com.yuriscat.echowarrior.compat.ModContent1211;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSavedData1211;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSavedData1211.Binding;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSystem1211;
import com.yuriscat.echowarrior.compat.item.EchoGear1211;
import com.yuriscat.echowarrior.compat.item.EchoRelicState1211;
import com.yuriscat.echowarrior.compat.mixin.EchoGearUpdateInvoker1211;
import com.yuriscat.echowarrior.item.EchoGearConfig;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.EntityHitResult;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.yuriscat.echowarrior.compat.entity.SkillUpdateSelfTest1211.create;

/** Packaged server checks. These use the same binding, item callbacks, entity snapshots and
 * enchantment registries as gameplay, with optional checks for the installed mod packs. */
final class GearCombatSelfTest1211 {
    private GearCombatSelfTest1211() {}

    static void run(ServerLevel level, ServerPlayer owner, List<LivingEntity> fixtures) throws ReflectiveOperationException {
        var previous = EchoGearConfig.get();
        var data = EchoBindingSavedData1211.get(level.getServer());
        var ids = new ArrayList<UUID>();
        try {
            EchoGearConfig.applyLocal(new EchoGearConfig.Settings(Map.of()));
            for (String name : List.of("roman_legionary", "aztec_warrior", "egyptian_archer", "guandao_warrior",
                    "japanese_samurai", "viking_berserker")) {
                var echo = (EchoWarriorEntity1211)create(level, "echo_warrior:" + name + "_echo", fixtures);
                var living = echo.livingEntity();
                var relic = new ItemStack(BuiltInRegistries.ITEM.get(EchoWarrior1211.id(name + "_relic")));
                var binding = data.getOrCreate(UUID.randomUUID());
                ids.add(binding.summonerId());
                binding.setRelic(relic);
                long generation = binding.activate(owner.getUUID(), living.getUUID(), level.dimension().location().toString(),
                        living.getX(), living.getY(), living.getZ(), living.getHealth());
                echo.bindTo(owner, binding.summonerId(), generation);
                echo.applyBindingState(binding, true);
                double armor = living.getAttributeValue(Attributes.ARMOR);
                double attack = living.getAttributeValue(Attributes.ATTACK_DAMAGE);
                binding.initializeGear(List.of(new ItemStack(Items.DIAMOND_HELMET), new ItemStack(Items.DIAMOND_CHESTPLATE),
                        new ItemStack(Items.DIAMOND_LEGGINGS), new ItemStack(Items.DIAMOND_BOOTS), new ItemStack(Items.DIAMOND_SWORD)), 2);
                equip(echo);
                check(echo.gearLook() == 2, name + " look");
                close(living.getAttributeValue(Attributes.ARMOR), armor + 10, name + " diamond armor at 50%");
                close(living.getAttributeValue(Attributes.ATTACK_DAMAGE), attack + (echo instanceof EgyptianArcherEchoEntity1211 ? 0 : 3),
                        name + " sword at 50%");
                close(echo.weaponRate(), 1, "sword baseline");
                check(((Mob)living).dropPreservedEquipment(stack -> true).isEmpty(), "bound equipment cannot drop");
                if (echo instanceof RomanLegionaryEchoEntity1211 roman) {
                    inheritance(level, roman, binding, armor, attack);
                    reload(level, roman, binding, fixtures);
                    melee(level, roman, binding, fixtures);
                    fantasy(level, roman, binding, armor, attack, fixtures);
                    runic(level, roman, binding);
                } else if (echo instanceof EgyptianArcherEchoEntity1211 archer) {
                    ranged(level, archer, binding, fixtures);
                }
                binding.setGear(Collections.nCopies(5, ItemStack.EMPTY));
                equip(echo);
                close(living.getAttributeValue(Attributes.ARMOR), armor, name + " remove armor");
                close(living.getAttributeValue(Attributes.ATTACK_DAMAGE), attack, name + " remove weapon");
                binding.deactivate();
            }
            EchoWarrior1211.LOGGER.info("SUMMONER GEAR SELFTEST PASSED heroes=6 inheritance=0/50/100 modes=3 armor_damage=true gear_views=true ranged=true");
        } finally {
            EchoGearConfig.applyLocal(previous);
            ids.forEach(data::remove);
        }
    }

    private static void equip(EchoWarriorEntity1211 echo) {
        echo.refreshGear();
        ((EchoGearUpdateInvoker1211)echo.livingEntity()).echoWarrior$detectEquipmentUpdates();
    }

    private static void inheritance(ServerLevel level, RomanLegionaryEchoEntity1211 hero, Binding binding, double armor, double attack) {
        for (double percent : new double[]{0, 100, 50}) {
            EchoGearConfig.applyLocal(new EchoGearConfig.Settings(Map.of("armorInheritance", percent, "weaponDamageInheritance", percent)));
            equip(hero);
            close(hero.getAttributeValue(Attributes.ARMOR), armor + 20 * percent / 100, "reload armor");
            close(hero.getAttributeValue(Attributes.ATTACK_DAMAGE), attack + 6 * percent / 100, "reload weapon");
        }
        var id = EchoWarrior1211.id("dynamic_mod_equipment_fixture");
        var modifier = new AttributeModifier(id, 29, AttributeModifier.Operation.ADD_VALUE);
        var instance = hero.getAttribute(Attributes.ATTACK_DAMAGE);
        instance.addTransientModifier(new AttributeModifier(id, 2, AttributeModifier.Operation.ADD_VALUE));
        hero.getMainHandItem().set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY.withModifierAdded(
                Attributes.ATTACK_DAMAGE, modifier, EquipmentSlotGroup.MAINHAND));
        equip(hero);
        close(instance.getValue(), attack + 5, "loader rebuild must not apply a second modifier");
        hero.flushGear();
        close(EchoGear1211.damage(binding.gear().get(4), false, attack), 3, "dynamic view cannot overwrite the saved weapon");
        hero.hurtArmor(level.damageSources().generic(), 8);
        for (int i = 0; i < 4; i++) check(binding.gear().get(i).getDamageValue() == 2, "armor batch " + i);
        binding.setGear(Collections.nCopies(5, ItemStack.EMPTY));
        equip(hero);
        close(instance.getValue(), attack + 2, "removal of a copied view must not strip unrelated effects");
        instance.removeModifier(id);
        hero.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STONE_SWORD));
        equip(hero);
        close(instance.getValue(), attack + 4, "physical equipment control");
        hero.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        equip(hero);
        close(instance.getValue(), attack, "physical equipment removal");
    }

    private static void reload(ServerLevel level, RomanLegionaryEchoEntity1211 hero, Binding binding, List<LivingEntity> fixtures) {
        var chest = new ItemStack(Items.DIAMOND_CHESTPLATE);
        chest.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY.withModifierAdded(Attributes.MAX_HEALTH,
                new AttributeModifier(EchoWarrior1211.id("saved_gear_health"), 20, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.CHEST));
        binding.setGear(List.of(ItemStack.EMPTY, chest, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY));
        equip(hero);
        hero.setHealth(hero.getMaxHealth() - 1);
        var tag = new CompoundTag();
        hero.addAdditionalSaveData(tag);
        var restored = (RomanLegionaryEchoEntity1211)create(level, "echo_warrior:roman_legionary_echo", fixtures);
        restored.setUUID(hero.getUUID());
        restored.readAdditionalSaveData(tag);
        check(restored.getItemBySlot(EquipmentSlot.CHEST).isEmpty(), "no physical armor serialized");
        restored.echoEquipment().prepare();
        close(restored.getHealth(), hero.getHealth(), "gear health across chunk reload");
        check(ItemStack.matches(restored.getItemBySlot(EquipmentSlot.CHEST), chest), "reconstructed bound armor");
        float injured = restored.getHealth() - 3;
        restored.setHealth(injured);
        restored.echoEquipment().prepare();
        close(restored.getHealth(), injured, "restoration is one-shot");
        binding.setGear(Collections.nCopies(5, ItemStack.EMPTY));
        equip(restored);
        float naked = restored.getHealth();
        binding.setGear(List.of(ItemStack.EMPTY, chest, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY));
        equip(restored);
        close(restored.getHealth(), naked, "re-equipping is not a heal");
        var stale = (RomanLegionaryEchoEntity1211)create(level, "echo_warrior:roman_legionary_echo", fixtures);
        stale.readAdditionalSaveData(tag);
        float staleHealth = stale.getHealth();
        stale.echoEquipment().prepare();
        close(stale.getHealth(), staleHealth, "stale UUID cannot restore saved health");
        tag.putFloat("Health", 0);
        restored.readAdditionalSaveData(tag);
        restored.echoEquipment().prepare();
        close(restored.getHealth(), 0, "dead entities never regain saved health");
    }

    private static void weapon(EchoWarriorEntity1211 hero, Binding binding, ItemStack weapon) {
        binding.setGear(List.of(ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, weapon));
        equip(hero);
    }

    private static void melee(ServerLevel level, RomanLegionaryEchoEntity1211 hero, Binding binding, List<LivingEntity> fixtures) {
        var registry = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        for (String mode : List.of("restore", "party", "balanced")) {
            ItemStack axe = new ItemStack(Items.DIAMOND_AXE);
            axe.enchant(registry.getHolderOrThrow(Enchantments.FIRE_ASPECT), 1);
            axe.enchant(registry.getHolderOrThrow(Enchantments.SHARPNESS), 3);
            weapon(hero, binding, axe);
            close(hero.weaponRate(), 0.8125, "axe speed");
            hero.beginStrike();
            for (int i = 0; i < 2; i++) {
                var target = create(level, "minecraft:cow", fixtures);
                float before = target.getHealth();
                check(hero.echoEquipment().strike(level, target, level.damageSources().mobAttack(hero), 3, mode), "axe hit " + mode);
                close(before - target.getHealth(), 4, "half sharpness " + mode);
                check(target.isOnFire() == (i == 0 || mode.equals("party")), "fire aspect " + mode + " target " + i);
            }
            check(binding.gear().get(4).getDamageValue() == 2, "one axe charge per strike " + mode);
        }
        EchoGearConfig.applyLocal(new EchoGearConfig.Settings(Map.of("equipmentEnchantments", 0D, "modSpecialEffects", 0D)));
        equip(hero);
        check(!hero.getMainHandItem().isEnchanted(), "disabled enchantment view");
        hero.beginStrike();
        var target = create(level, "minecraft:cow", fixtures);
        check(hero.strike(level, target, level.damageSources().mobAttack(hero), 3), "disabled hit");
        check(!target.isOnFire() && binding.gear().get(4).isEnchanted() && binding.gear().get(4).getDamageValue() == 4,
                "disabled enchants are preserved and durability is still paid");
        EchoGearConfig.applyLocal(new EchoGearConfig.Settings(Map.of()));
        var broken = new ItemStack(Items.IRON_SWORD);
        broken.setDamageValue(broken.getMaxDamage() - 1);
        weapon(hero, binding, broken);
        hero.beginStrike();
        check(hero.strike(level, create(level, "minecraft:cow", fixtures), level.damageSources().mobAttack(hero), 2), "broken sword");
        check(binding.gear().get(4).isEmpty() && hero.getMainHandItem().isEmpty(), "broken sword cleared");
    }

    private static void ranged(ServerLevel level, EgyptianArcherEchoEntity1211 archer, Binding binding, List<LivingEntity> fixtures) {
        var registry = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        var target = create(level, "minecraft:cow", fixtures);
        archer.setPos(8, 240, 8);
        target.setPos(8, 240, 12);
        level.getChunkAt(archer.blockPosition());
        // Isolate Multishot: the archer can otherwise legitimately roll a fourth, free
        // Chariot Volley arrow when the server suite has other enemies in the arena.
        var relic = binding.relic();
        if (EchoRelicState1211.skillEnabled(relic, EgyptianArcherEchoEntity1211.SKILL_CHARIOT_VOLLEY)) {
            EchoRelicState1211.toggleSkill(relic, EgyptianArcherEchoEntity1211.SKILL_CHARIOT_VOLLEY);
            binding.setRelic(relic);
            archer.applyBindingState(binding, false);
        }
        var normal = EgyptianArcherEchoEntity1211.rangedPhaseBudget(42);
        var slow = EgyptianArcherEchoEntity1211.rangedPhaseBudget(84);
        check(slow.interval() == 84 && slow.nockTicks() == normal.nockTicks() + 42
                && slow.drawTicks() == normal.drawTicks() && slow.aimTicks() == normal.aimTicks()
                && slow.releaseTicks() == normal.releaseTicks(), "half-speed archer has an 84-tick cycle");
        int plain = archer.rangedAttackInterval();
        ItemStack bow = new ItemStack(Items.CROSSBOW);
        bow.enchant(registry.getHolderOrThrow(Enchantments.QUICK_CHARGE), 2);
        bow.enchant(registry.getHolderOrThrow(Enchantments.MULTISHOT), 1);
        weapon(archer, binding, bow);
        check(archer.rangedAttackInterval() == Math.max(24, plain - 10), "quick charge");
        archer.fireMainShot(level, target, target);
        var shots = level.getEntitiesOfClass(EgyptianArcherArrowEntity1211.class, archer.getBoundingBox().inflate(3),
                arrow -> arrow.getOwner() == archer);
        try {
            check(shots.size() == 3 && binding.gear().get(4).getDamageValue() == 3, "multishot projectiles=" + shots.size() + " wear=" + binding.gear().get(4).getDamageValue());
        } finally {
            shots.forEach(EgyptianArcherArrowEntity1211::discard);
        }
        bow = new ItemStack(Items.BOW);
        bow.enchant(registry.getHolderOrThrow(Enchantments.POWER), 3);
        bow.enchant(registry.getHolderOrThrow(Enchantments.FLAME), 1);
        weapon(archer, binding, bow);
        var arrow = ModContent1211.EGYPTIAN_ARCHER_ARROW.create(level);
        var restored = ModContent1211.EGYPTIAN_ARCHER_ARROW.create(level);
        try {
            arrow.configure(archer, EchoRelicState1211.EgyptianArrowMode.OFF, 4, false);
            arrow.setEchoWeapon(level, archer.getMainHandItem());
            var tag = new CompoundTag();
            arrow.addAdditionalSaveData(tag);
            restored.readAdditionalSaveData(tag);
            check(ItemStack.matches(restored.getWeaponItem(), bow), "arrow launch weapon survives save");
            weapon(archer, binding, ItemStack.EMPTY);
            float before = target.getHealth();
            arrow.onHitEntity(new EntityHitResult(target));
            check(target.isOnFire() && before - target.getHealth() > 4, "power and flame after weapon removal");
        } finally {
            arrow.discard();
            restored.discard();
        }
    }

    private static void fantasy(ServerLevel level, RomanLegionaryEchoEntity1211 hero, Binding binding, double armor, double attack,
                                List<LivingEntity> fixtures) {
        var ids = List.of("fantasy_armor:ornstein_helmet", "fantasy_armor:ornstein_chestplate", "fantasy_armor:ornstein_leggings",
                "fantasy_armor:ornstein_boots", "fantasy_weapons:weapon_golden_halberd");
        if (ids.stream().noneMatch(key -> BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(key)))) return;
        var gear = new ArrayList<ItemStack>();
        double armorBonus = 0, attackBonus = 0;
        for (int i = 0; i < 5; i++) {
            var key = ResourceLocation.parse(ids.get(i));
            var item = BuiltInRegistries.ITEM.getOptional(key).orElseThrow().getDefaultInstance();
            check(EchoGear1211.slot(item) == EchoGear1211.START + i, "Fantasy slot " + key);
            gear.add(item);
            armorBonus += EchoGear1211.extra(item, Attributes.ARMOR, armor, EchoGear1211.SLOTS[i]);
            attackBonus += EchoGear1211.extra(item, Attributes.ATTACK_DAMAGE, attack, EchoGear1211.SLOTS[i]);
        }
        check(armorBonus > 0 && attackBonus > 0, "Fantasy supplies nonzero bonuses");
        binding.setGear(gear);
        equip(hero);
        // The real Fantasy items reconstruct their attributes during inventoryTick. Force
        // that path on the working view, then run the second vanilla equipment diff.
        hero.getMainHandItem().set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        hero.echoEquipment().tick();
        equip(hero);
        check(!hero.getMainHandItem().getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS,
                ItemAttributeModifiers.EMPTY).modifiers().isEmpty(), "Fantasy rebuilt weapon modifiers");
        hero.hurtArmor(level.damageSources().generic(), 8);
        hero.beginStrike();
        check(hero.strike(level, create(level, "minecraft:cow", fixtures), level.damageSources().mobAttack(hero), 2), "Fantasy hit");
        equip(hero);
        close(hero.getAttributeValue(Attributes.ARMOR), armor + armorBonus * .5, "Fantasy armor once");
        close(hero.getAttributeValue(Attributes.ATTACK_DAMAGE), attack + attackBonus * .5, "Fantasy halberd once");
        for (var stack : binding.gear()) if (stack.isDamageableItem()) check(stack.getDamageValue() > 0, "Fantasy durability " + stack);
        EchoWarrior1211.LOGGER.info("SUMMONER FANTASY SELFTEST PASSED ornstein=4 golden_halberd=1 armor={} attack={} durability=true", armorBonus / 2, attackBonus / 2);
    }

    @SuppressWarnings("unchecked")
    private static void runic(ServerLevel level, RomanLegionaryEchoEntity1211 hero, Binding binding) throws ReflectiveOperationException {
        Class<?> components;
        try { components = Class.forName("com.leclowndu93150.thaumaturge.registry.TTDataComponents"); }
        catch (ClassNotFoundException absent) { return; }
        var holder = (java.util.function.Supplier<?>)components.getField("RUNIC_CHARGE").get(null);
        var charge = (DataComponentType<Integer>)holder.get();
        var plate = new ItemStack(Items.DIAMOND_CHESTPLATE);
        plate.set(charge, 3);
        binding.setGear(List.of(ItemStack.EMPTY, plate, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY));
        equip(hero);
        var id = binding.summonerId();
        check(EchoBindingSystem1211.shield(level, id).capacity() == 3, "runic capacity");
        var aura = Class.forName("com.leclowndu93150.thaumaturge.api.aura.AuraHelper");
        var config = Class.forName("com.leclowndu93150.thaumaturge.config.ThaumaturgeCommonConfig");
        var cost = ((Number)((java.util.function.Supplier<?>)config.getField("SHIELD_COST").get(null)).get()).floatValue();
        var pos = hero.blockPosition();
        level.getChunkAt(pos);
        var read = aura.getMethod("getVis", net.minecraft.world.level.Level.class, net.minecraft.core.BlockPos.class);
        float before = (float)read.invoke(null, level, pos);
        boolean preserve = (boolean)aura.getMethod("shouldPreserveAura", net.minecraft.world.level.Level.class,
                net.minecraft.world.entity.player.Player.class, net.minecraft.core.BlockPos.class).invoke(null, level, null, pos);
        hero.echoEquipment().tick();
        float after = (float)read.invoke(null, level, pos);
        boolean paid = !preserve && before >= cost;
        close(EchoBindingSystem1211.shield(level, id).shield(), paid ? 1 : 0, "recharge requires available aura");
        close(before - after, paid ? cost : 0, "one aura debit per recharge");
        EchoBindingSystem1211.updateShield(hero, 3, 2, 0);
        equip(hero);
        close(hero.echoEquipment().absorb(3), 1, "runic shield overflow");
        equip(hero);
        close(hero.echoEquipment().absorb(3), 3, "no free recharge");
        check(EchoBindingSystem1211.shield(level, id).due() > level.getGameTime(), "shield recovery delay");
        EchoWarrior1211.LOGGER.info("SUMMONER RUNIC SELFTEST PASSED capacity=3 paid=2 overflow=1 cooldown=true visConsumed={} charged={}", before - after, paid);
    }

    private static void check(boolean value, String message) {
        if (!value) throw new IllegalStateException("Summoner gear: " + message);
    }
    private static void close(double actual, double expected, String message) {
        check(Math.abs(actual - expected) < .001, message + " actual=" + actual + " expected=" + expected);
    }
}
