package com.yuriscat.echowarrior.compat.integration;

import com.yuriscat.echowarrior.compat.EchoWarrior1211;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSystem1211;
import com.yuriscat.echowarrior.compat.entity.EchoWarriorEntity1211;
import com.yuriscat.echowarrior.compat.item.EchoGear1211;
import com.yuriscat.echowarrior.item.EchoGearConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.lang.reflect.Method;
import java.util.function.Supplier;

/** Optional player-only armor effects. No hard dependency, fake player or access to the owner's inventory. */
public final class EchoArmorPowers1211 {
    private static final String TT = "com.leclowndu93150.thaumaturge.";
    private static Runic runic = runic();

    private record Runic(Method charge, Method preserve, Method available, Method drain,
                         Supplier<?> cost, Supplier<?> recharge, Supplier<?> delay) {}
    private int capacity;
    private long due;
    private float shield;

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
            EchoWarrior1211.LOGGER.warn("Thaumaturge shield API unavailable", ex);
            return null;
        }
    }

    public void refresh(EchoWarriorEntity1211 echo, ServerLevel level) {
        if (runic == null || !EchoGearConfig.get().modSpecialEffects) return;
        try {
            int max = 0;
            for (int i = 0; i < 4; i++)
                max += (int)runic.charge.invoke(null, echo.livingEntity().getItemBySlot(EchoGear1211.SLOTS[i]));
            var data = EchoBindingSystem1211.shield(level, echo.getSummonerUuid());
            int old = data.capacity();
            capacity = max;
            shield = Math.clamp(data.shield() - Math.max(0, old - max), 0F, (float)max);
            due = data.due();
            if (old != max) save(echo);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            disableShield(error);
        }
    }

    private void save(EchoWarriorEntity1211 echo) {
        EchoBindingSystem1211.updateShield(echo, capacity, shield, due);
    }

    private static void disableShield(Throwable error) {
        runic = null;
        EchoWarrior1211.LOGGER.warn("Runic shield integration disabled", error);
    }

    public void tick(ServerLevel level, EchoWarriorEntity1211 echo) {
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

    public float absorb(ServerLevel level, EchoWarriorEntity1211 echo, float incoming) {
        if (incoming <= 0 || !EchoGearConfig.get().modSpecialEffects) return incoming;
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
