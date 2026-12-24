package com.yuriscat.echowarrior.integration.mobenchants;

import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public final class MobEnchantPlugin implements IMixinConfigPlugin {
    private static final Set<String> SUPPORTED = Set.of(
            "1.21.1-22.0.0", "26.1.2-34.5.0", "26.1.2-35.1.0", "26.3-37.1.0");

    private static boolean supported() {
        return LoadingModList.get().getMods().stream().anyMatch(mod ->
                mod.getModId().equals("enchantwithmob") && SUPPORTED.contains(mod.getVersion().toString()));
    }

    public static void initialize() {
        if (supported()) MobEnchantBooks.enable();
    }

    @Override public boolean shouldApplyMixin(String target, String mixin) { return supported(); }
    @Override public void onLoad(String pkg) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public List<String> getMixins() { return null; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
