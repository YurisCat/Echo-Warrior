package com.yuriscat.echowarrior.integration.mobenchants;

import com.yuriscat.echowarrior.config.TunerConfig;
import com.yuriscat.echowarrior.integration.mobenchants.MobEnchantBooks.Api;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Exercises the installed mod's transformed methods in the existing isolated server fixtures. */
public final class MobEnchantSelfTest {
    private static final String PROTECTION = "enchantwithmob:protection";
    private static final String SPEED = "enchantwithmob:speedy";
    private static final String TEMPORARY = "enchantwithmob:strong";
    private static final Map<String, Integer> BOOK = Map.of(PROTECTION, 4, SPEED, 1);

    private MobEnchantSelfTest() {}

    public static void verify(LivingEntity hero, LivingEntity caster) {
        if (!MobEnchantBooks.enabled()) return;
        try {
            Object storage = Api.ACCESS.storage(hero);
            Class<?> type = Api.ACCESS.storage;
            var remove = type.getMethod("removeAllMobEnchant", LivingEntity.class);
            var release = type.getMethod("removeMobEnchantFromOwner", LivingEntity.class);
            var temporary = type.getMethod("addMobEnchantFromOwner", LivingEntity.class, Holder.class,
                    int.class, LivingEntity.class);
            CompoundTag entry = new CompoundTag();
            entry.putString("MobEnchant", TEMPORARY);
            var strong = (Optional<?>) Api.RESOLVE.invoke(null, entry, hero.level().registryAccess());
            temporary.invoke(storage, hero, strong.orElseThrow(), 1, caster);
            useBook(hero, caster, storage);
            expect(hero, Map.of(PROTECTION, 4, SPEED, 1, TEMPORARY, 1));
            release.invoke(storage, hero);
            expect(hero, BOOK);
            var ops = RegistryOps.create(NbtOps.INSTANCE, hero.level().registryAccess());
            var relic = MobEnchantAccess.bound(hero).stack();
            var saved = ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, relic).getOrThrow()).getOrThrow();
            MobEnchantBooks.restore(hero, saved);
            expect(hero, BOOK);

            TunerConfig.withTestValues(Map.of("preserveEnchantWithMobBooks", 0.0), () -> {
                try {
                    remove.invoke(storage, hero);
                    MobEnchantBooks.restore(hero, saved);
                    expect(hero, Map.of());
                    var current = MobEnchantAccess.bound(hero).stack();
                    if (current.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag()
                            .contains(MobEnchantBooks.KEY)) throw new IllegalStateException("Paused cleansing left a record");
                } catch (ReflectiveOperationException ex) {
                    throw new IllegalStateException(ex);
                }
            });
            MobEnchantBooks.restore(hero, saved);
            expect(hero, BOOK);
            remove.invoke(storage, hero);
            useBook(hero, caster, storage);
            temporary.invoke(storage, hero, strong.orElseThrow(), 1, caster);
            release.invoke(storage, hero);
            expect(hero, BOOK);
            org.slf4j.LoggerFactory.getLogger("echo_warrior").info(
                    "[MobEnchantSelfTest] PASS books=2 caster=both-orders codec=true duplicate=false paused-cleanse=true");
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Enchant With Mob fixture failed", ex);
        }
    }

    private static void useBook(LivingEntity hero, LivingEntity caster, Object storage) throws ReflectiveOperationException {
        CompoundTag levels = new CompoundTag();
        BOOK.forEach(levels::putInt);
        CompoundTag enchants = new CompoundTag();
        enchants.put("levels", levels);
        CompoundTag components = new CompoundTag();
        components.put("enchantwithmob:mob_enchantments", enchants);
        CompoundTag book = new CompoundTag();
        book.putString("id", "enchantwithmob:mob_enchant_book");
        book.put("components", components);
        var ops = RegistryOps.create(NbtOps.INSTANCE, hero.level().registryAccess());
        var stack = ItemStack.CODEC.parse(ops, book).getOrThrow();
        var apply = Class.forName("baguchi.enchantwithmob.utils.MobEnchantUtils")
                .getMethod("addItemMobEnchantToEntity", ItemStack.class, LivingEntity.class,
                        LivingEntity.class, Api.ACCESS.context);
        if (!(boolean) apply.invoke(null, stack, hero, caster, MobEnchantAccess.context(hero, storage)))
            throw new IllegalStateException("Upstream rejected the fixture book");
    }

    public static void verifyResummoned(LivingEntity hero) {
        if (!MobEnchantBooks.enabled()) return;
        try {
            expect(hero, BOOK);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static void expect(LivingEntity hero, Map<String, Integer> expected) throws ReflectiveOperationException {
        var actual = new HashMap<String, Integer>();
        for (var entry : Api.entries(hero)) {
            var holder = (Holder<?>) Api.HOLDER.invoke(entry);
            var id = MobEnchantAccess.id(holder.unwrapKey().orElseThrow());
            if (actual.put(id, (int) Api.LEVEL.invoke(entry)) != null)
                throw new IllegalStateException("Duplicate mob enchantment " + id);
        }
        if (!expected.equals(actual)) throw new IllegalStateException("Expected " + expected + ", got " + actual);
    }
}
