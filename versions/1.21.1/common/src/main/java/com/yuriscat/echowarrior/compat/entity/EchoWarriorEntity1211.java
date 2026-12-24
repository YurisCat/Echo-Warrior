package com.yuriscat.echowarrior.compat.entity;

import com.yuriscat.echowarrior.compat.EchoHeroType1211;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSavedData1211;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSystem1211;
import com.yuriscat.echowarrior.compat.item.EchoAccessorySystem1211;
import com.yuriscat.echowarrior.compat.item.EchoRelicState1211;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/** Common server contract used by every 1.21.1 echo implementation. */
public interface EchoWarriorEntity1211 extends OwnableEntity {
    LivingEntity livingEntity();
    EchoEquipment1211 echoEquipment();
    default void refreshGear() { echoEquipment().refreshGear(); }
    default void flushGear() { echoEquipment().flushGear(); }
    default int gearLook() { return echoEquipment().gearLook(); }
    default void previewLook(int look) { echoEquipment().previewLook(look); }
    default double weaponRate() { return echoEquipment().weaponRate(); }
    default void beginStrike() { echoEquipment().beginStrike(); }
    default boolean strike(ServerLevel level, LivingEntity target, DamageSource source, float amount) {
        return echoEquipment().strike(level, target, source, amount);
    }

    default float applySkillProtection(DamageSource source, float remaining) { return remaining; }

    default boolean reducedMeleeReach() {
        return heroType().attackReach(1.0) < 1.0;
    }

    // Close-range multipliers may put the desired centre distance inside the two bodies.
    // Allow only horizontal contact (plus a small rounding allowance), never a vertical gap.
    double CONTACT_MARGIN = 1.0 / 32.0;
    default boolean inMeleeContact(LivingEntity target) {
        return reducedMeleeReach() && livingEntity().getBoundingBox().inflate(CONTACT_MARGIN, 0, CONTACT_MARGIN)
                .intersects(target.getBoundingBox());
    }

    // A committed contact swing can be pushed apart by collision during its windup.
    // Only the original primary target gets this allowance, never pursuit or sweep targets.
    default boolean withinContactSwing(LivingEntity target, double startReach) {
        if (!reducedMeleeReach() || startReach > (livingEntity().getBbWidth() + target.getBbWidth()) * 0.5 + CONTACT_MARGIN) {
            return false;
        }
        var own = livingEntity().getBoundingBox();
        var other = target.getBoundingBox();
        if (own.maxY <= other.minY || own.minY >= other.maxY) return false;
        double dx = Math.max(0, Math.max(own.minX - other.maxX, other.minX - own.maxX));
        double dz = Math.max(0, Math.max(own.minZ - other.maxZ, other.minZ - own.maxZ));
        return dx * dx + dz * dz <= 0.25 * 0.25;
    }

    default double skillTooltipAttackDamage() {
        return livingEntity().getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
    }

    com.yuriscat.echowarrior.compat.item.EchoRelicState1211.AssistMode assistMode();
    EchoHeroType1211 heroType();
    UUID getOwnerUUID();
    UUID getSummonerId();
    long getBindingGeneration();
    void bindTo(Player owner, UUID summonerId);
    default void bindTo(Player owner, UUID summonerId, long generation) {
        bindTo(owner, summonerId);
        setBindingGeneration(generation);
    }
    default void applyBindingState(EchoBindingSavedData1211.Binding binding, boolean resetAnchor) {
        EchoRelicState1211.applyName(livingEntity(), binding.relic());
        applyRelicState(binding.relic(), resetAnchor);
        EchoAccessorySystem1211.apply(this, binding.accessories());
        refreshGear();
    }
    void applyRelicState(ItemStack relic, boolean preserveHealthGain);
    void recallTo(Player player);

    default void writeMigrationState(CompoundTag tag) { }
    default void readMigrationState(CompoundTag tag) { }

    default UUID getOwnerUuid() { return getOwnerUUID(); }
    default UUID getSummonerUuid() { return getSummonerId(); }
    default LivingEntity ownerEntity() {
        if (!(livingEntity().level() instanceof ServerLevel level) || getOwnerUUID() == null) return null;
        return level.getPlayerByUUID(getOwnerUUID());
    }
    void setBindingGeneration(long generation);
    default void dismiss() { livingEntity().discard(); }
    default void applyModuleState() { EchoAccessorySystem1211.apply(this); }
    default void reflectModuleMeleeDamage(ServerLevel level, net.minecraft.world.damagesource.DamageSource source,
                                          float previousHealth) {
        EchoAccessorySystem1211.reflectMeleeDamage(this, level, source, previousHealth);
    }
    default void onAccessoryDodge(net.minecraft.world.damagesource.DamageSource source) {
        LivingEntity living = livingEntity();
        if (!(living.level() instanceof ServerLevel level)) return;
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD,
                living.getX(), living.getY() + living.getBbHeight() * 0.5, living.getZ(),
                8, 0.28, 0.35, 0.28, 0.05);
        level.playSound(null, living.blockPosition(), net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_NODAMAGE,
                net.minecraft.sounds.SoundSource.PLAYERS, 0.55F, 1.55F);
    }
    default ItemStack activeRelic() {
        return livingEntity().level() instanceof ServerLevel level && getSummonerId() != null
                ? EchoBindingSystem1211.relic(level, getSummonerId())
                : ItemStack.EMPTY;
    }
    default boolean isFormationActive() { return false; }
    default boolean isLegionEnduresActive() { return false; }
    default boolean shouldFollowOwner() {
        ItemStack relic = activeRelic();
        return !relic.isEmpty() && EchoRelicState1211.activityMode(relic) == EchoRelicState1211.ActivityMode.FOLLOW;
    }
    default boolean isFollowMovementSuppressed() { return false; }
}
