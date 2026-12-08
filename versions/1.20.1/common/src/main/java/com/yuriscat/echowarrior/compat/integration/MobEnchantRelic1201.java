package com.yuriscat.echowarrior.compat.integration;

import com.yuriscat.echowarrior.compat.binding.EchoBindingConfig1201;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSavedData1201;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSystem1201;
import com.yuriscat.echowarrior.compat.entity.EchoWarriorEntity1201;
import java.lang.reflect.Method;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Only successful ordinary-book additions belong to the relic. Upstream's list also includes caster effects. */
public final class MobEnchantRelic1201 {
    private static final String KEY = "EchoWarriorMobEnchantBooks";
    private static final net.minecraft.resources.ResourceLocation BOOK =
            new net.minecraft.resources.ResourceLocation("enchantwithmob", "mob_enchant_book");
    private static Api api;

    static boolean enabled() { return api != null && EchoBindingConfig1201.keepMobEnchantBooks(); }

    private record Api(Method capability, Method serialize, Method resolve, Method allowed, Method add) {
        ListTag entries(Object cap) throws ReflectiveOperationException {
            return ((CompoundTag)serialize.invoke(cap)).getList("StoredMobEnchants", Tag.TAG_COMPOUND);
        }
    }

    public static void enable() {
        try {
            String root = "baguchan.enchantwithmob.";
            var cap = Class.forName(root + "capability.MobEnchantCapability");
            var enchant = Class.forName(root + "mobenchant.MobEnchant");
            var entityApi = Class.forName(root + "api.IEnchantCap");
            var utils = Class.forName(root + "utils.MobEnchantUtils");
            api = new Api(entityApi.getMethod("getEnchantCap"), cap.getMethod("serializeNBT"),
                    utils.getMethod("getEnchantFromString", String.class),
                    utils.getMethod("checkAllowMobEnchantFromMob", enchant, LivingEntity.class, entityApi),
                    cap.getMethod("addMobEnchant", LivingEntity.class, enchant, int.class));
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Could not initialize the Enchant With Mob 11.17.1 adapter", ex);
        }
    }

    private static EchoBindingSavedData1201.Binding binding(LivingEntity living) {
        if (api == null || !(living instanceof EchoWarriorEntity1201 echo)
                || !(living.level() instanceof ServerLevel level) || echo.getSummonerUuid() == null) return null;
        var binding = EchoBindingSavedData1201.get(level.getServer()).get(echo.getSummonerUuid());
        return binding != null && binding.matches(living.getUUID(), echo.getBindingGeneration()) ? binding : null;
    }

    public static int beforeBook(LivingEntity living, ItemStack book) throws ReflectiveOperationException {
        if (!enabled() || binding(living) == null
                || !BOOK.equals(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(book.getItem()))) return -1;
        return api.entries(api.capability.invoke(living)).size();
    }

    public static void afterBook(LivingEntity living, int first) throws ReflectiveOperationException {
        if (first < 0) return;
        var binding = binding(living);
        if (binding == null) return;
        var entries = api.entries(api.capability.invoke(living));
        if (entries.size() <= first) return;
        var relic = binding.relic();
        var saved = relic.getOrCreateTagElement(KEY);
        for (int i = first; i < entries.size(); i++) {
            var entry = entries.getCompound(i);
            saved.putInt(entry.getString("MobEnchant"), entry.getInt("EnchantLevel"));
        }
        EchoBindingSystem1201.persistRelic((ServerLevel)living.level(), binding.summonerId(), relic);
    }

    public static void clear(LivingEntity living) {
        var binding = binding(living);
        if (binding == null) return;
        var relic = binding.relic();
        if (relic.getTagElement(KEY) == null) return;
        relic.removeTagKey(KEY);
        EchoBindingSystem1201.persistRelic((ServerLevel)living.level(), binding.summonerId(), relic);
    }

    /** Upstream clears the shared list before releasing its caster. Recover only actual book entries. */
    public static void restoreAfterCasterLeaves(LivingEntity living) {
        if (!enabled() || !living.isAlive()) return;
        var binding = binding(living);
        if (binding != null) restore(living, binding.relic());
    }

    public static boolean restore(LivingEntity living, ItemStack relic) {
        var saved = relic.getTagElement(KEY);
        if (api == null || saved == null || !EchoBindingConfig1201.keepMobEnchantBooks()) return true;
        try {
            Object cap = api.capability.invoke(living);
            var existing = new java.util.HashSet<String>();
            for (Tag tag : api.entries(cap)) existing.add(((CompoundTag)tag).getString("MobEnchant"));
            for (String id : saved.getAllKeys()) {
                if (existing.contains(id) || net.minecraft.resources.ResourceLocation.tryParse(id) == null) continue;
                int level = saved.getInt(id);
                Object enchant = api.resolve.invoke(null, id);
                if (enchant != null && level > 0 && (boolean)api.allowed.invoke(null, enchant, living, living))
                    api.add.invoke(cap, living, enchant, level);
            }
            return true;
        } catch (ReflectiveOperationException ex) {
            org.slf4j.LoggerFactory.getLogger("echo_warrior").warn("Could not restore this relic's mob enchantments", ex);
            return false;
        }
    }
}
