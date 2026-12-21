package com.yuriscat.echowarrior.config;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Canonical IDs, defaults and validation shared by files, gameplay, packets and the tablet. */
public final class TunerSchema {
	private TunerSchema() {}
	public static final int ALL = -1;
	public static final List<String> HERO_IDS = List.of("roman_legionary", "aztec_warrior", "egyptian_archer",
			"guandao_warrior", "japanese_samurai", "viking_berserker");
	public static final int HEROES = HERO_IDS.size();
	public static final int PAGES = 6;
	public static final int VISIBLE = 5;
	public static final int TRAVEL = 74;

	public enum Kind { NUMBER, SWITCH, CHOICE }
	public record Field(int section, String id, int iconColumn, Kind kind, double start, double min, double trackMax,
				 double max, boolean integer, String unit) {
		public int page() { return section / 2; }
		public boolean split() { return min < start && start < trackMax; }
		public boolean multiplier() { return unit.equals("×"); }

		public double clamp(double n) {
			return Math.clamp(Math.round(n * 10000) / 10000.0, min, max);
		}

		public double position(double n) {
			if (!split()) return (n - min) / (trackMax - min);
			return n <= start ? .5 * (n - min) / (start - min) : .5 + .5 * (n - start) / (trackMax - start);
		}

		public double at(double ratio) {
			if (ratio <= 0) return min;
			if (ratio >= 1) return trackMax;
			if (split() && Math.abs(ratio - .5) < .008) return start;
			double n = !split() ? min + ratio * (trackMax - min)
					: ratio < .5 ? min + (start - min) * ratio * 2 : start + (trackMax - start) * (ratio - .5) * 2;
			return clamp(integer || unit.equals("%") ? Math.round(n) : Math.round(n * 100) / 100.0);
		}

		public double step(double n, boolean fine, boolean coarse) {
			if (integer || unit.equals("%") && !fine) return coarse ? 10 : 1;
			return fine ? (n <= .1 ? .0001 : .001) : coarse ? .1 : .01;
		}

		public double dragStep(double n) {
			if (integer || unit.equals("%")) return n < 100 ? 1 : n < 1000 ? 5 : n < 10000 ? 50 : n < 100000 ? 500 : 5000;
			return n < .01 ? .0001 : n < .1 ? .001 : n < 1 ? .01 : n < 10 ? .05 : .5;
		}

		public OptionalDouble parse(String input) {
			String s = input.strip().replace('。', '.');
			// Only fractional fields accept decimal commas. Never interpret 2,000 as level 2.
			if (!integer) s = s.replace(',', '.');
			if (!s.matches("(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)")) return OptionalDouble.empty();
			var v = new BigDecimal(s).stripTrailingZeros();
			if (v.scale() > (integer ? 0 : 4) || v.doubleValue() < min || v.doubleValue() > max) return OptionalDouble.empty();
			return OptionalDouble.of(v.doubleValue());
		}

		public String digits(double n) {
			var decimal = BigDecimal.valueOf(n).stripTrailingZeros();
			return decimal.setScale(Math.max(multiplier() ? 2 : 0, decimal.scale())).toPlainString();
		}
	}

	private static Field mult(int section, String id, int iconColumn, int top) {
		return new Field(section, id, iconColumn, Kind.NUMBER, 1, .0001, top, 100, false, "×");
	}
	private static Field percent(String id, int iconColumn, int start) {
		return new Field(4, id, iconColumn, Kind.NUMBER, start, 0, 300, 1000, false, "%");
	}
	private static Field whole(int section, String id, int iconColumn, int start, int min, int top, int max, String unit) {
		return new Field(section, id, iconColumn, Kind.NUMBER, start, min, top, max, true, unit);
	}
	private static Field flag(int section, String id, int iconColumn, boolean enabled) {
		return new Field(section, id, iconColumn, Kind.SWITCH, enabled ? 1 : 0, 0, 1, 1, true, "");
	}
	private static Field choice(int section, String id, int iconColumn, int defaultOption) {
		return new Field(section, id, iconColumn, Kind.CHOICE, defaultOption, 0, 2, 2, true, "");
	}

