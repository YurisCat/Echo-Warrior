package com.yuriscat.echowarrior.compat.mixin;

import com.yuriscat.echowarrior.compat.entity.EchoPvp1201;
import net.minecraft.server.level.ServerPlayer;

import com.yuriscat.echowarrior.compat.progress.EchoExperienceSystem1201;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import com.yuriscat.echowarrior.compat.combat.FormationAura1201;
import com.yuriscat.echowarrior.compat.entity.JapaneseSamuraiEchoEntity1201;
import com.yuriscat.echowarrior.compat.item.EchoTalentSystem1201;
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
public abstract class LivingEntityMixin1201 {
    @Inject(method = "tickDeath", at = @At("HEAD"))
    private void echoWarrior1201$deathSoulParticles(CallbackInfo callback) {
        LivingEntity self = (LivingEntity)(Object)this;
        // Keep the vanilla red flash/fall. Emit before its final removal, on the server only.
        if (self instanceof com.yuriscat.echowarrior.compat.entity.EchoWarriorEntity1201
                && self.level() instanceof net.minecraft.server.level.ServerLevel level
                && self.deathTime == 19 && !self.isRemoved()) {
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.SOUL,
                    self.getX(), self.getY() + 1.0, self.getZ(), 24, 0.35, 0.7, 0.35, 0.02);
        }
    }

    @Inject(method = "die", at = @At("TAIL"))
    private void echoWarrior1201$afterDeath(DamageSource source, CallbackInfo ci) {
        LivingEntity self = (LivingEntity)(Object)this;
        if (self.level().isClientSide) return;
        if (self instanceof com.yuriscat.echowarrior.compat.entity.EchoWarriorEntity1201 echo) {
            com.yuriscat.echowarrior.compat.binding.EchoBindingSystem1201.deactivate(echo);
        }
    }
    @Inject(method = "travel", at = @At("HEAD"), cancellable = true)
    private void echoWarrior1201$freezeSamuraiStabTarget(Vec3 input, CallbackInfo callback) {
        LivingEntity self = (LivingEntity)(Object)this;
        if (!self.level().isClientSide() && JapaneseSamuraiEchoEntity1201.isTemporarilyPinned(self)) {
            self.setDeltaMovement(Vec3.ZERO);
            callback.cancel();
        }
    }

    @Inject(method = "doHurtTarget", at = @At("HEAD"), cancellable = true)
    private void echoWarrior1201$blockPinnedMeleeAttack(Entity target,
                                                         CallbackInfoReturnable<Boolean> callback) {
        LivingEntity self = (LivingEntity)(Object)this;
        if (JapaneseSamuraiEchoEntity1201.isTemporarilyPinned(self)) callback.setReturnValue(false);
    }

    @Inject(method = "setLastHurtMob", at = @At("HEAD"), cancellable = true)
    private void echoWarrior1201$rememberMultipartBoss(Entity target, CallbackInfo callback) {
        if ((Object)this instanceof Player && target instanceof EnderDragonPart dragonPart) {
            ((LivingEntity)(Object)this).setLastHurtMob(dragonPart.parentMob);
            callback.cancel();
        }
    }

    @Inject(method = "getDamageAfterMagicAbsorb", at = @At("RETURN"), cancellable = true)
    private void echoWarrior1201$applyFormationShield(DamageSource source, float damage,
                                                       CallbackInfoReturnable<Float> callback) {
        LivingEntity victim = (LivingEntity)(Object)this;
        float formationAdjusted = FormationAura1201.modifyFinalIncomingDamage(victim, callback.getReturnValue());
        callback.setReturnValue(EchoTalentSystem1201.modifyFinalIncomingDamage(victim, source, formationAdjusted));
    }

    @Inject(method = "getDamageAfterArmorAbsorb", at = @At("HEAD"), cancellable = true)
    private void echoWarrior$applyConeArmor(DamageSource source, float damage, CallbackInfoReturnable<Float> callback) {
        if (!source.is(com.yuriscat.echowarrior.compat.ModDamageTypes1201.ARMOR_PIERCING_ARROW)
                || !(source.getDirectEntity() instanceof com.yuriscat.echowarrior.compat.entity.EgyptianArcherArrowEntity1201 arrow)) return;
        LivingEntity victim = (LivingEntity)(Object)this;
        float armor = (float)(victim.getArmorValue() * com.yuriscat.echowarrior.compat.item.EchoSkillScaling1201.remainingArmor(arrow.armorPenetration()));
        float toughness = (float)victim.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS);
        // Outgoing talents/crit have already run. Apply armor once, at the normal mitigation boundary.
        callback.setReturnValue(net.minecraft.world.damagesource.CombatRules.getDamageAfterAbsorb(damage, armor, toughness));
    }

    // Observe the common drop path, including any loader XP adjustment.
    @Unique private int echoWarrior$droppedXp;

    @Inject(method = "dropAllDeathLoot", at = @At("HEAD"))
    private void echoWarrior$beginDeathLoot(DamageSource source, CallbackInfo ci) {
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
    private void echoWarrior$finishDeathLoot(DamageSource source, CallbackInfo ci) {
        LivingEntity victim = (LivingEntity)(Object)this;
        // ServerPlayer.die bypasses LivingEntity.die but shares the loot path.
        if (victim instanceof ServerPlayer player) EchoPvp1201.prune(player.server, player.getUUID());
        int reward = echoWarrior$droppedXp;
        EchoExperienceSystem1201.afterDeath(victim, source, reward);
        if (reward > 0) EchoTalentSystem1201.awardMentorBonus(victim, source, reward);
    }
}
