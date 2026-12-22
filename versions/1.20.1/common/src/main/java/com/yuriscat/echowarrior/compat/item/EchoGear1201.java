package com.yuriscat.echowarrior.compat.item;

import com.yuriscat.echowarrior.compat.EchoHeroType1201;
import com.yuriscat.echowarrior.item.EchoGearConfig;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;

import java.util.List;
import java.util.function.IntFunction;

/** Five appended summoner slots. Read the actual stack to include NBT and loader-provided modifiers. */
public final class EchoGear1201 {
    public static final int START = 8, WEAPON = START + 4, END = WEAPON + 1;
    public static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST,
            EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND};
    public static final int[] SLOT_Y = {20, 38, 56, 74, 94};
    private EchoGear1201() {}

    public static int index(EquipmentSlot slot) {
        for (int i = 0; i < SLOTS.length; i++) if (SLOTS[i] == slot) return i;
        return -1;
    }

    public static boolean archer(EchoHeroType1201 type) { return type == EchoHeroType1201.EGYPTIAN_ARCHER; }

    public static boolean ranged(ItemStack item) {
        return item.getItem() instanceof BowItem || item.getItem() instanceof CrossbowItem;
    }

    public static int slot(ItemStack stack) {
        if (stack.isEmpty() || stack.getItem() instanceof EchoSummonerItem1201
                || stack.getItem() instanceof EchoRelicItem1201 || stack.getItem() instanceof EchoSummonerAccessory1201) return -1;
        EquipmentSlot wearable = LivingEntity.getEquipmentSlotForItem(stack);
        if (wearable.isArmor() && index(wearable) >= 0) return START + index(wearable);
        if (ranged(stack) || stack.getItem() instanceof SwordItem || stack.getItem() instanceof AxeItem
                || stack.is(ItemTags.SWORDS) || stack.is(ItemTags.AXES)
                || extra(stack, Attributes.ATTACK_DAMAGE, 1, EquipmentSlot.MAINHAND) > 0) return WEAPON;
        return -1;
    }

    public static double extra(ItemStack stack, Attribute attribute, double base, EquipmentSlot slot) {
        if (stack.isEmpty()) return 0;
        return apply(stack.getAttributeModifiers(slot).get(attribute), base) - base;
    }

    // Match the modern stack-level ItemAttributeModifiers.compute rule. ADD_MULTIPLIED_BASE
    // always uses the incoming base, even when the same item also has an additive modifier.
    private static double apply(Iterable<AttributeModifier> modifiers, double base) {
        double value = base;
        for (AttributeModifier mod : modifiers) {
            value += switch (mod.getOperation()) {
                case ADDITION -> mod.getAmount();
                case MULTIPLY_BASE -> mod.getAmount() * base;
                case MULTIPLY_TOTAL -> mod.getAmount() * value;
            };
        }
        return Double.isFinite(value) ? value : base;
    }

    public static double speed(ItemStack weapon) {
        if (weapon.isEmpty() || ranged(weapon)) return 1;
        var speed = weapon.getAttributeModifiers(EquipmentSlot.MAINHAND).get(Attributes.ATTACK_SPEED);
        return speed.isEmpty() ? 1 : EchoGearConfig.get().speed(Math.max(0, apply(speed, 4)));
    }

    public static double damage(ItemStack weapon, boolean rangedAttack, double base) {
        if (weapon.isEmpty() || ranged(weapon) != rangedAttack) return 0;
        return extra(weapon, Attributes.ATTACK_DAMAGE, base, EquipmentSlot.MAINHAND) * EchoGearConfig.get().weapon();
    }

    public static double armorBonus(Container bag, Attribute attribute, double base) {
        return armorBonus(i -> bag.getItem(START + i), attribute, base);
    }

    public static double armorBonus(List<ItemStack> contents, Attribute attribute, double base) {
        int offset = contents.size() == SLOTS.length ? 0 : START;
        return armorBonus(i -> contents.size() > offset + i ? contents.get(offset + i) : ItemStack.EMPTY, attribute, base);
    }

    public static double armorBonus(IntFunction<ItemStack> armor, Attribute attribute, double base) {
        double bonus = 0;
        for (int i = 0; i < 4; i++) bonus += extra(armor.apply(i), attribute, base, SLOTS[i]);
        return bonus * EchoGearConfig.get().armor();
    }
}
