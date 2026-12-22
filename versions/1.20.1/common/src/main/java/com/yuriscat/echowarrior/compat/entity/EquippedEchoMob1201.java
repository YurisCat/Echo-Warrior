package com.yuriscat.echowarrior.compat.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** The legionary keeps its required TamableAnimal base and delegates to the same state object. */
public abstract class EquippedEchoMob1201 extends PathfinderMob implements EchoWarriorEntity1201 {
    protected EquippedEchoMob1201(EntityType<? extends PathfinderMob> type, Level level) { super(type, level); }
    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(GEAR_LOOK, 0);
    }

    private static final EntityDataAccessor<Integer> GEAR_LOOK = SynchedEntityData.defineId(
            EquippedEchoMob1201.class, EntityDataSerializers.INT);
    private final EchoGearState1201 gear = new EchoGearState1201(this, GEAR_LOOK);

    @Override public EchoGearState1201 gearState() { return gear; }
    @Override public void tick() {
        gear.beforeTick();
        super.tick();
        gear.afterTick();
    }
    @Override public ItemStack getItemBySlot(EquipmentSlot slot) {
        var view = gear == null ? ItemStack.EMPTY : gear.view(slot);
        return view.isEmpty() ? super.getItemBySlot(slot) : view;
    }
    // Mob returns its raw inventory lists on 1.20.1. EnchantmentHelper iterates these directly.
    @Override public Iterable<ItemStack> getArmorSlots() {
        return java.util.List.of(getItemBySlot(EquipmentSlot.FEET), getItemBySlot(EquipmentSlot.LEGS),
                getItemBySlot(EquipmentSlot.CHEST), getItemBySlot(EquipmentSlot.HEAD));
    }
    @Override public Iterable<ItemStack> getHandSlots() { return java.util.List.of(getMainHandItem(), getOffhandItem()); }
    @Override public void hurtArmor(DamageSource source, float amount) { gear.hurtArmor(source, amount, false); }
    @Override public void hurtHelmet(DamageSource source, float amount) { gear.hurtArmor(source, amount, true); }
}
