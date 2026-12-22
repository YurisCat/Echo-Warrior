package com.yuriscat.echowarrior.compat.binding;

import com.yuriscat.echowarrior.config.TunerConfig;
import java.nio.file.Path;

/** All five files share a single versioned server snapshot. */
public final class EchoBindingConfig1201 {
    private EchoBindingConfig1201() {}
    public static void load(Path configDirectory) { TunerConfig.load(configDirectory); }
    public static int maxLivingEchoesPerController() { return TunerConfig.integer("maxLivingEchoesPerController"); }
    public static boolean keepMobEnchantBooks() { return TunerConfig.enabled("preserveEnchantWithMobBooks"); }
}
