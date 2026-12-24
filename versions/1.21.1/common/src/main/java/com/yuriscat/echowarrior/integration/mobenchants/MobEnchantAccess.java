package com.yuriscat.echowarrior.integration.mobenchants;

import com.yuriscat.echowarrior.compat.binding.EchoBindingSavedData1211;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSystem1211;
import com.yuriscat.echowarrior.compat.entity.EchoWarriorEntity1211;
import java.lang.reflect.Method;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;

public final class MobEnchantAccess {
    public static final String STORAGE = "baguchi.enchantwithmob.capability.MobEnchantCapability";
    final Class<?> storage = Class.forName(STORAGE);
    final Class<?> context = Class.forName("baguchi.enchantwithmob.api.IEnchantCap");
    final Class<?> entry = Class.forName("baguchi.enchantwithmob.capability.MobEnchantHandler");
    private final Method getEnchantCap = context.getMethod("getEnchantCap");

    MobEnchantAccess() throws ReflectiveOperationException {}

    Object storage(LivingEntity target) throws ReflectiveOperationException {
        return getEnchantCap.invoke(target);
    }

    static Object context(LivingEntity target, Object storage) { return target; }
    static String id(ResourceKey<?> key) { return key.location().toString(); }
    static boolean valid(String id) { return ResourceLocation.tryParse(id) != null; }
    static Set<String> keys(CompoundTag tag) { return tag.getAllKeys(); }
    static int level(CompoundTag tag, String id) { return tag.getInt(id); }

    static MobEnchantBooks.BoundRelic bound(LivingEntity target) {
        if (!(target instanceof EchoWarriorEntity1211 echo) || !(target.level() instanceof ServerLevel level)
                || echo.getSummonerUuid() == null || target.isRemoved()) return null;
        var id = echo.getSummonerUuid();
        var binding = EchoBindingSavedData1211.get(level.getServer()).get(id);
        if (binding == null || !binding.active() || binding.generation() != echo.getBindingGeneration()
                || !target.getUUID().equals(binding.spiritId())) return null;
        var relic = binding.relic();
        return relic.isEmpty() ? null : new MobEnchantBooks.BoundRelic(relic,
                updated -> EchoBindingSystem1211.persistRelic(level, id, updated));
    }
}
