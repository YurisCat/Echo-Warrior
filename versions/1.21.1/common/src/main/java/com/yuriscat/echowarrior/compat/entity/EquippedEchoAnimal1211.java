package com.yuriscat.echowarrior.compat.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/** Minecraft 1.21.1 keeps the legionary on TamableAnimal for pet integrations. Both entity
 * bases delegate to the same equipment controller and preserve vanilla's physical inventory. */
public abstract class EquippedEchoAnimal1211 extends TamableAnimal {
    private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(
            EquippedEchoAnimal1211.class, EntityDataSerializers.INT);
    private final EchoEquipment1211 gear = new EchoEquipment1211(this, LOOK);
    private boolean physicalOnly;

    protected EquippedEchoAnimal1211(EntityType<? extends TamableAnimal> type, Level level) { super(type, level); }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(LOOK, 0);
    }

    public final EchoEquipment1211 echoEquipment() { return gear; }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        gear.onRead(tag.getFloat("Health"));
    }

    @Override public void tick() {
        gear.prepare();
        super.tick();
        gear.tick();
    }

    @Override public ItemStack getItemBySlot(EquipmentSlot slot) {
        if (!physicalOnly && gear != null) {
            var stack = gear.view(slot);
            if (!stack.isEmpty()) return stack;
        }
        return super.getItemBySlot(slot);
    }

    @Override public Iterable<ItemStack> getHandSlots() { return List.of(getMainHandItem(), getOffhandItem()); }
    @Override public Iterable<ItemStack> getArmorSlots() {
        return List.of(getItemBySlot(EquipmentSlot.FEET), getItemBySlot(EquipmentSlot.LEGS),
                getItemBySlot(EquipmentSlot.CHEST), getItemBySlot(EquipmentSlot.HEAD));
    }
    @Override public Iterable<ItemStack> getArmorAndBodyArmorSlots() {
        if (getItemBySlot(EquipmentSlot.BODY).isEmpty()) return getArmorSlots();
        return List.of(getItemBySlot(EquipmentSlot.FEET), getItemBySlot(EquipmentSlot.LEGS),
                getItemBySlot(EquipmentSlot.CHEST), getItemBySlot(EquipmentSlot.HEAD), getItemBySlot(EquipmentSlot.BODY));
    }

    @Override public void hurtArmor(DamageSource source, float damage) {
        doHurtEquipment(source, damage, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
        gear.flushGear();
    }

    @Override public void hurtHelmet(DamageSource source, float damage) {
        doHurtEquipment(source, damage, EquipmentSlot.HEAD);
        gear.flushGear();
    }

    // Looting and modded drop chances must never produce a second copy of a bound stack.
    @Override protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        gear.flushGear();
        physicalOnly = true;
        try { super.dropCustomDeathLoot(level, source, recentlyHit); }
        finally { physicalOnly = false; }
    }

    @Override public Set<EquipmentSlot> dropPreservedEquipment(Predicate<ItemStack> test) {
        physicalOnly = true;
        try { return super.dropPreservedEquipment(test); }
        finally { physicalOnly = false; }
    }
}
