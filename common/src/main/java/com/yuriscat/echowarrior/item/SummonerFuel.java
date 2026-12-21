package com.yuriscat.echowarrior.item;

import com.yuriscat.echowarrior.ModItems;
import com.yuriscat.echowarrior.config.TunerConfig;
import com.yuriscat.echowarrior.config.TunerSchema;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

public final class SummonerFuel {
	private static final String FUEL_KEY = "EchoWarriorFuel";
	private static final String FRACTION_KEY = "EchoWarriorFuelFraction";
	private static final double ROUNDING_EPSILON = 1.0E-9;

	private SummonerFuel() {
	}

	public static int capacity() { return TunerConfig.integer("capacity"); }

	public static int amount(ItemStack summoner) {
		// Lowering capacity stops conversion. A previously earned surplus remains spendable.
		return Math.clamp(summoner.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
				.copyTag().getIntOr(FUEL_KEY, 0), 0, (int)TunerSchema.field("capacity").max());
	}

	public static void setAmount(ItemStack summoner, int amount) {
		int clamped = Math.clamp(amount, 0, capacity());
		CustomData.update(DataComponents.CUSTOM_DATA, summoner, tag -> tag.putInt(FUEL_KEY, clamped));
	}

	public static int costPercent(ItemStack relic, List<ItemStack> accessories) {
		int base = EchoRelicState.summonCostPercent(relic);
		return EchoAccessorySystem.contains(accessories, ModItems.VIKING_ANTLER_COMB_ACCESSORY)
				? (int)Math.max(0, Math.floor(base * (1 - 0.2 * EchoGearConfig.get().accessories()))) : base;
	}

	public static int summonCost(ItemStack relic, List<ItemStack> accessories) {
		return summonCost(costPercent(relic, accessories));
	}

	public static int summonCost(int percent) {
		return (int)Math.ceil(TunerConfig.integer("summonCost") * (double)percent / 100);
	}

	public static double healCost(ItemStack relic, List<ItemStack> accessories) {
		return healCost(costPercent(relic, accessories));
	}

	public static double healCost(int percent) {
		return TunerConfig.value("healCost") * percent / 100;
	}

	public static boolean consume(ItemStack summoner, int amount) {
		int current = amount(summoner);
		if (amount < 0 || current < amount) {
			return false;
		}
		if (amount != 0) CustomData.update(DataComponents.CUSTOM_DATA, summoner, tag -> tag.putInt(FUEL_KEY, current - amount));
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
		if (stack.is(Items.ROTTEN_FLESH)) return TunerConfig.integer("fleshFuel");
		if (stack.is(Items.SOUL_SAND) || stack.is(Items.SOUL_SOIL)) return TunerConfig.integer("soulFuel");
		return 0;
	}
}
