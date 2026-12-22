package com.yuriscat.echowarrior.integration;

import com.yuriscat.echowarrior.EchoWarrior;
import com.yuriscat.echowarrior.binding.EchoBindingSystem;
import com.yuriscat.echowarrior.entity.EchoWarriorEntity;
import com.yuriscat.echowarrior.item.EchoGear;
import com.yuriscat.echowarrior.item.EchoGearConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

import java.lang.reflect.Method;
import java.util.function.Supplier;

/** Optional player-only armor effects. No hard dependency, fake player or access to the owner's inventory. */
public final class EchoArmorPowers {
    private static final String CHARGE = "EchoRunicShield", NEXT = "EchoRunicNext", MAX = "EchoRunicCapacity";
    private static final String TT = "com.leclowndu93150.thaumaturge.";
    private static final String FTB = "dev.ftb.mods.ftbic.";
    private static Electric electric = electric();
    private static Runic runic = runic();

    private record Electric(Class<?> chest, Class<?> piece, Method read, Method consume, Method material,
                            Method otherMaterial, Supplier<?> cost) {}
    private record Runic(Method charge, Method preserve, Method available, Method drain,
                         Supplier<?> cost, Supplier<?> recharge, Supplier<?> delay) {}
    private int capacity;
    private long due;
    private float shield;

    private static Electric electric() {
        try {
            Class<?> chest = Class.forName(FTB + "item.EnergyArmorItem");
            Class<?> other = Class.forName(FTB + "item.DummyEnergyArmorItem");
            Object spec = Class.forName(FTB + "FTBICConfig").getField("EQUIPMENT").get(null);
            return new Electric(chest, other, chest.getMethod("getEnergy", ItemStack.class),
                    chest.getMethod("damageEnergyItem", ItemStack.class, double.class), chest.getMethod("getMaterial"),
                    other.getMethod("getMaterial"), (Supplier<?>)spec.getClass().getField("ARMOR_DAMAGE_ENERGY").get(spec));
        } catch (ClassNotFoundException absent) {
            return null;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            EchoWarrior.LOGGER.warn("FTB IC armor API unavailable", ex);
            return null;
        }
    }

    private static Runic runic() {
        try {
            Class<?> recipe = Class.forName(TT + "content.infusion.InfusionRunicAugmentRecipe");
            Class<?> cfg = Class.forName(TT + "config.ThaumaturgeCommonConfig");
            Class<?> aura = Class.forName(TT + "api.aura.AuraHelper");
            return new Runic(recipe.getMethod("charge", ItemStack.class),
                    aura.getMethod("shouldPreserveAura", Level.class, Player.class, BlockPos.class),
                    aura.getMethod("getVis", Level.class, BlockPos.class),
                    aura.getMethod("drainVis", Level.class, BlockPos.class, float.class, boolean.class),
                    (Supplier<?>)cfg.getField("SHIELD_COST").get(null),
                    (Supplier<?>)cfg.getField("SHIELD_RECHARGE").get(null),
                    (Supplier<?>)cfg.getField("SHIELD_WAIT").get(null));
        } catch (ClassNotFoundException absent) {
            return null;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            EchoWarrior.LOGGER.warn("Thaumaturge shield API unavailable", ex);
            return null;
        }
    }

    public static void copyState(ItemStack from, ItemStack to) {
        var data = from.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        var prior = to.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (data.contains(MAX) || prior.contains(MAX))
            store(to, data.getIntOr(MAX, 0), data.getFloatOr(CHARGE, 0), data.getLongOr(NEXT, 0));
    }

    public static void store(ItemStack summoner, int max, float value, long next) {
        CustomData.update(DataComponents.CUSTOM_DATA, summoner, tag -> {
            tag.putInt(MAX, max);
            tag.putFloat(CHARGE, value);
            tag.putLong(NEXT, next);
        });
    }

    public void refresh(EchoWarriorEntity echo, ItemStack summoner) {
        if (runic == null || !EchoGearConfig.get().modSpecialEffects) return;
        try {
            int max = 0;
            for (int i = 0; i < 4; i++)
                max += (int)runic.charge.invoke(null, echo.livingEntity().getItemBySlot(EchoGear.SLOTS[i]));
            var data = summoner.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            int old = data.getIntOr(MAX, 0);
            capacity = max;
            shield = Math.clamp(data.getFloatOr(CHARGE, 0) - Math.max(0, old - max), 0F, (float)max);
            due = data.getLongOr(NEXT, 0);
            if (old != max) save(echo);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            disableShield(error);
        }
    }

    private void save(EchoWarriorEntity echo) {
        EchoBindingSystem.updateShield(echo, capacity, shield, due);
    }

    private static void disableShield(Throwable error) {
        runic = null;
        EchoWarrior.LOGGER.warn("Runic shield integration disabled", error);
    }

    public void tick(ServerLevel level, EchoWarriorEntity echo) {
        long now = level.getGameTime();
        if (runic == null || !EchoGearConfig.get().modSpecialEffects || capacity <= shield || now < due) return;
        BlockPos pos = echo.livingEntity().blockPosition();
        try {
            float cost = ((Number)runic.cost.get()).floatValue();
            if ((boolean)runic.preserve.invoke(null, level, null, pos)
                    || (float)runic.available.invoke(null, level, pos) < cost) return;
            if (cost > 0 && ((float)runic.drain.invoke(null, level, pos, cost, true) < cost
                    || (float)runic.drain.invoke(null, level, pos, cost, false) < cost)) return;
            shield = Math.min(capacity, shield + 1);
            due = now + ((Number)runic.recharge.get()).intValue();
            save(echo);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            disableShield(error);
        }
    }

    public float absorb(ServerLevel level, EchoWarriorEntity echo, float incoming) {
        if (incoming <= 0 || !EchoGearConfig.get().modSpecialEffects) return incoming;
        var living = echo.livingEntity();
        ItemStack chest = living.getItemBySlot(EquipmentSlot.CHEST);
        if (electric != null && electric.chest.isInstance(chest.getItem())) {
            try {
                double energy = ((Number)electric.read.invoke(chest.getItem(), chest)).doubleValue();
                if (energy > 0) {
                    Object material = electric.material.invoke(chest.getItem());
                    double ratio = .35;
                    for (int i : new int[]{0, 2, 3}) {
                        var item = living.getItemBySlot(EchoGear.SLOTS[i]).getItem();
                        if (electric.piece.isInstance(item) && electric.otherMaterial.invoke(item) == material)
                            ratio += i == 0 ? .25 : i == 2 ? .35 : .15;
                    }
                    double cost = ((Number)electric.cost.get()).doubleValue();
                    double paid = incoming * Math.min(1, ratio);
                    if (cost > 0) {
                        paid = Math.min(paid, energy / cost);
                        electric.consume.invoke(chest.getItem(), chest, paid * cost);
                        double remaining = ((Number)electric.read.invoke(chest.getItem(), chest)).doubleValue();
                        paid = Math.clamp((energy - remaining) / cost, 0, paid);
                    }
                    incoming = (float)Math.max(0, incoming - paid);
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
                electric = null;
                EchoWarrior.LOGGER.warn("FTB IC armor integration disabled", error);
            }
        }
        if (runic != null && shield > 0 && incoming > 0) {
            float blocked = Math.min(incoming, shield);
            shield -= blocked;
            if (shield <= 0) due = level.getGameTime() + ((Number)runic.delay.get()).intValue();
            save(echo);
            incoming -= blocked;
        }
        return incoming;
    }
}
