package com.yuriscat.echowarrior.compat.combat;

import com.yuriscat.echowarrior.compat.entity.EchoWarriorEntity1211;
import com.yuriscat.echowarrior.compat.item.EchoTalentSystem1211;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/** NeoForge discards the magic-absorb return and uses the damage container instead. */
public final class EchoProtection1211 {
    private static boolean usesDamageEvent;

    private EchoProtection1211() {}

    public static void useDamageEvent() { usesDamageEvent = true; }
    public static boolean usesDamageEvent() { return usesDamageEvent; }

    public static float apply(LivingEntity victim, DamageSource source, float remaining) {
        if (!(remaining > 0) || !Float.isFinite(remaining)) return remaining;
        remaining = FormationAura1211.modifyFinalIncomingDamage(victim, remaining);
        if (!(victim instanceof EchoWarriorEntity1211 echo)) return remaining;
        remaining = EchoTalentSystem1211.modifyFinalIncomingDamage(victim, source, remaining);
        remaining = echo.echoEquipment().absorb(remaining);
        return echo.applySkillProtection(source, remaining);
    }
}
