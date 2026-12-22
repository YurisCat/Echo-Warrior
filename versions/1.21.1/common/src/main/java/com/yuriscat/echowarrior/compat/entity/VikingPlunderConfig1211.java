package com.yuriscat.echowarrior.compat.entity;

import com.yuriscat.echowarrior.config.TunerConfig;

/** Reads the same confirmed snapshot as the tablet. */
public final class VikingPlunderConfig1211 {
	private VikingPlunderConfig1211() {}

	static boolean allowBossPlunder() { return TunerConfig.enabled("allowBossPlunder"); }
	static boolean sharePlunderHistory() { return TunerConfig.enabled("sharePlunderHistory"); }
}
