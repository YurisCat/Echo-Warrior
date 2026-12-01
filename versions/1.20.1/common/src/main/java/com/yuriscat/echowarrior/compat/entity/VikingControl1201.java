package com.yuriscat.echowarrior.compat.entity;

import com.yuriscat.echowarrior.compat.EchoWarrior1201;
import com.yuriscat.echowarrior.compat.ModEffects1201;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

public final class VikingControl1201 extends MobEffect {
	public VikingControl1201(boolean armorBreak) {
		super(MobEffectCategory.HARMFUL, armorBreak ? 0x917766 : 0xCFA857);
		if (armorBreak) addAttributeModifier(Attributes.ARMOR, "b2a54f1f-0269-45d6-b44c-45e8ccc1c00c",
				-1, AttributeModifier.Operation.ADDITION);
		else addAttributeModifier(Attributes.MOVEMENT_SPEED, "dd890ec7-bcc7-4999-b103-162804555056",
				-1, AttributeModifier.Operation.MULTIPLY_TOTAL);
	}

	static void apply(LivingEntity target, boolean enraged, int armorBreak) {
		target.addEffect(new MobEffectInstance(ModEffects1201.HOOK_STUN, enraged ? 20 : 10, 0, false, false, false));
		target.addEffect(new MobEffectInstance(ModEffects1201.HOOK_ARMOR_BREAK, enraged ? 100 : 60, armorBreak - 1, false, false, false));
		if (target instanceof Mob mob) mob.getNavigation().stop();
		target.stopUsingItem();
	}
}
