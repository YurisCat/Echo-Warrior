package com.yuriscat.echowarrior.compat.item;

import com.yuriscat.echowarrior.config.TunerConfig;
import com.yuriscat.echowarrior.item.EchoGearConfig;
import com.yuriscat.echowarrior.config.TunerSchema;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class SummonerFuel1201 {
    /** Upper bound for stored fuel, independent of the configurable conversion limit. */
    public static final int STORAGE_MAX = (int)TunerSchema.field("capacity").max();
    public static int capacity() { return TunerConfig.integer("capacity"); }
    public static int summonCost(int percent) { return (int)Math.ceil(TunerConfig.integer("summonCost") * (double)percent / 100); }
    public static double healCost(int percent) { return TunerConfig.value("healCost") * percent / 100; }

    private SummonerFuel1201() {}
    public static int summonCost(ItemStack relic) { return summonCost(EchoRelicState1201.summonCostPercent(relic)); }
    public static double healCost(ItemStack relic) { return healCost(EchoRelicState1201.summonCostPercent(relic)); }
    public static int costPercent(ItemStack relic, java.util.List<ItemStack> accessories) {
        int base = EchoRelicState1201.summonCostPercent(relic);
        if (!EchoAccessorySystem1201.contains(accessories, com.yuriscat.echowarrior.compat.ModContent1201.VIKING_ANTLER_COMB_ACCESSORY)) return base;
        return EchoGearConfig.get().combCostPercent(base);
    }
    public static int summonCost(ItemStack relic, java.util.List<ItemStack> accessories) { return summonCost(costPercent(relic, accessories)); }
    public static double healCost(ItemStack relic, java.util.List<ItemStack> accessories) { return healCost(costPercent(relic, accessories)); }

    public static int value(ItemStack stack) {
        if (stack.is(Items.ROTTEN_FLESH)) return TunerConfig.integer("fleshFuel");
        if (stack.is(Items.SOUL_SAND) || stack.is(Items.SOUL_SOIL)) return TunerConfig.integer("soulFuel");
        return 0;
    }
}
