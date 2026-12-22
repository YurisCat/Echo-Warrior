package com.yuriscat.echowarrior.entity;

import com.yuriscat.echowarrior.config.TunerConfig;

/** Reads the same confirmed snapshot as the tablet. */
public final class VikingPlunderConfig {
	private VikingPlunderConfig() {}

	static boolean allowBossPlunder() { return TunerConfig.enabled("allowBossPlunder"); }
	static boolean sharePlunderHistory() { return TunerConfig.enabled("sharePlunderHistory"); }
}
