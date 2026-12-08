package com.yuriscat.echowarrior.compat.forge.integration;

import java.util.List;
import java.util.Set;
import net.minecraftforge.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public final class MobEnchantMixinPlugin implements IMixinConfigPlugin {
    public static boolean supported() {
        return LoadingModList.get().getMods().stream().anyMatch(mod -> mod.getModId().equals("enchantwithmob")
                && mod.getVersion().toString().equals("1.20.1-11.17.1"));
    }
    @Override public boolean shouldApplyMixin(String target, String mixin) { return supported(); }
    @Override public void onLoad(String pkg) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public List<String> getMixins() { return null; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
