package com.yuriscat.echowarrior.config;

import com.google.gson.JsonObject;
import com.yuriscat.echowarrior.item.EchoGearConfig;
import com.yuriscat.echowarrior.item.EchoProgressionConfig;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

/** No Minecraft process, server installation, or real user config required. */
public final class TunerStorageTest {
	private static int checks;
	private static final String MARKER = ".echo_warrior-tuner.pending";

	public static void main(String[] args) throws Exception {
		Path root = Path.of(args[0]);
		roundTrip();
		fuelTable(Files.createDirectory(root.resolve("fuels")));
		loadAndSave(Files.createDirectory(root.resolve("store")));
		broken(Files.createDirectory(root.resolve("broken")));
		recovery(Files.createDirectory(root.resolve("recovery")));
		if (System.getProperty("os.name").startsWith("Windows")) failReplacement(Files.createDirectory(root.resolve("locked")));
		System.out.println("TUNER STORAGE PASSED checks=" + checks + " keys=" + TunerSchema.keys().size());
	}

	private static void fuelTable(Path dir) throws IOException {
		Path tuner = dir.resolve("echo_warrior-tuner.json");
		Files.writeString(tuner, "{\"soulFuel\":63,\"fleshFuel\":11,\"note\":true}");
		var old = TunerStore.load(dir);
		check(TunerSchema.fuels(old).equals(Map.of("minecraft:soul_sand", 63, "minecraft:soul_soil", 63, "minecraft:rotten_flesh", 11)));
		var custom = Map.of("minecraft:soul_sand", 70, "knightlib:small_essence", 25, "knightlib:great_essence", 100);
		var edited = TunerSchema.withFuels(Map.of("armorWear", 0d, "weaponWear", 72.5), custom);
		TunerStore.save(edited);
		check(TunerStore.load(dir).equals(edited));
		check(TunerSchema.fuels(edited).equals(custom));
		var disk = TunerJson.parseObject(Files.readString(tuner));
		check(!disk.has("soulFuel") && !disk.has("fleshFuel") && disk.has("note"));
		check(disk.getAsJsonObject("customFuels").size() == 3);
		check(TunerJson.importSettings(TunerJson.exportSettings(edited)).equals(edited));
		var empty = TunerSchema.withFuels(Map.of(), Map.of());
		TunerStore.save(empty);
		check(TunerSchema.fuels(TunerStore.load(dir)).isEmpty());
		check(TunerSchema.fuels(TunerJson.importSettings(TunerJson.exportSettings(empty))).isEmpty());
		TunerStore.save(Map.of());
		check(TunerSchema.fuels(TunerStore.load(dir)).equals(TunerSchema.DEFAULT_FUELS));
		var oldFile = TunerJson.parseObject(TunerJson.exportSettings(Map.of()));
		oldFile.addProperty("version", 1);
		var settings = oldFile.getAsJsonObject("settings");
		settings.remove("customFuels");
		settings.remove("weaponWear");
		settings.remove("armorWear");
		settings.addProperty("soulFuel", 63);
		settings.addProperty("fleshFuel", 11);
		check(TunerJson.importSettings(oldFile.toString()).equals(old));
		for (String bad : new String[]{"minecraft:air", "bad", "a:", "Mod:Upper", "x:m n", "x:"+ "a".repeat(191)})
			expect(IllegalArgumentException.class, () -> TunerSchema.withFuels(Map.of(), Map.of(bad, 8)));
		for (String bad : new String[]{"null","[]","{\"x:y\":0}","{\"x:y\":1.5}","{\"x:y\":1001}","{\"x:y\":5,\"x:y\":8}"}) {
			var broken = "{\"customFuels\":" + bad + "}";
			Files.writeString(tuner, broken);
			TunerStore.load(dir);
			expect(TunerStore.InvalidConfigException.class, () -> TunerStore.save(edited));
			check(Files.readString(tuner).equals(broken));
		}
	}

