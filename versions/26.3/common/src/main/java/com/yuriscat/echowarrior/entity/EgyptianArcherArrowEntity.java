package com.yuriscat.echowarrior.entity;

import com.yuriscat.echowarrior.ModDamageTypes;
import com.yuriscat.echowarrior.ModEffects;
import com.yuriscat.echowarrior.binding.EchoBindingSystem;
import com.yuriscat.echowarrior.item.EchoRelicState;
import com.yuriscat.echowarrior.item.EchoSkillScaling;
import com.yuriscat.echowarrior.item.EchoRelicProgress;
import com.yuriscat.echowarrior.item.EchoGearConfig;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.EnderDragonPart;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.EntityHitResult;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class EgyptianArcherArrowEntity extends Arrow {
	private static final EntityDataAccessor<Integer> ARROW_MODE = SynchedEntityData.defineId(
			EgyptianArcherArrowEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> RAW_DAMAGE = SynchedEntityData.defineId(
			EgyptianArcherArrowEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Boolean> PIERCE_ON_HIT = SynchedEntityData.defineId(
			EgyptianArcherArrowEntity.class, EntityDataSerializers.BOOLEAN);

	private final Set<UUID> hitEntities = new HashSet<>();
	private ItemStack launchWeapon = ItemStack.EMPTY;
	private int extraPierces;
	private boolean hitEffectUsed;

	/** Arrow effects belong to the shot, even when the summoner changes weapons before impact. */
	public void setEchoWeapon(ServerLevel level, ItemStack weapon) {
		if (weapon.isEmpty()) return;
		launchWeapon = weapon.copy();
		extraPierces = EnchantmentHelper.getPiercingCount(level, launchWeapon, new ItemStack(Items.ARROW));
		EnchantmentHelper.onProjectileSpawned(level, launchWeapon, this, broken -> launchWeapon = ItemStack.EMPTY);
	}

	@Override public ItemStack getWeaponItem() {
		return launchWeapon == null || launchWeapon.isEmpty() ? super.getWeaponItem() : launchWeapon;
	}
	private UUID summonerUuid;
	private long bindingGeneration;
    private int launchLevel = 1;
    private UUID controllerUuid;
    private UUID casterUuid;
    private int launchAssistMode = 1;

	public EgyptianArcherArrowEntity(EntityType<? extends EgyptianArcherArrowEntity> type, Level level) {
		super(type, level);
		this.pickup = Pickup.DISALLOWED;
	}

	public void configure(LivingEntity owner, EchoRelicState.EgyptianArrowMode mode, float damage, boolean pierceOnHit) {
		this.setOwner(owner);
		if (owner instanceof EchoWarriorEntity echo) {
			this.summonerUuid = echo.getSummonerUuid();
            this.controllerUuid = echo.getOwnerUuid();
            this.casterUuid = owner.getUUID();
            this.launchAssistMode = echo.assistMode().ordinal();
			this.bindingGeneration = echo.getBindingGeneration();
            this.launchLevel = EchoRelicProgress.level(echo.activeRelic());
		}
		this.entityData.set(ARROW_MODE, mode.ordinal());
		this.entityData.set(RAW_DAMAGE, damage);
		this.entityData.set(PIERCE_ON_HIT, pierceOnHit);
		this.pickup = Pickup.DISALLOWED;
	}

	public double armorPenetration() { return EchoSkillScaling.conePenetration(this.launchLevel); }

	public EchoRelicState.EgyptianArrowMode arrowMode() {
		return EchoRelicState.EgyptianArrowMode.byOrdinal(this.entityData.get(ARROW_MODE));
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(ARROW_MODE, EchoRelicState.EgyptianArrowMode.OFF.ordinal());
		builder.define(RAW_DAMAGE, 5.0F);
		builder.define(PIERCE_ON_HIT, false);
	}

	@Override
	public void tick() {
		if (this.level() instanceof ServerLevel level && (this.summonerUuid == null
				|| !EchoBindingSystem.isActive(level, this.summonerUuid)
				|| EchoBindingSystem.generation(level, this.summonerUuid) != this.bindingGeneration)) {
			this.discard();
			return;
		}
		super.tick();
		if (this.level().isClientSide()) {
			int color = switch (arrowMode()) {
				case LEAF -> 0xE6C84E;
				case CONE -> 0x17120F;
				case OFF -> -1;
			};
			if (color >= 0 && !this.isInGround()) {
				this.level().addParticle(new DustParticleOptions(color, 0.72F),
						this.getX(), this.getY(), this.getZ(), 0.0, 0.0, 0.0);
			}
		} else if (this.isInGround() && this.inGroundTime > 40) {
			this.discard();
		}
	}

	@Override
	protected boolean canHitEntity(Entity entity) {
		LivingEntity target = normalizeLivingTarget(entity);
		if (target != null && this.hitEntities.contains(target.getUUID())) return false;
		if (target != null && !allowsTarget(target)) return false;
		return super.canHitEntity(entity);
	}

	@Override
	protected void onHitEntity(EntityHitResult hitResult) {
		Entity hitEntity = hitResult.getEntity();
		LivingEntity target = normalizeLivingTarget(hitEntity);
		if (!(this.level() instanceof ServerLevel level) || target == null) {
			this.discard();
			return;
		}
		Entity ownerEntity = this.getOwner();
		if (!allowsTarget(target)) return;
		this.hitEntities.add(target.getUUID());
		float damage = this.entityData.get(RAW_DAMAGE);
		if (catGodBonusActive() && target.getType().builtInRegistryHolder().is(EntityTypeTags.UNDEAD)) damage *= 1.20F;
		Entity causingEntity = ownerEntity == null ? this : ownerEntity;
		if (target instanceof EnderDragon && ownerEntity instanceof EgyptianArcherEchoEntity archer
				&& archer.getOwner() != null) {
			// Vanilla only accepts ordinary dragon damage when the causing entity is a
			// player. Keep the projectile and echo ownership, but attribute this special
			// boss hit to the echo's owner so dragon parts use their normal damage rules.
			causingEntity = archer.getOwner();
		}
		DamageSource normalArrowSource = level.damageSources().arrow(this, causingEntity);
		if (!launchWeapon.isEmpty()) {
			float modified = EnchantmentHelper.modifyDamage(level, launchWeapon, target, normalArrowSource, damage);
			damage += (float)((modified - damage) * EchoGearConfig.get().weapon());
		}
		DamageSource actualSource = normalArrowSource;
		if (arrowMode() == EchoRelicState.EgyptianArrowMode.CONE) {
            damage *= (float)EchoSkillScaling.penetrationDamage(armorPenetration());
			actualSource = ModDamageTypes.source(level, ModDamageTypes.ARMOR_PIERCING_ARROW, this, causingEntity);
		}
		boolean damaged = hitEntity.hurtServer(level, actualSource, damage);
		if (damaged) {
			if (!launchWeapon.isEmpty() && (!hitEffectUsed || !"balanced".equals(EchoGearConfig.get().weaponAreaEffectMode))) {
				hitEffectUsed = true;
				float force = EnchantmentHelper.modifyKnockback(level, launchWeapon, target, normalArrowSource, 0);
				if (force > 0) target.knockback(force * 0.6, -getDeltaMovement().x, -getDeltaMovement().z, actualSource, damage, true);
				if (isOnFire()) target.igniteForSeconds(5);
				EnchantmentHelper.doPostAttackEffectsWithItemSource(level, target, normalArrowSource, launchWeapon);
			}
			if (ownerEntity instanceof LivingEntity owner) owner.setLastHurtMob(target);
			if (arrowMode() == EchoRelicState.EgyptianArrowMode.LEAF) {
				if (ownerEntity instanceof EchoWarriorEntity echo) EchoBleeding.apply(level, target, echo, false, this.entityData.get(RAW_DAMAGE));
                else if (this.casterUuid != null) EchoBleeding.applySnapshot(level, target, false,
                        new EchoCombatState.Bleed(this.casterUuid, this.controllerUuid, this.summonerUuid,
                                EchoSkillScaling.bleedingDamage(this.entityData.get(RAW_DAMAGE)),
                                level.getGameTime() + 80, this.launchAssistMode));
				target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40, 0, false, true, true));
			}
		}
		this.playSound(SoundEvents.ARROW_HIT, 1.0F, 1.0F);
		int innate = arrowMode() == EchoRelicState.EgyptianArrowMode.CONE && this.entityData.get(PIERCE_ON_HIT) ? 1 : 0;
		boolean continuePiercing = this.hitEntities.size() <= innate + extraPierces;
		if (!continuePiercing) this.discard();
	}

    private boolean allowsTarget(LivingEntity target) {
        if (this.getOwner() instanceof EgyptianArcherEchoEntity archer) return archer.canAttack(target);
        return !(this.level() instanceof ServerLevel level) || EchoAssistPolicy.allowsStoredTarget(
                level, target, this.summonerUuid, this.controllerUuid, this.launchAssistMode);
    }

    private boolean catGodBonusActive() {
        if (this.getOwner() instanceof EgyptianArcherEchoEntity archer) return archer.isCatGodDamageBonusActive();
        if (!(this.level() instanceof ServerLevel level) || this.summonerUuid == null) return false;
        ItemStack relic = EchoBindingSystem.relic(level, this.summonerUuid);
        return !relic.isEmpty() && EchoRelicState.skillEnabled(relic, EgyptianArcherEchoEntity.SKILL_CAT_GOD);
    }

	private static LivingEntity normalizeLivingTarget(Entity entity) {
		if (entity instanceof LivingEntity living) return living;
		return entity instanceof EnderDragonPart part ? part.parentMob : null;
	}

	@Override
	protected ItemStack getDefaultPickupItem() {
		return ItemStack.EMPTY;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		if (!launchWeapon.isEmpty()) output.store("EchoBow", ItemStack.CODEC, launchWeapon);
		output.putInt("EchoPiercing", extraPierces);
		output.putBoolean("EchoHitEffectUsed", hitEffectUsed);
		if (!hitEntities.isEmpty()) output.putString("EchoHitEntities", String.join(",", hitEntities.stream().map(UUID::toString).toList()));
		output.putInt("ArrowMode", this.entityData.get(ARROW_MODE));
		output.putFloat("RawDamage", this.entityData.get(RAW_DAMAGE));
		output.putBoolean("PierceOnHit", this.entityData.get(PIERCE_ON_HIT));
		if (this.summonerUuid != null) output.putString("SummonerUuid", this.summonerUuid.toString());
		output.putLong("BindingGeneration", this.bindingGeneration);
        output.putInt("LaunchLevel", this.launchLevel);
        if (this.controllerUuid != null) output.putString("ControllerUuid", this.controllerUuid.toString());
        if (this.casterUuid != null) output.putString("CasterUuid", this.casterUuid.toString());
        output.putInt("LaunchAssistMode", this.launchAssistMode);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		launchWeapon = input.read("EchoBow", ItemStack.CODEC).orElse(ItemStack.EMPTY);
		extraPierces = Math.max(0, input.getIntOr("EchoPiercing", 0));
		hitEffectUsed = input.getBooleanOr("EchoHitEffectUsed", false);
		hitEntities.clear();
		for (String id : input.getStringOr("EchoHitEntities", "").split(",")) {
			if (!id.isEmpty()) try { hitEntities.add(UUID.fromString(id)); } catch (IllegalArgumentException ignored) {}
		}
		this.entityData.set(ARROW_MODE, input.getIntOr("ArrowMode", 0));
		this.entityData.set(RAW_DAMAGE, input.getFloatOr("RawDamage", 5.0F));
		this.entityData.set(PIERCE_ON_HIT, input.getBooleanOr("PierceOnHit", false));
		try { this.summonerUuid = UUID.fromString(input.getStringOr("SummonerUuid", "")); }
		catch (IllegalArgumentException ignored) { this.summonerUuid = null; }
		this.bindingGeneration = input.getLongOr("BindingGeneration", 0L);
        this.launchLevel = Math.max(1, input.getIntOr("LaunchLevel", 1));
        try { this.controllerUuid = UUID.fromString(input.getStringOr("ControllerUuid", "")); } catch (IllegalArgumentException ignored) { this.controllerUuid = null; }
        try { this.casterUuid = UUID.fromString(input.getStringOr("CasterUuid", "")); } catch (IllegalArgumentException ignored) { this.casterUuid = null; }
        this.launchAssistMode = input.getIntOr("LaunchAssistMode", 1);
		this.pickup = Pickup.DISALLOWED;
	}
}
