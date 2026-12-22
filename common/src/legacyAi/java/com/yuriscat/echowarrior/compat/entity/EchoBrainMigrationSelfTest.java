package com.yuriscat.echowarrior.compat.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.LivingEntity;

/** Covers the exact old payload and ensures migration leaves unrelated NBT untouched. */
final class EchoBrainMigrationSelfTest {
    private EchoBrainMigrationSelfTest() {}

    static void checkFormats() {
        CompoundTag source = new CompoundTag();
        source.putString("fixture:property", "preserve");
        unchanged(source);
        source.putString("Brain", "unexpected type");
        unchanged(source);

        CompoundTag brain = new CompoundTag();
        source.put("Brain", brain);
        CompoundTag original = source.copy();
        CompoundTag expected = source.copy();
        expected.getCompound("Brain").put("memories", new CompoundTag());
        CompoundTag migrated = EchoBrainMigration.forLoad(source);
        if (!migrated.equals(expected) || !source.equals(original)) {
            throw new IllegalStateException("Legacy Echo Brain conversion changed the wrong fields");
        }
        unchanged(migrated);
        brain.putInt("fixture:extension", 7);
        unchanged(source);
        CompoundTag memories = new CompoundTag();
        memories.putLong("fixture:memory", 123L);
        brain.put("memories", memories);
        unchanged(source);
    }

    private static void unchanged(CompoundTag source) {
        CompoundTag original = source.copy();
        if (EchoBrainMigration.forLoad(source) != source || !original.equals(source)) {
            throw new IllegalStateException("Unexpected migration of Echo NBT " + original);
        }
    }

    static void checkLoad(LivingEntity echo) {
        // Exercise the real reader. The server smoke suite also rejects Brain decoder errors.
        CompoundTag legacy = echo.saveWithoutId(new CompoundTag());
        legacy.put("Brain", new CompoundTag());
        echo.load(legacy);
        CompoundTag saved = echo.saveWithoutId(new CompoundTag());
        if (!saved.getCompound("Brain").contains("memories", Tag.TAG_COMPOUND)
                || !saved.getUUID("UUID").equals(legacy.getUUID("UUID"))) {
            throw new IllegalStateException("Failed to reload empty Echo Brain for " + echo.getType());
        }
    }
}
