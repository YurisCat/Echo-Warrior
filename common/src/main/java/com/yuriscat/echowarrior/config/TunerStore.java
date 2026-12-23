package com.yuriscat.echowarrior.config;

import com.google.gson.JsonObject;
import com.yuriscat.echowarrior.item.EchoGearConfig;
import com.yuriscat.echowarrior.item.EchoProgressionConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Base64;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/** The five files are disjoint. Only confirmed settings ever enter the gameplay caches. */
public final class TunerStore {
	private static final Logger LOG = LoggerFactory.getLogger("echo_warrior");
	private static final int MAX_CONFIG_BYTES = 1024 * 1024;
	private static final String JOURNAL = ".echo_warrior-tuner.pending";
	private static Store active;

	private TunerStore() {}

	public static final class ConflictException extends IOException {
		ConflictException(Path path) { super("Configuration changed on disk: " + path); }
	}
	public static final class InvalidConfigException extends IOException {
		InvalidConfigException(String message, Throwable cause) { super(message, cause); }
	}

	private enum File {
		BINDINGS, PROGRESSION, EQUIPMENT, VIKING, TUNER;

		String nameOnDisk() { return "echo_warrior-" + name().toLowerCase(java.util.Locale.ROOT) + ".json"; }

		static File owner(String key) {
			return switch (key) {
				case "maxLivingEchoesPerController", "preserveEnchantWithMobBooks" -> BINDINGS;
				case "maxLevel" -> PROGRESSION;
				case "allowBossPlunder", "sharePlunderHistory" -> VIKING;
				case "armorInheritance", "weaponDamageInheritance", "weaponSpeedInheritance", "accessoryEffect", "weaponWear", "armorWear",
						"weaponAreaEffectMode", "equipmentEnchantments", "modSpecialEffects" -> EQUIPMENT;
				default -> TUNER;
			};
		}

		JsonObject defaults() {
			var result = new JsonObject();
			if (this == PROGRESSION || this == EQUIPMENT || this == TUNER) result.addProperty("schemaVersion", 1);
			if (this == VIKING) {
				result.addProperty("_allowBossPlunder", "允许从首领身上掠夺 / Allow plunder from bosses");
				result.addProperty("_sharePlunderHistory", "共享同一目标的掠夺记录。开启时，任一狂战士成功掠夺后，所有狂战士再掠夺该目标的概率均降低。 / Share each target's first plunder across all Vikings.");
			}
			for (String key : TunerSchema.keys()) if (owner(key) == this) result.add(key, TunerJson.encode(key, Map.of()));
			if (this == TUNER) result.add(TunerSchema.FUEL_LIST, TunerJson.encodeFuels(Map.of()));
			return result;
		}

		Map<String, Double> decode(JsonObject obj) {
			if (obj.has("schemaVersion") && TunerJson.number(obj.get("schemaVersion"), "schemaVersion") != 1)
				throw new IllegalArgumentException("Unsupported schemaVersion");
			var values = new HashMap<String, Double>();
			for (String key : TunerSchema.keys())
				if (owner(key) == this && obj.has(key)) TunerJson.decode(key, obj.get(key), values);
			return TunerSchema.normalize(this == TUNER ? TunerJson.decodeFuels(obj, values, false) : values);
		}
	}

	private record Store(Path directory, Map<File, byte[]> originals, Map<String, Double> values, IOException error) {
		Path path(File file) { return directory.resolve(file.nameOnDisk()); }
	}

	public static synchronized Map<String, Double> load(Path directory) {
		var files = new EnumMap<File, byte[]>(File.class);
		var settings = new HashMap<String, Double>();
		IOException failure = null;
		try {
			Files.createDirectories(directory);
			recover(directory);
		} catch (IOException | RuntimeException ex) {
			failure = new InvalidConfigException("Could not open or recover " + directory, ex);
			LOG.error("Configuration unavailable. Saving is disabled until recovery.", failure);
		}
		if (failure == null) {
			for (File file : File.values()) {
				Path path = directory.resolve(file.nameOnDisk());
				try {
					if (Files.notExists(path, LinkOption.NOFOLLOW_LINKS))
						writeNew(path, bytes(file.defaults()));
					byte[] contents = read(path, MAX_CONFIG_BYTES);
					settings.putAll(file.decode(object(contents)));
					files.put(file, contents);
				} catch (IOException | RuntimeException ex) {
					failure = new InvalidConfigException("Unreadable configuration " + path, ex);
					LOG.error("Using defaults for {}. The original is preserved and tablet saving is disabled.", path, ex);
				}
			}
		}
		active = new Store(directory, files, Map.copyOf(settings), failure);
		applyLocal(active.values);
		return active.values;
	}

