package com.yuriscat.echowarrior.compat.item;

import com.yuriscat.echowarrior.config.TunerConfig;
import com.yuriscat.echowarrior.item.EchoGearConfig;
import com.yuriscat.echowarrior.config.TunerSchema;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

public final class SummonerFuel1211 {
    private static final String FUEL_KEY = "EchoWarriorFuel";
    /** Upper bound for stored fuel, independent of the configurable conversion limit. */
    public static final int STORAGE_MAX = (int)TunerSchema.field("capacity").max();
    public static int capacity() { return TunerConfig.integer("capacity"); }
    public static int summonCost(int percent) { return (int)Math.ceil(TunerConfig.integer("summonCost") * (double)percent / 100); }
    public static double healCost(int percent) { return TunerConfig.value("healCost") * percent / 100; }


    private SummonerFuel1211() {
    }

    public static int summonCost(ItemStack relic) { return summonCost(EchoRelicState1211.summonCostPercent(relic)); }
    public static double healCost(ItemStack relic) { return healCost(EchoRelicState1211.summonCostPercent(relic)); }
    public static int costPercent(ItemStack relic, java.util.List<ItemStack> accessories) {
        int base = EchoRelicState1211.summonCostPercent(relic);
        if (!EchoAccessorySystem1211.contains(accessories, com.yuriscat.echowarrior.compat.ModContent1211.VIKING_ANTLER_COMB_ACCESSORY)) return base;
        return EchoGearConfig.get().combCostPercent(base);
    }
    public static int summonCost(ItemStack relic, java.util.List<ItemStack> accessories) { return summonCost(costPercent(relic, accessories)); }
    public static double healCost(ItemStack relic, java.util.List<ItemStack> accessories) { return healCost(costPercent(relic, accessories)); }

    public static int amount(ItemStack summoner) {
        int amount = summoner.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt(FUEL_KEY);
        return Math.max(0, Math.min(STORAGE_MAX, amount));
    }

    public static void setAmount(ItemStack summoner, int amount) {
        int clamped = Math.max(0, Math.min(STORAGE_MAX, amount));
        CustomData.update(DataComponents.CUSTOM_DATA, summoner, tag -> tag.putInt(FUEL_KEY, clamped));
    }

    public static boolean consume(ItemStack summoner, int amount) {
        int current = amount(summoner);
        if (amount < 0 || current < amount) return false;
        setAmount(summoner, current - amount);
        return true;
    }

    public static boolean isFuel(ItemStack stack) {
        return stack.is(Items.ROTTEN_FLESH) || stack.is(Items.SOUL_SAND) || stack.is(Items.SOUL_SOIL);
    }

    public static int value(ItemStack stack) {
        if (stack.is(Items.ROTTEN_FLESH)) return TunerConfig.integer("fleshFuel");
        if (stack.is(Items.SOUL_SAND) || stack.is(Items.SOUL_SOIL)) return TunerConfig.integer("soulFuel");
        return 0;
    }
}
