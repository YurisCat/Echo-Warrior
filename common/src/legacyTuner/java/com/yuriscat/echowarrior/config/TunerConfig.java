package com.yuriscat.echowarrior.config;

import com.yuriscat.echowarrior.platform.PlatformServices;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** The integrated server and its client share the same local snapshot. Remote data never goes to disk. */
public final class TunerConfig {
	private static volatile State local = new State(0, Map.of());
	private static volatile State remote;
	private static final ThreadLocal<State> TEST = new ThreadLocal<>();

	private TunerConfig() {}

	public interface Hero { String id(); }

	static void applyLocalMaximum(int maximum) { TunerBindings.applyLocalMaximum(maximum); }

	public static final class State {
		private final long revision;
		private final Map<String, Double> overrides;
		private final Map<String, Integer> fuels;
		private final Map<String, Double> shared;
		private final Map<String, Map<String, Double>> heroes;

		private State(long revision, Map<String, Double> values) {
			this.revision = revision;
			this.overrides = TunerSchema.normalize(values);
			this.fuels = TunerSchema.fuels(overrides);
			var all = new HashMap<String, Double>();
			for (var field : TunerSchema.FIELDS) all.put(field.id(), overrides.getOrDefault(field.id(), field.start()));
			shared = Map.copyOf(all);
			var resolved = new HashMap<String, Map<String, Double>>();
			for (String id : TunerSchema.HERO_IDS) {
				var stats = new HashMap<>(all);
				for (var field : TunerSchema.FIELDS) {
					if (field.page() != 0) continue;
					Double value = overrides.get(id + "." + field.id());
					if (value != null) stats.put(field.id(), value);
				}
				resolved.put(id, Map.copyOf(stats));
			}
			heroes = Map.copyOf(resolved);
		}

		public long revision() { return revision; }
		public Map<String, Double> overrides() { return overrides; }
	}

	public static void load(Path directory) {
		PlatformServices.setConfigDirectory(directory);
		local = new State(local.revision + 1, TunerStore.load(directory));
	}

	public static State server() { return local; }
	public static Map<String, Integer> fuels() { return effective().fuels; }
	static void save(Map<String, Double> values) throws IOException {
		State next = new State(local.revision + 1, values);
		TunerStore.save(next.overrides);
		local = next;
	}

	public static void receiveRemote(long revision, Map<String, Double> values) {
		State next = new State(revision, values);
		TunerStore.applyClient(next.overrides);
		TunerBindings.receiveServerMaximum(next.shared.get("maxLevel").intValue());
		remote = next;
	}

	public static void disconnect() {
		remote = null;
		TunerStore.resetClient();
		TunerBindings.resetConnection();
	}

	private static State effective() {
		State test = TEST.get();
		if (test != null) return test;
		State connected = remote;
		return connected != null ? connected : local;
	}

	public static double value(String id) { return effective().shared.get(id); }
	public static double value(Hero hero, String id) { return value(hero.id(), id); }
	public static double value(String hero, String id) { return effective().heroes.get(hero).get(id); }
	public static int integer(String id) { return (int)value(id); }
	public static boolean enabled(String id) { return value(id) == 1; }

	public static void withTestValues(Map<String, Double> values, Runnable test) {
		State previous = TEST.get();
		TEST.set(new State(0, values));
		try { test.run(); }
		finally {
			if (previous == null) TEST.remove();
			else TEST.set(previous);
		}
	}
}
