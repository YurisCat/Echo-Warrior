package com.yuriscat.echowarrior.client.tuner;

import com.yuriscat.echowarrior.config.TunerJson;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;

/** A local save-as selection. Existing files must be valid presets, even after the OS overwrite prompt. */
final class TunerPresetFile {
	private final Path path;
	private final byte[] previous;

	static final class Changed extends IOException {}
	static final class Protected extends IOException {}

	private TunerPresetFile(Path path, byte[] previous) {
		this.path = path;
		this.previous = previous;
	}

	Path path() { return path; }
	boolean replacing() { return previous != null; }

	private static boolean json(Path path) {
		return path.getFileName() != null && path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".json");
	}

	private static byte[] contents(Path path) throws IOException {
		if (!json(path) || !Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) throw new Protected();
		try (var input = Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS)) {
			var bytes = input.readNBytes(TunerJson.MAX_BYTES + 1);
			if (bytes.length > TunerJson.MAX_BYTES) throw new Protected();
			return bytes;
		}
	}

	private static Map<String, Double> decode(byte[] bytes) throws IOException {
		var text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes));
		return TunerJson.importSettings(text.toString());
	}

	static Map<String, Double> read(Path path) throws IOException { return decode(contents(path)); }

	static TunerPresetFile select(Path selected) throws IOException {
		Path path = selected.toAbsolutePath().normalize();
		if (path.getFileName() == null) throw new Protected();
		if (!json(path)) {
			if (!Files.notExists(path, LinkOption.NOFOLLOW_LINKS)) throw new Protected();
			path = path.resolveSibling(path.getFileName() + ".json");
		}
		String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
		if (name.equals(".json") || name.matches("echo_warrior-(bindings|progression|equipment|viking|tuner)\\.json"))
			throw new Protected();
		if (Files.notExists(path, LinkOption.NOFOLLOW_LINKS)) return new TunerPresetFile(path, null);
		byte[] bytes = contents(path);
		try { decode(bytes); }
		catch (IllegalArgumentException | java.nio.charset.CharacterCodingException invalid) { throw new Protected(); }
		return new TunerPresetFile(path, bytes);
	}

	void write(Map<String, Double> values) throws IOException {
		String json = TunerJson.exportSettings(values);
		Path staging = Files.createTempFile(path.getParent(), ".echo-preset-", ".tmp");
		try {
			Files.writeString(staging, json);
			if (replacing()) {
				if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)
						|| !Arrays.equals(previous, contents(path))) throw new Changed();
				Files.move(staging, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
			} else {
				try { Files.move(staging, path); }
				catch (java.nio.file.FileAlreadyExistsException collision) { throw new Changed(); }
			}
		} finally {
			Files.deleteIfExists(staging);
		}
	}
}
