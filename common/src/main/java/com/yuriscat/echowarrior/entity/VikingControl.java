package com.yuriscat.echowarrior.entity;

import com.yuriscat.echowarrior.EchoWarrior;
import com.yuriscat.echowarrior.ModEffects;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

public final class VikingControl extends MobEffect {
	public VikingControl(boolean armorBreak) {
		super(MobEffectCategory.HARMFUL, armorBreak ? 0x917766 : 0xCFA857);
		if (armorBreak) addAttributeModifier(Attributes.ARMOR, EchoWarrior.id("hook_armor_break"),
				-1, AttributeModifier.Operation.ADD_VALUE);
		else addAttributeModifier(Attributes.MOVEMENT_SPEED, EchoWarrior.id("hook_stun"),
				-1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
	}

	static void apply(LivingEntity target, boolean enraged, int armorBreak) {
		target.addEffect(new MobEffectInstance(ModEffects.HOOK_STUN, enraged ? 20 : 10, 0, false, false, false));
		target.addEffect(new MobEffectInstance(ModEffects.HOOK_ARMOR_BREAK, enraged ? 100 : 60, armorBreak - 1, false, false, false));
		if (target instanceof Mob mob) mob.getNavigation().stop();
		target.stopUsingItem();
	}
}
