package com.yuriscat.echowarrior.binding;

import com.yuriscat.echowarrior.config.TunerConfig;
import com.yuriscat.echowarrior.platform.PlatformServices;

/** The server and the integrated server share the same validated configuration. */
public final class EchoBindingConfig {
	private EchoBindingConfig() {}

	public static void load() { TunerConfig.load(PlatformServices.configDirectory()); }

	/** Zero means unlimited. */
	public static int maxLivingEchoesPerController() {
		return TunerConfig.integer("maxLivingEchoesPerController");
	}
}