	public static synchronized void save(Map<String, Double> normalized) throws IOException {
		Map<String, Double> values = TunerSchema.normalize(normalized);
		Store store = active;
		if (store == null) throw new InvalidConfigException("Configuration not loaded", null);
		if (store.error != null) throw store.error;
		if (!Files.notExists(store.directory.resolve(JOURNAL), LinkOption.NOFOLLOW_LINKS))
			throw new InvalidConfigException("Unresolved tuner write", null);
		var changes = new EnumMap<File, JsonObject>(File.class);
		for (String key : TunerSchema.keys()) {
			if (java.util.Objects.equals(store.values.get(key), values.get(key))) continue;
			File file = File.owner(key);
			changes.computeIfAbsent(file, f -> object(store.originals.get(f))).add(key, TunerJson.encode(key, values));
		}
		if (!TunerSchema.fuels(store.values).equals(TunerSchema.fuels(values)) || changes.containsKey(File.TUNER)) {
			var tuner = changes.computeIfAbsent(File.TUNER, f -> object(store.originals.get(f)));
			tuner.remove("soulFuel");
			tuner.remove("fleshFuel");
			tuner.add(TunerSchema.FUEL_LIST, TunerJson.encodeFuels(values));
		}
		var pending = new EnumMap<File, byte[]>(File.class);
		for (var entry : changes.entrySet()) {
			byte[] contents = bytes(entry.getValue());
			if (contents.length > MAX_CONFIG_BYTES) throw new IOException("Configuration exceeds supported file size");
			pending.put(entry.getKey(), contents);
		}
		for (File file : File.values()) verifyOriginal(store.path(file), store.originals.get(file));
		if (pending.isEmpty()) return;

		commit(store, pending);
		var originals = new EnumMap<>(store.originals);
		originals.putAll(pending);
		active = new Store(store.directory, originals, values, null);
		applyLocal(values);
	}

	private static void applyLocal(Map<String, Double> values) {
		EchoGearConfig.applyLocal(new EchoGearConfig.Settings(values));
		EchoProgressionConfig.applyLocalMaximum(values.getOrDefault("maxLevel", TunerSchema.field("maxLevel").start()).intValue());
	}

	public static void applyClient(Map<String, Double> normalized) {
		EchoGearConfig.applyRemote(new EchoGearConfig.Settings(TunerSchema.normalize(normalized)));
	}

	public static void resetClient() { EchoGearConfig.resetConnection(); }

