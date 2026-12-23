package com.yuriscat.echowarrior.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;

import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Typed JSON shared by server files and portable snapshots. Never accepts Java class names or paths. */
public final class TunerJson {
	public static final int MAX_BYTES = 256 * 1024;
	private static final String FORMAT = "echo-warrior.tuner";
	private static final String PREVIEW = "echo-warrior.tablet-preview";
	private static final Gson JSON = new GsonBuilder().serializeNulls().disableHtmlEscaping().setPrettyPrinting().create();
	private static final Map<String, List<String>> OPTIONS = Map.of(
			"weaponAreaEffectMode", List.of("restore", "party", "balanced"),
			"pvpStyle", List.of("cooperation", "brief", "conflict"),
			"death", List.of("none", "clearXp", "dropLevel"));

	private TunerJson() {}

	public static String exportSettings(Map<String, Double> overrides) {
		var values = TunerSchema.normalize(overrides);
		var root = new JsonObject();
		root.addProperty("format", FORMAT);
		root.addProperty("version", 2);
		var settings = new JsonObject();
		for (String key : TunerSchema.keys()) settings.add(key, encode(key, values));
		settings.add(TunerSchema.FUEL_LIST, encodeFuels(values));
		root.add("settings", settings);
		return text(root);
	}

	public static Map<String, Double> importSettings(String json) {
		if (json == null || json.length() > MAX_BYTES || json.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES)
			throw new IllegalArgumentException("Tuner file exceeds 256 KiB");
		var root = parseObject(json);
		if (!root.keySet().equals(Set.of("format", "version", "settings")) || !root.get("settings").isJsonObject())
			throw new IllegalArgumentException("Expected a complete tuner snapshot");
		boolean preview = new JsonPrimitive(PREVIEW).equals(root.get("format"));
		if (!preview && !new JsonPrimitive(FORMAT).equals(root.get("format")))
			throw new IllegalArgumentException("Unknown tuner format");
		var settings = root.getAsJsonObject("settings");
		double version = number(root.get("version"), "version");
		if (preview && version == 1) {
			var protection = settings.remove("protectOthers");
			if (!isBoolean(protection) || settings.has("pvpStyle"))
				throw new IllegalArgumentException("Invalid legacy PvP setting");
			settings.addProperty("pvpStyle", protection.getAsBoolean() ? "brief" : "conflict");
		} else if (version != 1 && version != 2) {
			throw new IllegalArgumentException("Unsupported tuner version");
		}
		// 0.6.0 (and the first offline tablets) stored one combined sand/soil price.
		if (preview && (settings.has("soulFuel") || settings.has("fleshFuel")) || !preview && version == 1) {
			if (!settings.has("soulFuel") || !settings.has("fleshFuel")
					|| !preview && (settings.has("weaponWear") || settings.has("armorWear") || settings.has(TunerSchema.FUEL_LIST)))
				throw new IllegalArgumentException("Incomplete legacy tuner snapshot");
			var fuels = encodeFuels(decodeFuels(settings, Map.of(), true));
			settings.remove("soulFuel");
			settings.remove("fleshFuel");
			settings.add(TunerSchema.FUEL_LIST, fuels);
			if (!settings.has("weaponWear") && !settings.has("armorWear")) {
				settings.addProperty("weaponWear", 50);
				settings.addProperty("armorWear", 50);
			}
		}
		if (settings.size() != TunerSchema.keys().size() + 1 || !settings.has(TunerSchema.FUEL_LIST))
			throw new IllegalArgumentException("Incomplete tuner snapshot");
		var values = new HashMap<String, Double>();
		for (String key : TunerSchema.keys()) {
			if (!settings.has(key)) throw new IllegalArgumentException("Missing setting " + key);
			if (preview && key.equals("death")) values.put(key, number(settings.get(key), key));
			else decode(key, settings.get(key), values);
		}
		return TunerSchema.normalize(decodeFuels(settings, values, false));
	}

	static JsonObject encodeFuels(Map<String, Double> values) {
		var fuels = new JsonObject();
		TunerSchema.fuels(values).forEach(fuels::addProperty);
		return fuels;
	}

	private static int points(JsonElement value) {
		double amount = number(value, "fuel value");
		if (amount < 1 || amount > 1000 || amount != Math.rint(amount))
			throw new IllegalArgumentException("Fuel values must be integers from 1 to 1000");
		return (int)amount;
	}

