package com.yuriscat.echowarrior.compat.item;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class SummonerFuel1201 {
    public static final int CAPACITY = SummonerData1201.FUEL_CAPACITY;
    public static final int SUMMON_COST = 100;
    private SummonerFuel1201() {}
    public static int summonCost(ItemStack relic) { return EchoRelicState1201.summonCost(relic); }
    public static double healCost(ItemStack relic) { return EchoRelicState1201.naturalHealingCost(relic, 2); }
    public static int costPercent(ItemStack relic, java.util.List<ItemStack> accessories) {
        int base = EchoRelicState1201.summonCostPercent(relic);
        return accessories.stream().anyMatch(stack -> stack.is(com.yuriscat.echowarrior.compat.ModContent1201.VIKING_ANTLER_COMB_ACCESSORY)) ? base * 80 / 100 : base;
    }
    public static int summonCost(ItemStack relic, java.util.List<ItemStack> accessories) {
        return (int) Math.ceil(SUMMON_COST * costPercent(relic, accessories) / 100.0);
    }
    public static double healCost(ItemStack relic, java.util.List<ItemStack> accessories) {
        return 2 * costPercent(relic, accessories) / 100.0;
    }
    public static int value(ItemStack stack) {
        if (stack.is(Items.ROTTEN_FLESH)) return 20;
        if (stack.is(Items.SOUL_SAND) || stack.is(Items.SOUL_SOIL)) return 50;
        return 0;
    }
}
