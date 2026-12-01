package com.yuriscat.echowarrior.compat.entity;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import com.yuriscat.echowarrior.compat.EchoWarrior1211;
import com.yuriscat.echowarrior.compat.item.EchoSkillScaling1211;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

final class VikingPlunder1211 {
	static final TagKey<EntityType<?>> RAIDER_TARGETS = TagKey.create(Registries.ENTITY_TYPE, EchoWarrior1211.id("viking_raider_targets"));
	private static final TagKey<EntityType<?>> BOSSES = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("c", "bosses"));
	private static final String PLUNDERED = "echo_warrior.viking_plundered";
	// Reloads replace loot table instances. Never hold an old world's registry by its key alone.
	private static final Map<LootTable, LootTable> CACHE = new WeakHashMap<>();

	static void trySteal(ServerLevel level, VikingBerserkerEchoEntity1211 echo, LivingEntity victim, DamageSource source) {
		if (!eligibleTarget(victim, VikingPlunderConfig1211.allowBossPlunder()) || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) return;
		var state = EchoCombatState1211.of(victim);
		var identity = echo.plunderIdentity();
		boolean shared = VikingPlunderConfig1211.sharePlunderHistory();
		// Legacy saves only identify the victim, so that history belongs to the shared tier.
		boolean previouslyPlundered = state.plunderedBy(identity, shared) || shared && victim.getTags().contains(PLUNDERED);
		double chance = EchoSkillScaling1211.vikingPlunderChance(echo.getAttributeValue(Attributes.ATTACK_DAMAGE), previouslyPlundered);
		if (echo.getRandom().nextDouble() >= chance) return;
		var key = victim.getLootTable();
		if (key == null) return;
		var original = level.getServer().reloadableRegistries().getLootTable(key);
		LootTable eligible = CACHE.computeIfAbsent(original, table -> buildTable(level, table));
		if (eligible == LootTable.EMPTY) return;
		var params = new LootParams.Builder(level)
				.withParameter(LootContextParams.THIS_ENTITY, victim)
				.withParameter(LootContextParams.ORIGIN, victim.position())
				.withParameter(LootContextParams.DAMAGE_SOURCE, source)
				.withParameter(LootContextParams.ATTACKING_ENTITY, echo)
				.withParameter(LootContextParams.DIRECT_ATTACKING_ENTITY, echo);
		if (echo.getOwner() instanceof Player owner)
			params.withParameter(LootContextParams.LAST_DAMAGE_PLAYER, owner).withLuck(owner.getLuck());
		var items = eligible.getRandomItems(params.create(LootContextParamSets.ENTITY), echo.getRandom());
		if (items.isEmpty()) return;
		ItemStack chosen = items.get(echo.getRandom().nextInt(items.size())).copyWithCount(1);
		if (victim.spawnAtLocation(chosen) != null) state.recordPlunder(identity);
	}

	static boolean eligibleTarget(LivingEntity victim, boolean allowBoss) {
		return !(victim instanceof Player) && (allowBoss || !victim.getType().builtInRegistryHolder().is(BOSSES));
	}

	static LootTable buildTable(ServerLevel level, LootTable original) {
		var ops = level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
		var encoded = LootTable.DIRECT_CODEC.encodeStart(ops, original).result();
		if (encoded.isEmpty()) return LootTable.EMPTY;
		JsonObject table = encoded.get().getAsJsonObject();
		filterTable(level, table, new HashSet<>());
		return LootTable.DIRECT_CODEC.parse(ops, table).result().orElse(LootTable.EMPTY);
	}

	private static void filterTable(ServerLevel level, JsonObject table, Set<String> ancestors) {
		for (var poolNode : array(table, "pools")) {
			JsonObject pool = poolNode.getAsJsonObject();
			filterEntries(level, array(pool, "entries"), lootingBonus(table) || lootingBonus(pool), ancestors);
		}
	}

	private static void filterEntries(ServerLevel level, JsonArray entries, boolean inherited, Set<String> ancestors) {
		for (int i = 0; i < entries.size(); i++) {
			JsonObject entry = entries.get(i).getAsJsonObject();
			if (inherited || lootingBonus(entry)) continue;
			if (entry.has("children")) {
				filterEntries(level, entry.getAsJsonArray("children"), false, ancestors);
				continue;
			}
			if ("minecraft:loot_table".equals(entry.get("type").getAsString())) {
				JsonElement nested = entry.get("value");
				if (nested.isJsonObject()) {
					filterTable(level, nested.getAsJsonObject(), ancestors);
					continue;
				}
				String id = nested.getAsString();
				if (ancestors.size() < 32 && ancestors.add(id)) {
					var key = ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.parse(id));
					LootTable child = level.getServer().reloadableRegistries().getLootTable(key);
					var ops = level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
					var encoded = LootTable.DIRECT_CODEC.encodeStart(ops, child).result();
					if (encoded.isPresent()) {
						filterTable(level, encoded.get().getAsJsonObject(), ancestors);
						entry.add("value", encoded.get());
						ancestors.remove(id);
						continue;
					}
					ancestors.remove(id);
				}
			}
			// An empty entry preserves alternatives, weights and failed checks without making any item.
			JsonObject empty = new JsonObject();
			empty.addProperty("type", "minecraft:empty");
			for (String field : new String[]{"conditions", "weight", "quality"})
				if (entry.has(field)) empty.add(field, entry.get(field));
			entries.set(i, empty);
		}
	}

	private static boolean lootingBonus(JsonObject node) {
		for (var condition : array(node, "conditions")) {
			JsonObject c = condition.getAsJsonObject();
			if (matches(c, "condition", "minecraft:random_chance_with_enchanted_bonus")
					&& matches(c, "enchantment", "minecraft:looting")) return true;
		}
		for (var function : array(node, "functions")) {
			JsonObject f = function.getAsJsonObject();
			if (matches(f, "function", "minecraft:enchanted_count_increase")
					&& matches(f, "enchantment", "minecraft:looting")) return true;
		}
		return false;
	}

	private static boolean matches(JsonObject object, String key, String value) {
		return object.has(key) && object.get(key).isJsonPrimitive() && value.equals(object.get(key).getAsString());
	}

	private static JsonArray array(JsonObject node, String key) {
		return node.has(key) ? node.getAsJsonArray(key) : new JsonArray();
	}
}
