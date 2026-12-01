package com.yuriscat.echowarrior.compat.entity;

import com.google.gson.GsonBuilder;
import com.yuriscat.echowarrior.compat.EchoWarrior1201;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Server-owned rules, also used by the integrated server. */
public final class VikingPlunderConfig1201 {
	private static VikingPlunderConfig1201 current = new VikingPlunderConfig1201();
	private final String _allowBossPlunder = "允许从首领身上掠夺 / Allow plunder from bosses";
	private boolean allowBossPlunder = false;
	private final String _sharePlunderHistory = "共享同一目标的掠夺记录。开启时，任一狂战士成功掠夺后，所有狂战士再掠夺该目标的概率均降低。 / Share each target's first plunder across all Vikings.";
	private boolean sharePlunderHistory = true;

	private VikingPlunderConfig1201() {}

	public static void load(Path directory) {
		var gson = new GsonBuilder().setPrettyPrinting().create();
		Path file = directory.resolve("echo_warrior-viking.json");
		var settings = new VikingPlunderConfig1201();
		try {
			if (Files.exists(file)) {
				try (var input = Files.newBufferedReader(file)) {
					var loaded = gson.fromJson(input, VikingPlunderConfig1201.class);
					if (loaded != null) settings = loaded;
				}
			} else {
				Files.createDirectories(directory);
				try (var output = Files.newBufferedWriter(file)) { gson.toJson(settings, output); }
			}
		} catch (IOException | RuntimeException error) {
			EchoWarrior1201.LOGGER.error("Unable to read Viking settings from {}; applying defaults", file, error);
		}
		current = settings;
	}

	static boolean allowBossPlunder() { return current.allowBossPlunder; }
	static boolean sharePlunderHistory() { return current.sharePlunderHistory; }
}
