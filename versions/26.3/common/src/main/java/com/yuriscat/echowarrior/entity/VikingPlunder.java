package com.yuriscat.echowarrior.entity;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import com.yuriscat.echowarrior.EchoWarrior;
import com.yuriscat.echowarrior.item.EchoSkillScaling;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

final class VikingPlunder {
	static final TagKey<EntityType<?>> RAIDER_TARGETS = TagKey.create(Registries.ENTITY_TYPE, EchoWarrior.id("viking_raider_targets"));
	private static final TagKey<EntityType<?>> BOSSES = TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath("c", "bosses"));
	private static final String PLUNDERED = "echo_warrior.viking_plundered";
	// Reloads replace loot table instances. Never hold an old world's registry by its key alone.
	private static final Map<LootTable, LootTable> CACHE = new WeakHashMap<>();

	static void trySteal(ServerLevel level, VikingBerserkerEchoEntity echo, LivingEntity victim, DamageSource source) {
		if (!eligibleTarget(victim, VikingPlunderConfig.allowBossPlunder()) || !level.getGameRules().get(GameRules.MOB_DROPS)) return;
		var state = EchoCombatState.of(victim);
		var identity = echo.plunderIdentity();
		boolean shared = VikingPlunderConfig.sharePlunderHistory();
		// Legacy saves only identify the victim, so that history belongs to the shared tier.
		boolean previouslyPlundered = state.plunderedBy(identity, shared) || shared && victim.entityTags().contains(PLUNDERED);
		double chance = EchoSkillScaling.vikingPlunderChance(echo.getAttributeValue(Attributes.ATTACK_DAMAGE), previouslyPlundered);
		if (echo.getRandom().nextDouble() >= chance) return;
		var key = victim.getLootTable();
		if (key.isEmpty()) return;
		var original = level.getServer().reloadableRegistries().getLootTable(key.get());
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
		if (victim.spawnAtLocation(level, chosen) != null) state.recordPlunder(identity);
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
					var key = ResourceKey.create(Registries.LOOT_TABLE, Identifier.parse(id));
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
			for (String field : new String[]{"condition", "weight", "quality"})
				if (entry.has(field)) empty.add(field, entry.get(field));
			entries.set(i, empty);
		}
	}

	private static boolean lootingBonus(JsonObject node) {
		return hasBonus(node.get("condition"), "minecraft:random_chance_with_enchanted_bonus")
				|| hasBonus(node.get("modifier"), "minecraft:enchanted_count_increase");
	}

	private static boolean hasBonus(JsonElement expression, String bonusType) {
		if (expression == null) return false;
		if (expression.isJsonArray()) {
			for (var part : expression.getAsJsonArray()) if (hasBonus(part, bonusType)) return true;
			return false;
		}
		if (!expression.isJsonObject()) return false;
		JsonObject object = expression.getAsJsonObject();
		if (matches(object, "type", bonusType)) return matches(object, "enchantment", "minecraft:looting");
		return (matches(object, "type", "minecraft:all_of") || matches(object, "type", "minecraft:any_of"))
				&& hasBonus(object.get("terms"), bonusType);
	}

	private static boolean matches(JsonObject object, String key, String value) {
		return object.has(key) && object.get(key).isJsonPrimitive() && value.equals(object.get(key).getAsString());
	}

	private static JsonArray array(JsonObject node, String key) {
		return node.has(key) ? node.getAsJsonArray(key) : new JsonArray();
	}
}
