package com.yuriscat.echowarrior.integration.mobenchants;

import com.yuriscat.echowarrior.binding.EchoBindingSavedData;
import com.yuriscat.echowarrior.binding.EchoBindingSystem;
import com.yuriscat.echowarrior.entity.EchoWarriorEntity;
import java.lang.reflect.Method;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;

public final class MobEnchantAccess {
    public static final String STORAGE = "baguchi.enchantwithmob.attachment.MobEnchantAttachment";
    final Class<?> storage = Class.forName(STORAGE);
    final Class<?> context = storage;
    final Class<?> entry = Class.forName("baguchi.enchantwithmob.attachment.MobEnchantContent");
    private final Method getData = LivingEntity.class.getMethod("getData", Supplier.class);
    private final Object attachment = Class.forName("baguchi.enchantwithmob.registry.ModAttachments")
            .getField("MOB_ENCHANTS").get(null);

    MobEnchantAccess() throws ReflectiveOperationException {}

    Object storage(LivingEntity target) throws ReflectiveOperationException {
        return getData.invoke(target, attachment);
    }

    static Object context(LivingEntity target, Object storage) { return storage; }
    static String id(ResourceKey<?> key) { return key.identifier().toString(); }
    static boolean valid(String id) { return Identifier.tryParse(id) != null; }
    static Set<String> keys(CompoundTag tag) { return tag.keySet(); }
    static int level(CompoundTag tag, String id) { return tag.getIntOr(id, 0); }

    static MobEnchantBooks.BoundRelic bound(LivingEntity target) {
        if (!(target instanceof EchoWarriorEntity echo) || !(target.level() instanceof ServerLevel level)
                || echo.getSummonerUuid() == null || target.isRemoved()) return null;
        var id = echo.getSummonerUuid();
        var binding = EchoBindingSavedData.get(level.getServer()).get(id);
        if (binding == null || !binding.active() || binding.generation() != echo.getBindingGeneration()
                || !target.getUUID().equals(binding.entityId())) return null;
        var relic = EchoBindingSystem.relic(level, id);
        return relic.isEmpty() ? null : new MobEnchantBooks.BoundRelic(relic,
                updated -> EchoBindingSystem.persistRelic(level, id, updated));
    }
}
