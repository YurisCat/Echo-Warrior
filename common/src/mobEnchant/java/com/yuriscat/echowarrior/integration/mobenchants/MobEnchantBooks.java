package com.yuriscat.echowarrior.integration.mobenchants;

import com.yuriscat.echowarrior.config.TunerConfig;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Ordinary books and temporary caster effects share an upstream list. Only book additions belong to the relic. */
public final class MobEnchantBooks {
    private static final Logger LOG = LoggerFactory.getLogger("echo_warrior");
    static final String KEY = "EchoWarriorMobEnchantBooks";
    private static final String BOOK = "enchantwithmob:mob_enchant_book";
    private static boolean installed;

    private MobEnchantBooks() {}

    public static void enable() {
        installed = true;
    }

    static boolean enabled() {
        return installed && TunerConfig.enabled("preserveEnchantWithMobBooks");
    }

    record BoundRelic(ItemStack stack, Consumer<ItemStack> persist) {
        void write(CompoundTag data) {
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
            persist.accept(stack);
        }
    }

    private static CompoundTag data(ItemStack relic) {
        return relic.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    // Resolve the optional mod only after registration, on the first server-side operation.
    static final class Api {
        static final MobEnchantAccess ACCESS;
        static final Method ENTRIES, HOLDER, LEVEL, RESOLVE, ALLOWED, ADD;

        static {
            try {
                ACCESS = new MobEnchantAccess();
                Class<?> utils = Class.forName("baguchi.enchantwithmob.utils.MobEnchantUtils");
                ENTRIES = ACCESS.storage.getMethod("getMobEnchants");
                HOLDER = ACCESS.entry.getMethod("getMobEnchant");
                LEVEL = ACCESS.entry.getMethod("getEnchantLevel");
                RESOLVE = utils.getMethod("getEnchantFromNBT", CompoundTag.class, RegistryAccess.class);
                ALLOWED = utils.getMethod("checkAllowMobEnchantFromMob", Holder.class, LivingEntity.class, ACCESS.context);
                ADD = ACCESS.storage.getMethod("addMobEnchant", LivingEntity.class, Holder.class, int.class);
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException("Unexpected Enchant With Mob API", ex);
            }
        }

        static List<?> entries(LivingEntity target) throws ReflectiveOperationException {
            return (List<?>) ENTRIES.invoke(ACCESS.storage(target));
        }
    }

    public static int beforeBook(LivingEntity target, ItemStack book) {
        if (!enabled() || MobEnchantAccess.bound(target) == null
                || !BOOK.equals(BuiltInRegistries.ITEM.getKey(book.getItem()).toString())) return -1;
        try {
            return Api.entries(target).size();
        } catch (ReflectiveOperationException ex) {
            LOG.warn("Cannot read mob enchantments before book use", ex);
            return -1;
        }
    }

    public static void afterBook(LivingEntity target, int first) {
        if (first < 0) return;
        BoundRelic relic = MobEnchantAccess.bound(target);
        if (relic == null) return;
        try {
            List<?> entries = Api.entries(target);
            if (entries.size() <= first) return;
            CompoundTag data = data(relic.stack());
            CompoundTag saved = data.get(KEY) instanceof CompoundTag tag ? tag : new CompoundTag();
            for (int i = first; i < entries.size(); i++) {
                Object entry = entries.get(i);
                Holder<?> holder = (Holder<?>) Api.HOLDER.invoke(entry);
                int level = (int) Api.LEVEL.invoke(entry);
                if (level > 0) holder.unwrapKey().ifPresent(key -> saved.putInt(MobEnchantAccess.id(key), level));
            }
            if (saved.isEmpty()) return;
            data.put(KEY, saved);
            relic.write(data);
        } catch (ReflectiveOperationException ex) {
            LOG.warn("Cannot save mob enchantments from book", ex);
        }
    }

    /** Explicit cleansing is permanent even when the administrator has paused preservation. */
    public static void clear(LivingEntity target) {
        if (!installed) return;
        BoundRelic relic = MobEnchantAccess.bound(target);
        if (relic == null) return;
        CompoundTag data = data(relic.stack());
        if (!data.contains(KEY)) return;
        data.remove(KEY);
        relic.write(data);
    }

    public static void restoreAfterCasterLeaves(LivingEntity target) {
        if (!enabled() || !target.isAlive()) return;
        BoundRelic relic = MobEnchantAccess.bound(target);
        if (relic != null) restore(target, relic.stack());
    }

    /** Called before restoring health on a fresh server entity. The mod checks duplicates and compatibility. */
    public static void restore(LivingEntity target, ItemStack relic) {
        if (!enabled() || !(data(relic).get(KEY) instanceof CompoundTag saved)) return;
        try {
            Object storage = Api.ACCESS.storage(target);
            Object context = MobEnchantAccess.context(target, storage);
            for (String id : MobEnchantAccess.keys(saved)) {
                int level = MobEnchantAccess.level(saved, id);
                if (level <= 0 || level > 255 || !MobEnchantAccess.valid(id)) continue;
                CompoundTag entry = new CompoundTag();
                entry.putString("MobEnchant", id);
                Optional<?> enchant = (Optional<?>) Api.RESOLVE.invoke(null, entry, target.level().registryAccess());
                if (enchant.isPresent() && (boolean) Api.ALLOWED.invoke(null, enchant.get(), target, context)) {
                    Api.ADD.invoke(storage, target, enchant.get(), level);
                }
            }
        } catch (ReflectiveOperationException ex) {
            LOG.warn("Cannot restore mob enchantments for Echo {}", target.getUUID(), ex);
        }
    }
}
