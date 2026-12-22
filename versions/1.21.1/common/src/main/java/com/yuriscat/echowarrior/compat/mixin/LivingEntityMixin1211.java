package com.yuriscat.echowarrior.compat.mixin;

import com.yuriscat.echowarrior.compat.progress.EchoExperienceSystem1211;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import net.minecraft.server.level.ServerLevel;

import com.yuriscat.echowarrior.compat.combat.EchoProtection1211;
import com.yuriscat.echowarrior.compat.entity.JapaneseSamuraiEchoEntity1211;
import com.yuriscat.echowarrior.compat.item.EchoTalentSystem1211;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin1211 {
    @Inject(method = "tickDeath", at = @At("HEAD"))
    private void echoWarrior1211$deathSoulParticles(CallbackInfo callback) {
        LivingEntity self = (LivingEntity)(Object)this;
        // Keep the vanilla red flash/fall. Emit before its final removal, on the server only.
        if (self instanceof com.yuriscat.echowarrior.compat.entity.EchoWarriorEntity1211
                && self.level() instanceof net.minecraft.server.level.ServerLevel level
                && self.deathTime == 19 && !self.isRemoved()) {
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.SOUL,
                    self.getX(), self.getY() + 1.0, self.getZ(), 24, 0.35, 0.7, 0.35, 0.02);
        }
    }

    @Inject(method = "travel", at = @At("HEAD"), cancellable = true)
    private void echoWarrior1211$freezeSamuraiStabTarget(Vec3 input, CallbackInfo callback) {
        LivingEntity self = (LivingEntity)(Object)this;
        if (!self.level().isClientSide() && JapaneseSamuraiEchoEntity1211.isTemporarilyPinned(self)) {
            self.setDeltaMovement(Vec3.ZERO);
            callback.cancel();
        }
    }

    @Inject(method = "doHurtTarget", at = @At("HEAD"), cancellable = true)
    private void echoWarrior1211$blockPinnedMeleeAttack(Entity target,
                                                         CallbackInfoReturnable<Boolean> callback) {
        LivingEntity self = (LivingEntity)(Object)this;
        if (JapaneseSamuraiEchoEntity1211.isTemporarilyPinned(self)) callback.setReturnValue(false);
    }

    @Inject(method = "setLastHurtMob", at = @At("HEAD"), cancellable = true)
    private void echoWarrior1211$rememberMultipartBoss(Entity target, CallbackInfo callback) {
        if ((Object)this instanceof Player && target instanceof EnderDragonPart dragonPart) {
            ((LivingEntity)(Object)this).setLastHurtMob(dragonPart.parentMob);
            callback.cancel();
        }
    }

    @Inject(method = "getDamageAfterMagicAbsorb", at = @At("RETURN"), cancellable = true)
    private void echoWarrior1211$applyFormationShield(DamageSource source, float damage,
                                                       CallbackInfoReturnable<Float> callback) {
        if (EchoProtection1211.usesDamageEvent()) return;
        float remaining = callback.getReturnValue();
        float adjusted = EchoProtection1211.apply((LivingEntity)(Object)this, source, remaining);
        if (adjusted != remaining) callback.setReturnValue(adjusted);
    }

    @Inject(method = "getDamageAfterArmorAbsorb", at = @At("HEAD"), cancellable = true)
    private void echoWarrior$applyConeArmor(DamageSource source, float damage, CallbackInfoReturnable<Float> callback) {
        if (!source.is(com.yuriscat.echowarrior.compat.ModDamageTypes1211.ARMOR_PIERCING_ARROW)
                || !(source.getDirectEntity() instanceof com.yuriscat.echowarrior.compat.entity.EgyptianArcherArrowEntity1211 arrow)) return;
        LivingEntity victim = (LivingEntity)(Object)this;
        float armor = (float)(victim.getArmorValue() * com.yuriscat.echowarrior.compat.item.EchoSkillScaling1211.remainingArmor(arrow.armorPenetration()));
        float toughness = (float)victim.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS);
        // Outgoing talents/crit have already run. Apply armor once, at the normal mitigation boundary.
        callback.setReturnValue(net.minecraft.world.damagesource.CombatRules.getDamageAfterAbsorb(victim, damage, source, armor, toughness));
    }

    // Death events run before loot on NeoForge and after it on Fabric. Observe the
    // common loot path instead, including the result of any loader XP adjustment.
    @Unique private int echoWarrior$droppedXp;

    @Inject(method = "dropAllDeathLoot", at = @At("HEAD"))
    private void echoWarrior$beginDeathLoot(ServerLevel level, DamageSource source, CallbackInfo ci) {
        echoWarrior$droppedXp = -1;
    }

    @ModifyArg(method = "dropExperience", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/ExperienceOrb;award(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/Vec3;I)V"),
            index = 2)
    private int echoWarrior$observeExperienceDrop(int amount) {
        echoWarrior$droppedXp = Math.max(0, amount);
        return amount;
    }

    @Inject(method = "dropAllDeathLoot", at = @At("RETURN"))
    private void echoWarrior$finishDeathLoot(ServerLevel level, DamageSource source, CallbackInfo ci) {
        LivingEntity victim = (LivingEntity)(Object)this;
        int reward = echoWarrior$droppedXp;
        EchoExperienceSystem1211.afterDeath(victim, source, reward);
        if (reward > 0) EchoTalentSystem1211.awardMentorBonus(victim, source, reward);
    }
}