	private static void verifyOriginal(Path path, byte[] expected) throws IOException {
		if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) || Files.size(path) != expected.length
				|| !Arrays.equals(expected, read(path, MAX_CONFIG_BYTES))) throw new ConflictException(path);
	}

	// One-file saves need only an atomic rename. For several files, the journal is the rollback
	// decision until its deletion commits all replacements. Recovery is safe to interrupt and retry.
	private static void commit(Store store, Map<File, byte[]> pending) throws IOException {
		if (pending.size() == 1) {
			var entry = pending.entrySet().iterator().next();
			write(store.path(entry.getKey()), entry.getValue(), store.originals.get(entry.getKey()));
			return;
		}
		var journal = new JsonObject();
		for (var entry : pending.entrySet()) {
			var file = entry.getKey();
			var change = new JsonObject();
			change.addProperty("before", Base64.getEncoder().encodeToString(store.originals.get(file)));
			change.addProperty("after", Base64.getEncoder().encodeToString(entry.getValue()));
			journal.add(file.nameOnDisk(), change);
		}
		Path marker = store.directory.resolve(JOURNAL);
		writeNew(marker, bytes(journal));
		try {
			for (var entry : pending.entrySet()) {
				write(store.path(entry.getKey()), entry.getValue(), store.originals.get(entry.getKey()));
			}
			Files.delete(marker);
		} catch (IOException | RuntimeException ex) {
			try {
				recover(store.directory);
			} catch (IOException | RuntimeException rollback) {
				ex.addSuppressed(rollback);
				throw new InvalidConfigException("Failed to roll back tuner transaction. Keep " + marker, ex);
			}
			throw ex;
		}
	}

	private static void recover(Path directory) throws IOException {
		Path marker = directory.resolve(JOURNAL);
		if (Files.notExists(marker, LinkOption.NOFOLLOW_LINKS)) return;
		JsonObject journal = object(read(marker, 16 * MAX_CONFIG_BYTES));
		if (journal.isEmpty()) throw new IOException("Empty tuner journal");
		record Restore(byte[] before, byte[] after) {}
		var restore = new EnumMap<File, Restore>(File.class);
		for (File file : File.values()) {
			if (!journal.has(file.nameOnDisk())) continue;
			var change = journal.remove(file.nameOnDisk()).getAsJsonObject();
			if (change.size() != 2 || !change.has("before") || !change.has("after")
					|| !change.getAsJsonPrimitive("before").isString() || !change.getAsJsonPrimitive("after").isString())
				throw new IOException("Malformed tuner journal entry for " + file.nameOnDisk());
			byte[] before = Base64.getDecoder().decode(change.get("before").getAsString());
			byte[] after = Base64.getDecoder().decode(change.get("after").getAsString());
			if (before.length > MAX_CONFIG_BYTES || after.length > MAX_CONFIG_BYTES) throw new IOException("Oversized tuner journal");
			file.decode(object(before));
			file.decode(object(after));
			Path path = directory.resolve(file.nameOnDisk());
			byte[] current = read(path, MAX_CONFIG_BYTES);
			if (Arrays.equals(current, before)) continue;
			if (!Arrays.equals(current, after)) throw new ConflictException(path);
			restore.put(file, new Restore(before, after));
		}
		if (!journal.isEmpty()) throw new IOException("Unknown file in tuner journal");
		for (var entry : restore.entrySet()) {
			var change = entry.getValue();
			write(directory.resolve(entry.getKey().nameOnDisk()), change.before, change.after);
		}
		Files.delete(marker);
	}

	private static JsonObject object(byte[] data) {
		try {
			return TunerJson.parseObject(StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(data)).toString());
		} catch (CharacterCodingException ex) {
			throw new IllegalArgumentException("Malformed UTF-8", ex);
		}
	}

	private static byte[] bytes(JsonObject obj) { return TunerJson.text(obj).getBytes(StandardCharsets.UTF_8); }

	private static byte[] read(Path path, int limit) throws IOException {
		if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Not a regular file: " + path);
		try (var input = Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS)) {
			byte[] data = input.readNBytes(limit + 1);
			if (data.length > limit) throw new IOException("File is too large: " + path);
			return data;
		}
	}

	private static void writeNew(Path path, byte[] bytes) throws IOException {
		write(path, bytes, null);
	}

	private static void write(Path path, byte[] bytes, byte[] expected) throws IOException {
		Path staging = Files.createTempFile(path.getParent(), ".echo_warrior-", ".tmp");
		try {
			try (var channel = FileChannel.open(staging, StandardOpenOption.WRITE)) {
				var buffer = ByteBuffer.wrap(bytes);
				while (buffer.hasRemaining()) channel.write(buffer);
				channel.force(true);
			}
			if (expected == null) {
				Files.move(staging, path);
			} else {
				// Preparing and flushing the temporary file can take time. Recheck at the point of replacement.
				verifyOriginal(path, expected);
				Files.move(staging, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (IOException | RuntimeException error) {
			try { Files.deleteIfExists(staging); }
			catch (IOException | SecurityException cleanup) { error.addSuppressed(cleanup); }
			throw error;
		}
	}
}