	// Two adjacent sections form a page. Track limits and accepted input limits are independent.
	// iconColumn is the one-based column on the artist’s sheet. The page selects its row.
	public static final List<Field> FIELDS = List.of(
			mult(0, "attack", 1, 5),
			mult(0, "attackSpeed", 2, 3),
			mult(0, "reach", 3, 2),
			mult(0, "sight", 4, 2),
			mult(1, "health", 5, 5),
			mult(1, "armor", 6, 5),
			mult(1, "resist", 7, 3),
			mult(1, "move", 8, 2),
			whole(2, "maxLevel", 1, 100, 1, 200, 1_000_000, "level"),
			mult(2, "xpNeed", 2, 5),
			flag(2, "assistXP", 3, false),
			mult(3, "hpGrowth", 4, 5),
			mult(3, "attackGrowth", 5, 5),
			new Field(3, "armorGrowth", 6, Kind.NUMBER, 0, 0, 2, 2, false, "points"),
			percent("armorInheritance", 1, 50),
			percent("weaponDamageInheritance", 2, 50),
			percent("weaponSpeedInheritance", 3, 50),
			percent("accessoryEffect", 4, 100),
			choice(5, "weaponAreaEffectMode", 5, 0),
			flag(5, "equipmentEnchantments", 6, true),
			flag(5, "modSpecialEffects", 7, true),
			whole(6, "maxLivingEchoesPerController", 1, 0, 0, 20, Integer.MAX_VALUE, "count"),
			whole(6, "maxSame", 2, 0, 0, 10, 1_000_000, "count"),
			choice(6, "pvpStyle", 3, 1),
			whole(7, "respawn", 4, 0, 0, 300, 86400, "seconds"),
			choice(7, "death", 5, 0),
			flag(7, "tbf", 6, false),
			whole(8, "capacity", 1, 1000, 1, 5000, 100000, "points"),
			whole(8, "summonCost", 2, 100, 0, 500, 10000, "points"),
			whole(8, "soulFuel", 3, 50, 1, 200, 1000, "points"),
			whole(8, "fleshFuel", 4, 20, 1, 200, 1000, "points"),
			whole(9, "restDelay", 5, 5, 0, 120, 120, "seconds"),
			new Field(9, "healPeriod", 6, Kind.NUMBER, 2, .5, 60, 60, false, "seconds"),
			new Field(9, "healAmount", 7, Kind.NUMBER, 1, .25, 20, 20, false, "points"),
			new Field(9, "healCost", 8, Kind.NUMBER, 2, 0, 50, 50, false, "points"),
			flag(10, "allowBossPlunder", 1, false),
			flag(10, "sharePlunderHistory", 2, true),
			flag(10, "preserveEnchantWithMobBooks", 3, true),
			whole(11, "battlefieldTime", 4, 20, 0, 120, 1440, "minutes"),
			flag(11, "nearbyLoot", 5, false),
			mult(11, "skillReach", 6, 2));

	public record Key(Field field, int hero) {
		public Key {
			if (hero < ALL || hero >= HEROES) throw new IllegalArgumentException("Unknown hero");
			if (field.page() != 0) hero = ALL;
		}
		public String name() { return hero == ALL ? field.id : HERO_IDS.get(hero) + "." + field.id; }
		public double read(Map<Key, Double> values) {
			Double override = values.get(this);
			if (override != null) return override;
			return hero == ALL ? field.start : values.getOrDefault(new Key(field, ALL), field.start);
		}
	}

	public static final List<Key> KEYS = createKeys();
	private static List<Key> createKeys() {
		List<Key> result = new ArrayList<>();
		for (Field f : FIELDS) {
			result.add(new Key(f, ALL));
			if (f.page() == 0) for (int i = 0; i < HEROES; i++) result.add(new Key(f, i));
		}
		return List.copyOf(result);
	}

	private static final List<String> NAMES = KEYS.stream().map(Key::name).toList();
	private static final Map<String, Key> BY_NAME = KEYS.stream().collect(Collectors.toUnmodifiableMap(Key::name, Function.identity()));

	public static List<String> keys() { return NAMES; }
	public static Key key(String name) {
		Key key = BY_NAME.get(name);
		if (key == null) throw new IllegalArgumentException("Unknown tuner key: " + name);
		return key;
	}
	public static Field field(String name) { return key(name).field(); }

	/** Missing per-Echo values inherit. An explicit override equal to today's shared value remains pinned. */
	public static Map<String, Double> normalize(Map<String, Double> values) {
		if (values.size() > KEYS.size()) throw new IllegalArgumentException("Too many settings");
		var result = new HashMap<String, Double>();
		values.forEach((name, number) -> {
			Key k = key(name);
			Field f = k.field();
			if (number == null || !Double.isFinite(number) || number < f.min || number > f.max
					|| (f.integer && number != Math.rint(number))
					|| (!f.integer && !f.unit.equals("%") && BigDecimal.valueOf(number).stripTrailingZeros().scale() > 4))
				throw new IllegalArgumentException("Invalid value for " + name);
			if (k.hero() != ALL || number != f.start) result.put(name, number == 0 ? 0.0 : number);
		});
		return Map.copyOf(result);
	}
}