	private static void roundTrip() {
		check(TunerSchema.keys().size() == 89);
		for (int i = 0; i <= 500; i++) {
			var settings = new com.yuriscat.echowarrior.item.EchoGearConfig.Settings(Map.of("accessoryEffect", (double)i));
			for (int base : new int[]{85, 100}) check(settings.combCostPercent(base) == base * (500 - i) / 500);
		}
		for (double i : new double[]{299.9999, 300.0001, 495.0, 499.9999, 1000.0}) {
			var settings = new com.yuriscat.echowarrior.item.EchoGearConfig.Settings(Map.of("accessoryEffect", i));
			check(settings.combCostPercent(100) == (i < 300 ? 40 : i < 495 ? 39 : i == 495 ? 1 : 0));
		}
		var defaults = TunerJson.exportSettings(Map.of());
		check(TunerJson.importSettings("\ufeff" + defaults).isEmpty());
		var all = new HashMap<String, Double>();
		for (String key : TunerSchema.keys()) all.put(key, TunerSchema.field(key).max());
		all.put("roman_legionary.attack", 1d);
		all.put("aztec_warrior.move", .0001);
		var portable = TunerJson.exportSettings(all);
		check(TunerJson.importSettings(portable).equals(TunerSchema.normalize(all)));
		var root = TunerJson.parseObject(portable);
		var values = root.getAsJsonObject("settings");
		check(values.size() == 90 && values.get("roman_legionary.attack").getAsDouble() == 1);
		check(values.get("weaponAreaEffectMode").getAsString().equals("balanced"));
		check(values.get("pvpStyle").getAsString().equals("conflict"));
		for (String bad : new String[]{"", "{}", "[]", defaults + "{}", defaults + "// tail",
				defaults.replace("\"maxLevel\": 100", "\"maxLevel\": 101,\"maxLevel\": 100"),
				defaults.replace("\"maxLevel\": 100", "\"other\": 100"),
				defaults.replace("\"maxLevel\": 100", "\"maxLevel\": \"100\""),
				defaults.replace("\"maxLevel\": 100", "\"maxLevel\": 100.01"),
				defaults.replace("\"maxLevel\": 100", "\"maxLevel\": 1e340"),
				defaults.replace("\"maxLevel\": 100", "\"maxLevel\": 1000000.00000000000000000001"),
				defaults.replace("\"version\": 2", "\"version\": 9"),
				defaults.replace("\"brief\"", "\"unknown\""),
				defaults.replace("\"assistXP\": false", "\"assistXP\": 0"),
				defaults.replace("\"attack\": 1", "\"attack\": null"),
				defaults.replace("\"attack\": 1", "\"attack\": 0.00001"),
				defaults.replace("\"maxLevel\": 100,", ""),
				" ".repeat(TunerJson.MAX_BYTES) + defaults, "[".repeat(90) + "0" + "]".repeat(90)}) {
			expect(IllegalArgumentException.class, () -> TunerJson.importSettings(bad));
		}
		root.addProperty("format", "echo-warrior.tablet-preview");
		root.addProperty("version", 2);
		values.addProperty("death", 2);
		check(TunerJson.importSettings(root.toString()).equals(TunerSchema.normalize(all)));
		root.addProperty("version", 1);
		values.remove("pvpStyle");
		values.addProperty("protectOthers", true);
		check(!TunerJson.importSettings(root.toString()).containsKey("pvpStyle"));
		values.addProperty("protectOthers", false);
		check(TunerJson.importSettings(root.toString()).get("pvpStyle") == 2);
	}

	private static void loadAndSave(Path dir) throws IOException {
		Path binding = dir.resolve("echo_warrior-bindings.json");
		Path equipment = dir.resolve("echo_warrior-equipment.json");
		Path viking = dir.resolve("echo_warrior-viking.json");
		Path others = dir.resolve("echo_warrior-tuner.json");
		Path level = dir.resolve("echo_warrior-progression.json");
		String legacy = "{\"maxLivingEchoesPerController\":2000000,\"custom\":[1,null,{\"backup\":\"留下\"}]}";
		Files.writeString(binding, legacy);
		Files.writeString(equipment, "{\"schemaVersion\":1,\"armorInheritance\":42.13756}");
		Files.writeString(viking, "{\"_remarks\":\"说明\",\"sharePlunderHistory\":false}");
		Files.writeString(level, "{\"maxLevel\":2000,\"future\":null}");
		var old = TunerStore.load(dir);
		check(old.size() == 4 && old.get("maxLivingEchoesPerController") == 2_000_000 && old.get("sharePlunderHistory") == 0);
		check(EchoGearConfig.get().armorInheritance == 42.13756 && EchoProgressionConfig.maxLevel() == 2000);
		check(Files.readString(binding).equals(legacy));
		var edited = new HashMap<>(old);
		edited.put("maxLevel", 1_000_000d);
		edited.put("maxLivingEchoesPerController", 2d);
		edited.put("weaponAreaEffectMode", 1d);
		edited.put("allowBossPlunder", 1d);
		edited.put("health", 2d);
		edited.put("roman_legionary.health", 2d);
		TunerStore.save(edited);
		check(EchoProgressionConfig.maxLevel() == 1_000_000 && EchoGearConfig.get().weaponAreaEffectMode.equals("party"));
		check(Files.readString(binding).contains("留下") && Files.readString(level).contains("\"future\": null"));
		check(Files.readString(viking).contains("说明") && !Files.readString(others).contains("\"maxLevel\""));
		check(TunerStore.load(dir).equals(edited));
		check(TunerJson.importSettings(TunerJson.exportSettings(edited)).get("armorInheritance") == 42.13756);
		TunerStore.applyClient(Map.of("armorInheritance", 83.5));
		check(EchoGearConfig.get().armorInheritance == 83.5);
		TunerStore.resetClient();
		check(EchoGearConfig.get().armorInheritance == 42.13756);
		TunerStore.save(Map.of());
		check(TunerStore.load(dir).isEmpty());
		check(TunerJson.parseObject(Files.readString(others)).get("roman_legionary.health").isJsonNull());
		byte[] original = Files.readAllBytes(level);
		Files.writeString(level, " ", StandardOpenOption.APPEND);
		expect(TunerStore.ConflictException.class, () -> TunerStore.save(Map.of("attack", 2d)));
		Files.delete(level);
		expect(TunerStore.ConflictException.class, () -> TunerStore.save(Map.of("attack", 2d)));
		check(Files.notExists(level));
		Files.write(level, original);
		Files.writeString(viking, "{}");
		expect(TunerStore.ConflictException.class, () -> TunerStore.save(edited));
		check(Files.readString(viking).equals("{}") && EchoProgressionConfig.maxLevel() == 100);
	}

