package com.yuriscat.echowarrior.client.tuner;

import com.yuriscat.echowarrior.config.TunerSchema;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Map;

/** Exercise paths returned by native pickers and drops in a new, disposable directory. */
public final class TunerPresetFileTest {
	private static int checks;
	private static void check(boolean ok) {
		if (!ok) throw new AssertionError("Preset file check " + (checks + 1));
		checks++;
	}
	@FunctionalInterface private interface Action { void run() throws IOException; }
	private static void rejects(Class<?> type, Action action) throws IOException {
		try { action.run(); }
		catch (Exception problem) { check(type.isInstance(problem)); return; }
		throw new AssertionError("Expected " + type);
	}
	public static void main(String[] args) throws Exception {
		Path dir = Files.createDirectory(Path.of(args[0]).resolve("预设 с пробелом á"));
		var values = Map.of("attack", 1.25, "maxLevel", 2000.0, "roman_legionary.attack", 1.0);
		var target = TunerPresetFile.select(dir.resolve("困难生存 2.0"));
		check(!target.replacing() && target.path().endsWith("困难生存 2.0.json"));
		target.write(values);
		check(TunerPresetFile.read(target.path()).equals(values));
		rejects(TunerPresetFile.Changed.class, () -> target.write(Map.of()));
		var replace = TunerPresetFile.select(target.path());
		check(replace.replacing() && TunerPresetFile.read(target.path()).equals(values));
		replace.write(Map.of());
		check(TunerPresetFile.read(target.path()).isEmpty());
		rejects(TunerPresetFile.Changed.class, () -> replace.write(values));
		check(TunerPresetFile.read(target.path()).isEmpty());
		var other = TunerPresetFile.select(dir.resolve("Echo.JSON"));
		check(other.path().endsWith("Echo.JSON"));
		other.write(values);
		check(TunerPresetFile.read(other.path()).equals(values));
		for (String name : new String[]{"bindings","equipment","viking","tuner","progression"})
			rejects(TunerPresetFile.Protected.class, () -> TunerPresetFile.select(dir.resolve("echo_warrior-" + name)));
		Path unrelated = dir.resolve("unrelated.json");
		for (byte[] content : new byte[][]{"{}".getBytes(), new byte[]{-1, 12}, new byte[256 * 1024 + 1]}) {
			Files.write(unrelated, content);
			rejects(TunerPresetFile.Protected.class, () -> TunerPresetFile.select(unrelated));
			check(Arrays.equals(content, Files.readAllBytes(unrelated)));
		}
		check(TunerSchema.field("attack").parse("0,0125").orElseThrow() == .0125);
		check(TunerSchema.field("attack").parse("1,2.5").isEmpty());
		check(TunerSchema.field("maxLevel").parse("2,000").isEmpty());
		try (var files = Files.list(dir)) {
			check(files.noneMatch(p -> p.getFileName().toString().endsWith(".tmp")));
		}
		System.out.println("TUNER PRESET FILES PASSED checks=" + checks);
	}
}