	static Map<String, Double> decodeFuels(JsonObject obj, Map<String, Double> values, boolean legacyPreview) {
		var table = new HashMap<String, Integer>();
		if (!obj.has(TunerSchema.FUEL_LIST) || legacyPreview) {
			int soul = obj.has("soulFuel") ? points(obj.get("soulFuel")) : 50;
			table.put("minecraft:soul_sand", soul);
			table.put("minecraft:soul_soil", soul);
			table.put("minecraft:rotten_flesh", obj.has("fleshFuel") ? points(obj.get("fleshFuel")) : 20);
		}
		if (obj.has(TunerSchema.FUEL_LIST)) {
			var fuels = obj.get(TunerSchema.FUEL_LIST);
			if (!fuels.isJsonObject()) throw new IllegalArgumentException("Expected item ID to fuel value map");
			fuels.getAsJsonObject().entrySet().forEach(e -> table.put(e.getKey(), points(e.getValue())));
		}
		return TunerSchema.withFuels(values, table);
	}

	public static String choice(String key, int index) { return OPTIONS.get(key).get(index); }

	static JsonElement encode(String key, Map<String, Double> values) {
		var field = TunerSchema.field(key);
		if (key.contains(".") && !values.containsKey(key)) return JsonNull.INSTANCE;
		double value = values.getOrDefault(key, field.start());
		return switch (field.kind()) {
			case LIST -> throw new IllegalArgumentException("Expected scalar setting");
			case SWITCH -> new JsonPrimitive(value == 1);
			case CHOICE -> new JsonPrimitive(choice(key, (int)value));
			case NUMBER -> value == Math.rint(value) ? new JsonPrimitive((long)value) : new JsonPrimitive(value);
		};
	}

	static void decode(String key, JsonElement element, Map<String, Double> values) {
		if (element.isJsonNull() && key.contains(".")) return;
		double value = switch (TunerSchema.field(key).kind()) {
			case LIST -> throw new IllegalArgumentException("Expected scalar setting");
			case SWITCH -> {
				if (!isBoolean(element)) throw new IllegalArgumentException("Expected boolean " + key);
				yield element.getAsBoolean() ? 1 : 0;
			}
			case CHOICE -> {
				if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString())
					throw new IllegalArgumentException("Expected named choice " + key);
				int index = OPTIONS.get(key).indexOf(element.getAsString());
				if (index < 0) throw new IllegalArgumentException("Unknown choice " + key);
				yield index;
			}
			case NUMBER -> number(element, key);
		};
		values.put(key, value);
	}

	private static boolean isBoolean(JsonElement element) {
		return element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isBoolean();
	}

	static double number(JsonElement element, String key) {
		if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber())
			throw new IllegalArgumentException("Expected number " + key);
		double n = element.getAsDouble();
		if (!Double.isFinite(n) || element.getAsBigDecimal().compareTo(BigDecimal.valueOf(n)) != 0)
			throw new IllegalArgumentException("Unrepresentable value for " + key);
		return n;
	}

	static String text(JsonObject obj) { return JSON.toJson(obj) + "\n"; }

	static JsonObject parseObject(String json) {
		try (var reader = new JsonReader(new StringReader(json))) {
			reader.setStrictness(Strictness.STRICT);
			JsonElement result = read(reader, 0);
			if (!result.isJsonObject() || reader.peek() != JsonToken.END_DOCUMENT)
				throw new IllegalArgumentException("Expected one JSON object");
			return result.getAsJsonObject();
		} catch (IOException | IllegalStateException ex) {
			throw new IllegalArgumentException("Invalid tuner JSON", ex);
		}
	}

	// Gson's tree parser accepts duplicate names. Reject them before a conflicting value can disappear.
	private static JsonElement read(JsonReader reader, int depth) throws IOException {
		if (depth > 64) throw new IllegalArgumentException("Too many nested JSON values");
		return switch (reader.peek()) {
			case BEGIN_OBJECT -> {
				reader.beginObject();
				var obj = new JsonObject();
				while (reader.hasNext()) {
					String name = reader.nextName();
					if (obj.has(name)) throw new IllegalArgumentException("Duplicate property " + name);
					obj.add(name, read(reader, depth + 1));
				}
				reader.endObject();
				yield obj;
			}
			case BEGIN_ARRAY -> {
				reader.beginArray();
				var array = new JsonArray();
				while (reader.hasNext()) array.add(read(reader, depth + 1));
				reader.endArray();
				yield array;
			}
			case BOOLEAN -> new JsonPrimitive(reader.nextBoolean());
			case NUMBER -> new JsonPrimitive(new BigDecimal(reader.nextString()));
			case STRING -> new JsonPrimitive(reader.nextString());
			case NULL -> { reader.nextNull(); yield JsonNull.INSTANCE; }
			default -> throw new IllegalArgumentException("Expected JSON value");
		};
	}
}
