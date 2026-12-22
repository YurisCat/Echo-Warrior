package com.yuriscat.echowarrior.client.tuner;

import com.yuriscat.echowarrior.config.TunerSchema;
import com.google.gson.JsonParser;
import com.yuriscat.echowarrior.EchoWarrior;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** Phrase readings are shared with the offline tablet, including polyphonic words such as 重召. */
final class TunerPinyin {
	private TunerPinyin() {}

	static String query(String language, String lowerCaseQuery) {
		if (!"zh_cn".equals(language)) return "";
		return lowerCaseQuery.replace(" ", "").replace("　", "").replace("'", "")
				.replace('ü', 'v').replace("lue", "lve");
	}

	static boolean matches(TunerSchema.Field field, String query) {
		return !query.isEmpty() && Index.BY_FIELD.getOrDefault(field.id(), "").contains(query);
	}

	private static final class Index {
		static final Map<String,String> BY_FIELD = load();

		static Map<String,String> load() {
			String path = "/assets/echo_warrior/tuner/pinyin.json";
			try (var stream = TunerPinyin.class.getResourceAsStream(path)) {
				if (stream == null) throw new IOException("Missing " + path);
				var readings = new HashMap<String,String>();
				JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8))
						.getAsJsonObject().entrySet().forEach(e -> readings.put(e.getKey(),e.getValue().getAsString()));
				var index = new HashMap<String,String>();
				for (var field : TunerSchema.FIELDS) {
					var terms = new StringBuilder(readings.getOrDefault("page." + field.page(),""));
					terms.append(' ').append(readings.getOrDefault("field." + field.id(),""));
					if (field.kind() == TunerSchema.Kind.CHOICE) {
						for (int i = 0; i <= field.max(); i++)
							terms.append(' ').append(readings.getOrDefault("option." + field.id() + "." + i,""));
					}
					index.put(field.id(), terms.toString());
				}
				return Map.copyOf(index);
			} catch (IOException | RuntimeException e) {
				EchoWarrior.LOGGER.warn("Could not load Echo Tuner pinyin search terms", e);
				return Map.of();
			}
		}
	}
}
