package com.yuriscat.echowarrior.item;

import com.yuriscat.echowarrior.ModItems;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

public final class SummonerFuel {
	private static final String FUEL_KEY = "EchoWarriorFuel";
	private static final String FRACTION_KEY = "EchoWarriorFuelFraction";
	private static final double ROUNDING_EPSILON = 1.0E-9;
	public static final int CAPACITY = 1000;
	public static final int BASE_SUMMON_COST = 100;
	public static final double BASE_HEAL_COST = 2.0;

	private SummonerFuel() {
	}

	public static int amount(ItemStack summoner) {
		return Math.clamp(summoner.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
				.copyTag().getIntOr(FUEL_KEY, 0), 0, CAPACITY);
	}

	public static void setAmount(ItemStack summoner, int amount) {
		int clamped = Math.clamp(amount, 0, CAPACITY);
		CustomData.update(DataComponents.CUSTOM_DATA, summoner, tag -> tag.putInt(FUEL_KEY, clamped));
	}

	public static int costPercent(ItemStack relic, List<ItemStack> accessories) {
		int base = EchoRelicState.summonCostPercent(relic);
		return EchoAccessorySystem.contains(accessories, ModItems.VIKING_ANTLER_COMB_ACCESSORY) ? base * 80 / 100 : base;
	}

	public static int summonCost(ItemStack relic, List<ItemStack> accessories) {
		return (int)Math.ceil(BASE_SUMMON_COST * costPercent(relic, accessories) / 100.0);
	}

	public static double healCost(ItemStack relic, List<ItemStack> accessories) {
		return BASE_HEAL_COST * costPercent(relic, accessories) / 100.0;
	}

	public static boolean consume(ItemStack summoner, int amount) {
		int current = amount(summoner);
		if (amount < 0 || current < amount) {
			return false;
		}
		setAmount(summoner, current - amount);
		return true;
	}

	private static double fractionalDebt(ItemStack summoner) {
		return Math.max(0, summoner.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
				.copyTag().getDoubleOr(FRACTION_KEY, 0.0));
	}

	public static boolean canConsumeFractional(ItemStack summoner, double cost) {
		double available = amount(summoner) - fractionalDebt(summoner);
		return cost == 0 || (cost > 0 && available > 0 && cost <= available + ROUNDING_EPSILON);
	}

	public static boolean consumeFractional(ItemStack summoner, double cost) {
		if (!canConsumeFractional(summoner, cost)) return false;
		if (cost == 0) return true;
		double total = fractionalDebt(summoner) + cost;
		int whole = (int)Math.floor(total + ROUNDING_EPSILON);
		int remaining = amount(summoner) - whole;
		CustomData.update(DataComponents.CUSTOM_DATA, summoner, tag -> {
			tag.putInt(FUEL_KEY, remaining);
			tag.putDouble(FRACTION_KEY, Math.max(0, total - whole));
		});
		return true;
	}

	public static void copyState(ItemStack source, ItemStack target) {
		int fuel = amount(source);
		double fraction = fractionalDebt(source);
		CustomData.update(DataComponents.CUSTOM_DATA, target, tag -> {
			tag.putInt(FUEL_KEY, fuel);
			tag.putDouble(FRACTION_KEY, fraction);
		});
	}

	public static boolean isFuel(ItemStack stack) {
		return stack.is(Items.ROTTEN_FLESH) || stack.is(Items.SOUL_SAND) || stack.is(Items.SOUL_SOIL);
	}

	public static int value(ItemStack stack) {
		if (stack.is(Items.ROTTEN_FLESH)) return 20;
		if (stack.is(Items.SOUL_SAND) || stack.is(Items.SOUL_SOIL)) return 50;
		return 0;
	}
}
