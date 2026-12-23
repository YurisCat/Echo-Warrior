package com.yuriscat.echowarrior.compat.item;

import com.yuriscat.echowarrior.config.TunerConfig;
import com.yuriscat.echowarrior.item.EchoGearConfig;
import com.yuriscat.echowarrior.config.TunerSchema;

import net.minecraft.core.component.DataComponents;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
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