	private static void broken(Path dir) throws IOException {
		Path cfg = dir.resolve("echo_warrior-progression.json");
		Files.writeString(dir.resolve("echo_warrior-equipment.json"), "{\"armorInheritance\":33}");
		for (byte[] garbage : new byte[][] {
				"{\"schemaVersion\":9}".getBytes(), "{\"maxLevel\":0}".getBytes(),
				"{\"maxLevel\":true}".getBytes(), "{\"maxLevel\":12,\"maxLevel\":10}".getBytes(),
				{'{', '"', 'a', '"', ':', '"', (byte)0xff, '"', '}'}, new byte[0]}) {
			Files.write(cfg, garbage);
			check(TunerStore.load(dir).equals(Map.of("armorInheritance", 33d)));
			expect(TunerStore.InvalidConfigException.class, () -> TunerStore.save(Map.of("attack", 5d)));
			check(Arrays.equals(garbage, Files.readAllBytes(cfg)));
		}
	}

	private static void recovery(Path dir) throws IOException {
		TunerStore.load(dir);
		Path file = dir.resolve("echo_warrior-progression.json");
		Path marker = dir.resolve(MARKER);
		byte[] before = Files.readAllBytes(file);
		byte[] after = "{\"schemaVersion\":1,\"maxLevel\":2000}".getBytes();
		var change = new JsonObject();
		change.addProperty("before", Base64.getEncoder().encodeToString(before));
		change.addProperty("after", Base64.getEncoder().encodeToString(after));
		var journal = new JsonObject();
		journal.add(file.getFileName().toString(), change);
		Files.writeString(marker, journal.toString());
		Files.write(file, after);
		check(TunerStore.load(dir).isEmpty() && Files.notExists(marker));
		check(Arrays.equals(Files.readAllBytes(file), before));
		Files.writeString(marker, journal.toString());
		Files.writeString(file, "{\"maxLevel\":7}");
		TunerStore.load(dir);
		check(Files.exists(marker) && Files.readString(file).equals("{\"maxLevel\":7}"));
		expect(TunerStore.InvalidConfigException.class, () -> TunerStore.save(Map.of("attack", 2d)));
		for (String bad : new String[]{"{}", "{", "{\"other.json\":{}}"}) {
			Files.writeString(marker, bad);
			check(TunerStore.load(dir).isEmpty());
			check(Files.readString(marker).equals(bad) && Files.readString(file).equals("{\"maxLevel\":7}"));
			expect(TunerStore.InvalidConfigException.class, () -> TunerStore.save(Map.of("attack", 2d)));
		}
	}

	private static void failReplacement(Path dir) throws IOException {
		TunerStore.load(dir);
		Path first = dir.resolve("echo_warrior-progression.json");
		Path second = dir.resolve("echo_warrior-equipment.json");
		byte[] a = Files.readAllBytes(first), b = Files.readAllBytes(second);
		// Windows allows the read checks and the first rename, then denies replacing the second file.
		try (var lock = FileChannel.open(second, StandardOpenOption.READ, com.sun.nio.file.ExtendedOpenOption.NOSHARE_DELETE)) {
			expect(IOException.class, () -> TunerStore.save(Map.of("maxLevel", 2000d, "armorInheritance", 10d)));
		}
		check(Arrays.equals(a, Files.readAllBytes(first)) && Arrays.equals(b, Files.readAllBytes(second)));
		check(Files.notExists(dir.resolve(MARKER)) && EchoProgressionConfig.maxLevel() == 100 && EchoGearConfig.get().armor() == .5);
		TunerStore.save(Map.of("maxLevel", 2000d, "armorInheritance", 10d));
		check(EchoProgressionConfig.maxLevel() == 2000 && EchoGearConfig.get().armor() == .1);
	}

	@FunctionalInterface private interface Task { void run() throws IOException; }
	private static void expect(Class<? extends Exception> type, Task action) {
		try { action.run(); } catch (Exception ex) {
			if (!type.isInstance(ex)) throw new AssertionError(ex);
			checks++;
			return;
		}
		throw new AssertionError("Expected " + type.getName());
	}
	private static void check(boolean ok) {
		if (!ok) throw new AssertionError("Check failed after " + checks + " successful checks");
		checks++;
	}
}
