package com.yuriscat.echowarrior.compat.entity;

import net.minecraft.nbt.CompoundTag;

/** Only used by Echo entities on 1.20.1 and 1.21.1, before LivingEntity decodes its Brain. */
final class EchoBrainMigration {
    private EchoBrainMigration() {}

    static CompoundTag forLoad(CompoundTag entity) {
        // The old provider wrote Brain:{} when memory persistence was disabled.
        // Leave missing, non-compound and mod-owned nonempty payloads to their normal readers.
        if (!(entity.get("Brain") instanceof CompoundTag brain) || !brain.isEmpty()) return entity;

        CompoundTag migrated = entity.copy();
        migrated.getCompound("Brain").put("memories", new CompoundTag());
        return migrated;
    }
}
