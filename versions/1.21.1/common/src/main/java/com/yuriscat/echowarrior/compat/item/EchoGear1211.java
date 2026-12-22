package com.yuriscat.echowarrior.compat.item;

import com.yuriscat.echowarrior.compat.EchoHeroType1211;
import com.yuriscat.echowarrior.item.EchoGearConfig;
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
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.component.ItemContainerContents;

/** Original indices 0..7 are part of the save format. Never reorder these appended slots. */
public final class EchoGear1211 {
    public static final int START = 8, WEAPON = START + 4, END = WEAPON + 1;
    public static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST,
            EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND};
    public static final int[] SLOT_Y = {20, 38, 56, 74, 94};
    private EchoGear1211() {}

    public static SimpleContainer contents(ItemStack summoner) {
        SimpleContainer result = new SimpleContainer(END);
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
        if (stack.isEmpty() || stack.getItem() instanceof EchoSummonerItem1211 || stack.getItem() instanceof EchoRelicItem1211
                || EchoSummonerAccessory1211.isAccessory(stack)) return -1;
        var wearable = Equipable.get(stack);
        if (wearable != null && index(wearable.getEquipmentSlot()) >= 0 && wearable.getEquipmentSlot() != EquipmentSlot.MAINHAND)
            return START + index(wearable.getEquipmentSlot());
        if (ranged(stack) || stack.getItem() instanceof TridentItem || stack.getItem() instanceof MaceItem
                || stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES)
                || extra(stack, Attributes.ATTACK_DAMAGE, 1, EquipmentSlot.MAINHAND) > 0) return WEAPON;
        return -1;
    }

    public static double extra(ItemStack stack, Holder<Attribute> attribute, double base, EquipmentSlot slot) {
        if (stack.isEmpty()) return 0;
        return value(stack, attribute, base, slot, base) - base;
    }

    // 1.21.1's ItemAttributeModifiers.compute mixes different attributes. Use the loader's
    // per-stack modifier query (including NeoForge callbacks), excluding enchantments here.
    private static double value(ItemStack stack, Holder<Attribute> attribute, double base, EquipmentSlot slot, double absent) {
        ItemStack raw = stack;
        if (stack.isEnchanted()) {
            raw = stack.copy();
            raw.set(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        }
        double[] value = {base};
        boolean[] found = {false};
        raw.forEachModifier(slot, (holder, modifier) -> {
            if (!holder.equals(attribute)) return;
            found[0] = true;
            value[0] += switch (modifier.operation()) {
                case ADD_VALUE -> modifier.amount();
                case ADD_MULTIPLIED_BASE -> modifier.amount() * base;
                case ADD_MULTIPLIED_TOTAL -> modifier.amount() * value[0];
            };
        });
        return found[0] && Double.isFinite(value[0]) ? value[0] : absent;
    }

    public static double speed(ItemStack weapon) {
        if (weapon.isEmpty() || ranged(weapon)) return 1;
        double rate = value(weapon, Attributes.ATTACK_SPEED, 4, EquipmentSlot.MAINHAND, Double.NaN);
        return Double.isNaN(rate) ? 1 : EchoGearConfig.get().speed(Math.max(0, rate));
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

    public static boolean archer(EchoHeroType1211 type) { return type == EchoHeroType1211.EGYPTIAN_ARCHER; }
}
