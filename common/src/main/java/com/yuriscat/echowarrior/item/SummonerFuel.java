package com.yuriscat.echowarrior.item;

import com.yuriscat.echowarrior.ModItems;
import com.yuriscat.echowarrior.config.TunerConfig;
import com.yuriscat.echowarrior.config.TunerSchema;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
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
				? EchoGearConfig.get().combCostPercent(base) : base;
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
			var id = Identifier.tryParse(entry.getKey());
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
