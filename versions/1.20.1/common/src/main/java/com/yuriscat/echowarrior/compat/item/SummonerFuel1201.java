package com.yuriscat.echowarrior.compat.item;

import com.yuriscat.echowarrior.config.TunerConfig;
import com.yuriscat.echowarrior.item.EchoGearConfig;
import com.yuriscat.echowarrior.config.TunerSchema;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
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

    public static boolean isFuel(ItemStack stack) {
        return value(stack) > 0;
    }

    public static int value(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id == null ? 0 : TunerConfig.fuels().getOrDefault(id.toString(), 0);
    }

    public static boolean fits(int stored, int value) {
        return value > 0 && value <= capacity() - stored;
    }

    public static boolean soulParticles(ItemStack stack) {
        return !stack.isEmpty() && !stack.is(Items.ROTTEN_FLESH);
    }

    public static List<Component> inputTooltip() {
        final int limit = 6;
        var lines = new java.util.ArrayList<Component>();
        lines.add(Component.translatable("gui.echo_warrior.summoner.fuel_input.title").withStyle(ChatFormatting.GOLD));
        int available = 0;
        for (var entry : TunerConfig.fuels().entrySet()) {
            var id = ResourceLocation.tryParse(entry.getKey());
            if (id == null) continue;
            var item = BuiltInRegistries.ITEM.getOptional(id).orElse(Items.AIR);
            if (item == Items.AIR) continue;
            if (++available <= limit) {
                lines.add(Component.translatable("gui.echo_warrior.summoner.fuel_input.entry",
                        new ItemStack(item).getHoverName(), entry.getValue()).withStyle(ChatFormatting.GRAY));
            }
        }
        if (available == 0) {
            lines.add(Component.translatable("gui.echo_warrior.summoner.fuel_input.none").withStyle(ChatFormatting.GRAY));
        } else {
            if (available > limit) lines.add(Component.translatable("gui.echo_warrior.summoner.fuel_input.more",
                    available - limit).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("gui.echo_warrior.summoner.fuel_input.full").withStyle(ChatFormatting.DARK_GRAY));
        }
        return lines;
    }
}
