package com.yuriscat.echowarrior.compat.entity;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.world.level.storage.loot.*;
import com.yuriscat.echowarrior.compat.mixin.VikingLootContextInvoker1201;
import com.yuriscat.echowarrior.compat.EchoWarrior1201;
import com.yuriscat.echowarrior.compat.item.EchoSkillScaling1201;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.WeakHashMap;

public final class VikingPlunder1201 {
    private static final String FILTERED_REFERENCE = "internal/viking_plunder/filtered/";
    private static BiFunction<ResourceLocation, JsonObject, LootTable> tableDecoder =
            (id, json) -> LootDataType.TABLE.parser().fromJson(json, LootTable.class);

    /** Forge's patched loot-pool parser needs its table ID and active pool-naming context. */
    public static void installTableDecoder(BiFunction<ResourceLocation, JsonObject, LootTable> decoder) {
        tableDecoder = decoder;
    }

	static final TagKey<EntityType<?>> RAIDER_TARGETS = TagKey.create(Registries.ENTITY_TYPE, EchoWarrior1201.id("viking_raider_targets"));
	private static final TagKey<EntityType<?>> BOSSES = TagKey.create(Registries.ENTITY_TYPE, new ResourceLocation("c", "bosses"));
	private static final String PLUNDERED = "echo_warrior.viking_plundered";
	// Reloads replace loot table instances. Never hold an old world's registry by its key alone.
	private static final Map<LootTable, Map<ResourceLocation, LootTable>> CACHE = new WeakHashMap<>();

	static void trySteal(ServerLevel level, VikingBerserkerEchoEntity1201 echo, LivingEntity victim, DamageSource source) {
		if (!eligibleTarget(victim, VikingPlunderConfig1201.allowBossPlunder()) || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) return;
		var state = EchoCombatState1201.of(victim);
		var identity = echo.plunderIdentity();
		boolean shared = VikingPlunderConfig1201.sharePlunderHistory();
		// Legacy saves only identify the victim, so that history belongs to the shared tier.
		boolean previouslyPlundered = state.plunderedBy(identity, shared) || shared && victim.getTags().contains(PLUNDERED);
		double chance = EchoSkillScaling1201.vikingPlunderChance(echo.getAttributeValue(Attributes.ATTACK_DAMAGE), previouslyPlundered);
		if (echo.getRandom().nextDouble() >= chance) return;
		var params = new LootParams.Builder(level)
				.withParameter(LootContextParams.THIS_ENTITY, victim)
				.withParameter(LootContextParams.ORIGIN, victim.position())
				.withParameter(LootContextParams.DAMAGE_SOURCE, source)
				.withParameter(LootContextParams.KILLER_ENTITY, echo)
				.withParameter(LootContextParams.DIRECT_KILLER_ENTITY, echo);
		if (echo.getOwner() instanceof Player owner)
			params.withParameter(LootContextParams.LAST_DAMAGE_PLAYER, owner).withLuck(owner.getLuck());
		var items = roll(level.getServer().getLootData(), victim.getLootTable(), params.create(LootContextParamSets.ENTITY), echo.getRandom());
		if (items.isEmpty()) return;
		ItemStack chosen = items.get(echo.getRandom().nextInt(items.size())).copyWithCount(1);
		if (victim.spawnAtLocation(chosen) != null) state.recordPlunder(identity);
	}

    static List<ItemStack> roll(LootDataResolver original, ResourceLocation lootId, LootParams params, RandomSource random) {
        LootTable eligible = filteredTable(lootId, original.getLootTable(lootId));
        LootDataResolver filtered = new LootDataResolver() {
            @SuppressWarnings("unchecked")
            @Override public <T> T getElement(LootDataId<T> key) {
                return key.type() == LootDataType.TABLE ? (T)getLootTable(key.location()) : original.getElement(key);
            }
            @Override public LootTable getLootTable(ResourceLocation id) {
                // The private names exist only in our derived tables. Eligible branches use the raw registry directly,
                // so a looting bonus inherited from a pool or parent entry applies to *all* its nested drops.
                if (!id.getNamespace().equals(EchoWarrior1201.MOD_ID) || !id.getPath().startsWith(FILTERED_REFERENCE))
                    return original.getLootTable(id);
                String path = id.getPath().substring(FILTERED_REFERENCE.length());
                int separator = path.indexOf('/');
                if (separator < 1) return LootTable.EMPTY;
                var sourceId = new ResourceLocation(path.substring(0, separator), path.substring(separator + 1));
                return filteredTable(sourceId, original.getLootTable(sourceId));
            }
        };
        var context = VikingLootContextInvoker1201.echoWarrior$plunderContext(params, random, filtered);
        var items = new ArrayList<ItemStack>();
        eligible.getRandomItemsRaw(context, items::add);
        return items;
    }

	static boolean eligibleTarget(LivingEntity victim, boolean allowBoss) {
		return !(victim instanceof Player) && (allowBoss || !victim.getType().builtInRegistryHolder().is(BOSSES));
	}

    private static synchronized LootTable filteredTable(ResourceLocation id, LootTable original) {
        if (original == LootTable.EMPTY) return original;
        var names = CACHE.computeIfAbsent(original, ignored -> new HashMap<>());
        return names.computeIfAbsent(id, tableId -> {
            var parser = LootDataType.TABLE.parser();
            JsonObject json = parser.toJsonTree(original, LootTable.class).getAsJsonObject();
            for (var element : array(json, "pools")) {
                var pool = element.getAsJsonObject();
                if (!lootingBonus(json) && !lootingBonus(pool)) filterEntries(array(pool, "entries"));
            }
            return tableDecoder.apply(tableId, json);
        });
    }

    private static void filterEntries(JsonArray entries) {
        for (int i = 0; i < entries.size(); i++) {
            var entry = entries.get(i).getAsJsonObject();
            if (lootingBonus(entry)) continue;
            if (matches(entry, "type", "minecraft:loot_table")) {
                ResourceLocation id = new ResourceLocation(entry.get("name").getAsString());
                entry.addProperty("name", EchoWarrior1201.id(FILTERED_REFERENCE + id.getNamespace() + "/" + id.getPath()).toString());
                continue;
            }
            if (entry.has("children")) {
                filterEntries(entry.getAsJsonArray("children"));
                continue;
            }
            var empty = new JsonObject();
            empty.addProperty("type", "minecraft:empty");
            for (var field : new String[]{"conditions", "weight", "quality"})
                if (entry.has(field)) empty.add(field, entry.get(field));
            entries.set(i, empty);
        }
    }

    private static boolean lootingBonus(JsonObject node) {
        for (var condition : array(node, "conditions"))
            if (matches(condition.getAsJsonObject(), "condition", "minecraft:random_chance_with_looting")) return true;
        for (var function : array(node, "functions"))
            if (matches(function.getAsJsonObject(), "function", "minecraft:looting_enchant")) return true;
        return false;
    }

	private static boolean matches(JsonObject object, String key, String value) {
		return object.has(key) && object.get(key).isJsonPrimitive() && value.equals(object.get(key).getAsString());
	}

	private static JsonArray array(JsonObject node, String key) {
		return node.has(key) ? node.getAsJsonArray(key) : new JsonArray();
	}
}
