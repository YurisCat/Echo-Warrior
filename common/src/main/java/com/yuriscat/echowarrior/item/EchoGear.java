package com.yuriscat.echowarrior.item;

import com.yuriscat.echowarrior.menu.SummonerMenu;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemContainerContents;

/** Original indices 0..7 are part of the save format. Never reorder these appended slots. */
public final class EchoGear {
    public static final int START = 8, WEAPON = START + 4, END = WEAPON + 1;
    public static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST,
            EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND};
    public static final int[] SLOT_Y = {20, 38, 56, 74, 94};
    private EchoGear() {}

    public static SimpleContainer contents(ItemStack summoner) {
        SimpleContainer result = new SimpleContainer(SummonerMenu.CUSTOM_SLOT_COUNT);
        summoner.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(result.getItems());
        return result;
    }

    public static int index(EquipmentSlot slot) {
        for (int i = 0; i < SLOTS.length; i++) if (SLOTS[i] == slot) return i;
        return -1;
    }

    public static boolean ranged(ItemStack item) {
        return item.getItem() instanceof BowItem || item.getItem() instanceof CrossbowItem
                || item.is(ItemTags.BOW_ENCHANTABLE) || item.is(ItemTags.CROSSBOW_ENCHANTABLE);
    }

    public static int slot(ItemStack stack) {
        if (stack.isEmpty() || stack.getItem() instanceof TestEchoSummonerItem || stack.getItem() instanceof EchoRelicItem
                || EchoSummonerAccessory.isAccessory(stack)) return -1;
        var wearable = stack.get(DataComponents.EQUIPPABLE);
        if (wearable != null && index(wearable.slot()) >= 0 && wearable.slot() != EquipmentSlot.MAINHAND)
            return START + index(wearable.slot());
        if (ranged(stack) || stack.has(DataComponents.WEAPON) || stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES)
                || extra(stack, Attributes.ATTACK_DAMAGE, 1, EquipmentSlot.MAINHAND) > 0) return WEAPON;
        return -1;
    }

    public static double extra(ItemStack stack, Holder<Attribute> attribute, double base, EquipmentSlot slot) {
        if (stack.isEmpty()) return 0;
        return stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY)
                .compute(attribute, base, slot) - base;
    }

    public static double speed(ItemStack weapon) {
        if (weapon.isEmpty() || ranged(weapon)) return 1;
        var modifiers = weapon.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
        for (var entry : modifiers.modifiers()) {
            if (entry.attribute() == Attributes.ATTACK_SPEED && entry.slot().test(EquipmentSlot.MAINHAND))
                return EchoGearConfig.get().speed(Math.max(0, modifiers.compute(Attributes.ATTACK_SPEED, 4, EquipmentSlot.MAINHAND)));
        }
        return 1;
    }

    public static double damage(ItemStack weapon, boolean rangedAttack, double base) {
        if (weapon.isEmpty() || ranged(weapon) != rangedAttack) return 0;
        return extra(weapon, Attributes.ATTACK_DAMAGE, base, EquipmentSlot.MAINHAND) * EchoGearConfig.get().weapon();
    }

    public static double armorBonus(Container bag, Holder<Attribute> attribute, double base) {
        double sum = 0;
        for (int i = 0; i < 4; i++) {
            sum += extra(bag.getItem(START + i), attribute, base, SLOTS[i]);
        }
        return sum * EchoGearConfig.get().armor();
    }

    public static boolean archer(EchoHeroType type) { return type == EchoHeroType.EGYPTIAN_ARCHER; }
}
