package com.yuriscat.echowarrior.compat.entity;

import com.mojang.serialization.Dynamic;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.util.GeckoLibUtil;
import com.yuriscat.echowarrior.compat.EchoWarrior1201;
import com.yuriscat.echowarrior.compat.ModContent1201;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSystem1201;
import com.yuriscat.echowarrior.compat.entity.behavior.EchoActivityMovement1201;
import com.yuriscat.echowarrior.compat.entity.behavior.EchoAnimatableMeleeAttack1201;
import com.yuriscat.echowarrior.compat.entity.behavior.EchoFollowOwner1201;
import com.yuriscat.echowarrior.compat.entity.behavior.EchoSafeTeleport1201;
import com.yuriscat.echowarrior.compat.entity.behavior.EchoWaterSafety1201;
import com.yuriscat.echowarrior.compat.EchoHeroType1201;
import com.yuriscat.echowarrior.compat.item.EchoAccessorySystem1201;
import com.yuriscat.echowarrior.compat.item.EchoRelicState1201;
import com.yuriscat.echowarrior.compat.item.EchoTalentSystem1201;
import com.yuriscat.echowarrior.compat.item.SummonerFuel1201;
import com.yuriscat.echowarrior.compat.item.EchoSummonerItem1201;
import com.yuriscat.echowarrior.compat.progress.EchoExperienceSystem1201;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.tslat.smartbrainlib.api.SmartBrainOwner;
import net.tslat.smartbrainlib.api.core.BrainActivityGroup;
import net.tslat.smartbrainlib.api.core.SmartBrainProvider;
import net.tslat.smartbrainlib.api.core.behaviour.custom.move.MoveToWalkTarget;
import net.tslat.smartbrainlib.api.core.behaviour.custom.path.SetWalkTargetToAttackTarget;
import net.tslat.smartbrainlib.api.core.behaviour.custom.target.InvalidateAttackTarget;
import net.tslat.smartbrainlib.api.core.sensor.ExtendedSensor;
import net.tslat.smartbrainlib.api.core.sensor.vanilla.NearbyLivingEntitySensor;
import net.tslat.smartbrainlib.util.BrainUtils;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class GuandaoWarriorEchoEntity1201 extends PathfinderMob
		implements EchoWarriorEntity1201, SmartBrainOwner<GuandaoWarriorEchoEntity1201>, GeoEntity,
		GuandaoVisualBehavior1201.Host {
    private static final double COMBO_FLOAT_VERTICAL_SPEED = 0.22;
    private EchoRelicState1201.AssistMode assistMode = EchoRelicState1201.AssistMode.SAFE;
	public static final byte VISUAL_NORMAL = 0;
	public static final byte VISUAL_ALERT = 1;
	public static final byte VISUAL_STARTLED = 2;
	public static final byte VISUAL_HURT = 3;
	public static final byte VISUAL_CURIOUS = 4;
	public static final byte VISUAL_MUTUAL_GAZE = 5;
	public static final byte VISUAL_CAUGHT = 6;
	public static final byte VISUAL_LOCOMOTION = 7;

	public static final int SKILL_ARMOR_CLAD = 0;
	public static final int SKILL_GROWING_VALOR = 1;
	public static final int SKILL_CRESCENT_BLADE = 2;
	public static final int SKILL_COMBO = 3;
	public static final byte ANIMATION_ACTION_NONE = 0;
	public static final byte ANIMATION_ACTION_ATTACK = 1;
	public static final byte ANIMATION_ACTION_COMBO = 2;
	public static final byte ANIMATION_ACTION_HURT = 3;

	private static final EntityDataAccessor<Boolean> COMBO_ACTIVE = SynchedEntityData.defineId(
			GuandaoWarriorEchoEntity1201.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> ANIMATION_DEBUG_ENABLED = SynchedEntityData.defineId(
			GuandaoWarriorEchoEntity1201.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Byte> ANIMATION_ACTION = SynchedEntityData.defineId(
			GuandaoWarriorEchoEntity1201.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Long> ANIMATION_ACTION_STARTED_AT = SynchedEntityData.defineId(
			GuandaoWarriorEchoEntity1201.class, EntityDataSerializers.LONG);
	private static final EntityDataAccessor<Long> ANIMATION_ACTION_ENDS_AT = SynchedEntityData.defineId(
			GuandaoWarriorEchoEntity1201.class, EntityDataSerializers.LONG);
	private static final EntityDataAccessor<Byte> VALOR_STACKS = SynchedEntityData.defineId(
			GuandaoWarriorEchoEntity1201.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Float> ATTENTION_X = SynchedEntityData.defineId(
			GuandaoWarriorEchoEntity1201.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> ATTENTION_Y = SynchedEntityData.defineId(
			GuandaoWarriorEchoEntity1201.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> ATTENTION_Z = SynchedEntityData.defineId(
			GuandaoWarriorEchoEntity1201.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> EYE_ATTENTION_X = SynchedEntityData.defineId(
			GuandaoWarriorEchoEntity1201.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> EYE_ATTENTION_Y = SynchedEntityData.defineId(
			GuandaoWarriorEchoEntity1201.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> EYE_ATTENTION_Z = SynchedEntityData.defineId(
			GuandaoWarriorEchoEntity1201.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Byte> VISUAL_REACTION = SynchedEntityData.defineId(
			GuandaoWarriorEchoEntity1201.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Long> VISUAL_REACTION_UNTIL = SynchedEntityData.defineId(
			GuandaoWarriorEchoEntity1201.class, EntityDataSerializers.LONG);
	private static final EntityDataAccessor<Long> BLINK_START = SynchedEntityData.defineId(
			GuandaoWarriorEchoEntity1201.class, EntityDataSerializers.LONG);
	private static final EntityDataAccessor<Byte> BLINK_COUNT = SynchedEntityData.defineId(
			GuandaoWarriorEchoEntity1201.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Byte> CURIOUS_TILT = SynchedEntityData.defineId(
			GuandaoWarriorEchoEntity1201.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Integer> VISUAL_SEQUENCE = SynchedEntityData.defineId(
			GuandaoWarriorEchoEntity1201.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Long> ATTENTION_STARTED_AT = SynchedEntityData.defineId(
			GuandaoWarriorEchoEntity1201.class, EntityDataSerializers.LONG);
	private static final EntityDataAccessor<Long> CAUGHT_REACTION_START = SynchedEntityData.defineId(
			GuandaoWarriorEchoEntity1201.class, EntityDataSerializers.LONG);

	private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.guandao_warrior.idle");
	private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.guandao_warrior.walk");
	// Both committed attacks hold their authored neutral final keyframe until the
	// server explicitly releases the trigger. Letting a PLAY_ONCE trigger expire
	// naturally can expose GeckoLib's cached previous pose for one rendered frame.
	private static final RawAnimation ATTACK = RawAnimation.begin().thenPlayAndHold("animation.guandao_warrior.attack");
	private static final RawAnimation COMBO = RawAnimation.begin().thenPlayAndHold("animation.guandao_warrior.combo");
	private static final RawAnimation HURT = RawAnimation.begin().thenPlay("animation.guandao_warrior.hurt");
	private static final String ACTION_CONTROLLER = "action";
	private static final String ATTACK_TRIGGER = "attack";
	private static final String COMBO_TRIGGER = "combo";
	private static final String HURT_TRIGGER = "hurt";

	private static final int ATTACK_ANIMATION_TICKS = 35;
	private static final float NORMAL_ATTACK_ALIGNMENT_DEGREES = 25.0F;
	private static final float NORMAL_ATTACK_TURN_DEGREES_PER_TICK = 30.0F;
	private static final int COMBO_ANIMATION_TICKS = 101;
	private static final int HURT_ANIMATION_TICKS = 10;
	private static final int VALOR_DURATION_TICKS = 160;
	private static final int MAX_VALOR_STACKS = 5;
	private static final double VALOR_DAMAGE_PER_STACK = 0.06;
	private static final double NORMAL_RADIUS = 3.25;
	private static final double NORMAL_ANGLE = 220.0;
	private static final int[] COMBO_HIT_TICKS = {23, 43, 58, 77};
	private static final double[] COMBO_DAMAGE = {0.70, 1.00, 0.70, 1.80};
	private static final double[] COMBO_RADIUS = {3.0, 3.5, 3.2, 4.0};
	private static final double[] COMBO_ANGLE = {150.0, 190.0, 120.0, 220.0};
	private static final double[] COMBO_FORWARD_OFFSET = {0.40, 0.50, 0.75, 0.50};
	private static final double[] COMBO_YAW_OFFSET = {0.0, 0.0, -10.0, 0.0};
	private static final float[] COMBO_SWEEP_VOLUME = {0.46F, 0.56F, 0.66F};
	private static final float[] COMBO_SWEEP_PITCH = {1.08F, 0.98F, 0.86F};
	private static final int COMBO_OPENING_CORRECTION_START_TICK = 6;
	private static final int COMBO_OPENING_CORRECTION_END_TICK = 21;
	private static final double COMBO_OPENING_CORRECTION_MAX = 0.75;
	private static final double COMBO_OPENING_CORRECTION_STEP = 0.075;
	private static final double COMBO_OPENING_REACH_MARGIN = 0.15;
	private static final ResourceLocation COMBO_STEP_ID = EchoWarrior1201.id("guandao_combo_step_height");
	private static final AttributeModifier COMBO_STEP = com.yuriscat.echowarrior.compat.LegacyAttributes1201.create(
			COMBO_STEP_ID, 0.45, AttributeModifier.Operation.ADDITION);

	private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
	private final GuandaoVisualBehavior1201<GuandaoWarriorEchoEntity1201> visualBehavior = new GuandaoVisualBehavior1201<>(this);
	private final EchoTargetVisibilityMemory1201 targetVisibility = new EchoTargetVisibilityMemory1201();
	private final EchoCreeperTargeting1201 creeperTargeting = new EchoCreeperTargeting1201();
	private final Set<UUID> comboPhaseHits = new HashSet<>();
	private final Set<UUID> deflectedProjectiles = new HashSet<>();
	private UUID ownerUuid;
	private UUID summonerUuid;
	private long bindingGeneration;
	private EchoRelicState1201.ActivityMode activityMode = EchoRelicState1201.ActivityMode.FOLLOW;
	private EchoRelicState1201.AlertMode alertMode = EchoRelicState1201.AlertMode.DEFENSIVE;
	private int enabledSkills = EchoHeroType1201.GUANDAO_WARRIOR.allSkillsEnabledMask();
	private Vec3 activityAnchor = Vec3.ZERO;
	private long lastNaturalHealAt;
	private long attackAnimationUntil;
	private int normalAttackSkillSnapshot = EchoHeroType1201.GUANDAO_WARRIOR.allSkillsEnabledMask();
	private long hurtAnimationUntil;
	private UUID normalAttackTargetUuid;
	private float normalAttackYaw;
	private UUID pendingRetaliationTargetUuid;
	private long lastMeleeAlignmentLogAt = Long.MIN_VALUE;
	private long valorExpiresAt;
	private long comboStartedAt;
	private int comboPhase = -1;
	private boolean comboPhaseAwardedValor;
	private double comboPhaseValorMultiplier = 1.0;
	private float comboYaw;
	private LivingEntity comboOpeningTarget;
	private double comboOpeningCorrectionUsed;
	private boolean comboOpeningCorrectionBlockedLogged;
	private boolean projectileKnockbackContext;
	private int lastProjectileDamageTick = Integer.MIN_VALUE;
	private int movementAnimationLastMovingTick = Integer.MIN_VALUE;
	private int movementActionReleaseUntil = Integer.MIN_VALUE;
	private boolean movementAnimationActive;

	public GuandaoWarriorEchoEntity1201(EntityType<? extends GuandaoWarriorEchoEntity1201> type, Level level) {
		super(type, level);
		this.setPersistenceRequired();
	}

    @Override
    protected float getStandingEyeHeight(net.minecraft.world.entity.Pose pose, net.minecraft.world.entity.EntityDimensions size) {
        return 1.85F;
    }

    public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, EchoHeroType1201.GUANDAO_WARRIOR.baseMaximumHealth())
				.add(Attributes.ARMOR, EchoHeroType1201.GUANDAO_WARRIOR.baseArmor())
				.add(Attributes.ATTACK_DAMAGE, EchoHeroType1201.GUANDAO_WARRIOR.baseAttackDamage())
				.add(Attributes.MOVEMENT_SPEED, EchoHeroType1201.GUANDAO_WARRIOR.baseMovementSpeed())
				.add(Attributes.FOLLOW_RANGE, 32.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, EchoHeroType1201.GUANDAO_WARRIOR.baseKnockbackResistance());
	}

	@Override
	protected void defineSynchedData() {
		super.defineSynchedData();
		this.entityData.define(COMBO_ACTIVE, false);
		this.entityData.define(ANIMATION_DEBUG_ENABLED, false);
		this.entityData.define(ANIMATION_ACTION, ANIMATION_ACTION_NONE);
		this.entityData.define(ANIMATION_ACTION_STARTED_AT, 0L);
		this.entityData.define(ANIMATION_ACTION_ENDS_AT, 0L);
		this.entityData.define(VALOR_STACKS, (byte)0);
		this.entityData.define(ATTENTION_X, 0.0F);
		this.entityData.define(ATTENTION_Y, 0.0F);
		this.entityData.define(ATTENTION_Z, 0.0F);
		this.entityData.define(EYE_ATTENTION_X, 0.0F);
		this.entityData.define(EYE_ATTENTION_Y, 0.0F);
		this.entityData.define(EYE_ATTENTION_Z, 0.0F);
		this.entityData.define(VISUAL_REACTION, VISUAL_NORMAL);
		this.entityData.define(VISUAL_REACTION_UNTIL, 0L);
		this.entityData.define(BLINK_START, -100L);
		this.entityData.define(BLINK_COUNT, (byte)0);
		this.entityData.define(CURIOUS_TILT, (byte)0);
		this.entityData.define(VISUAL_SEQUENCE, 0);
		this.entityData.define(ATTENTION_STARTED_AT, 0L);
		this.entityData.define(CAUGHT_REACTION_START, -100L);
	}

	@Override
	protected void registerGoals() {
		this.goalSelector.addGoal(0, new FloatGoal(this));
	}

	@Override
	protected Brain.Provider<?> brainProvider() {
		return new SmartBrainProvider<>(this);
	}

	@Override
	protected Brain<?> makeBrain(Dynamic<?> dynamic) {
		return this.brainProvider().makeBrain(dynamic);
	}

	@Override
	protected void customServerAiStep() {
		tickBrain(this);
	}

	@Override
	public List<? extends ExtendedSensor<? extends GuandaoWarriorEchoEntity1201>> getSensors() {
		return List.of(new NearbyLivingEntitySensor<>());
	}

	@Override
	public BrainActivityGroup<? extends GuandaoWarriorEchoEntity1201> getCoreTasks() {
		return BrainActivityGroup.coreTasks(new MoveToWalkTarget<>());
	}

	@Override
	public BrainActivityGroup<? extends GuandaoWarriorEchoEntity1201> getIdleTasks() {
		return BrainActivityGroup.idleTasks(new EchoFollowOwner1201<GuandaoWarriorEchoEntity1201>());
	}

	@Override
	public BrainActivityGroup<? extends GuandaoWarriorEchoEntity1201> getFightTasks() {
		return BrainActivityGroup.fightTasks(
				new InvalidateAttackTarget<GuandaoWarriorEchoEntity1201>(),
				new SetWalkTargetToAttackTarget<GuandaoWarriorEchoEntity1201>().speedMod(1.0F)
						.closeEnoughDist((entity, target) -> 2),
				new EchoAnimatableMeleeAttack1201<GuandaoWarriorEchoEntity1201>(9)
						.canAttack((entity, target) -> entity.canPerformMeleeHit(target))
						.attackInterval(GuandaoWarriorEchoEntity1201::meleeAttackInterval)
						.whenStarting(GuandaoWarriorEchoEntity1201::startMeleeAttackAnimation)
		);
	}

	private void startMeleeAttackAnimation() {
		if (this.isDeadOrDying()) return;
		long now = this.level().getGameTime();
		LivingEntity target = this.getTarget();
		if (target == null || !target.isAlive()) return;
		float desiredYaw = yawToward(this.getX(), this.getZ(), target.getX(), target.getZ());
		float alignmentBeforeLock = Mth.wrapDegrees(desiredYaw - this.yBodyRot);
		this.normalAttackTargetUuid = target.getUUID();
		this.normalAttackSkillSnapshot = this.enabledSkills;
		this.normalAttackYaw = desiredYaw;
		lockNormalAttackFacing();
		byte previousAction = getAnimationActionStateForDiagnostics();
		this.stopTriggeredAnimation(ACTION_CONTROLLER, HURT_TRIGGER);
		this.hurtAnimationUntil = 0L;
		this.attackAnimationUntil = now + ATTACK_ANIMATION_TICKS;
		setAnimationAction(ANIMATION_ACTION_ATTACK, now, this.attackAnimationUntil);
		this.triggerAnim(ACTION_CONTROLLER, ATTACK_TRIGGER);
		logAnimationEvent("start", ANIMATION_ACTION_ATTACK, previousAction, target,
				"budget=" + ATTACK_ANIMATION_TICKS + " attackYaw=" + this.normalAttackYaw
						+ " alignmentBeforeLock=" + alignmentBeforeLock);
	}

	private boolean canPerformMeleeHit(LivingEntity target) {
		if (isComboActive() || !target.isAlive() || !this.canAttack(target) || !this.hasLineOfSight(target)) return false;
		if (getAnimationActionStateForDiagnostics() == ANIMATION_ACTION_HURT
				&& this.level().getGameTime() < this.hurtAnimationUntil) return false;
		double reach = NORMAL_RADIUS + target.getBbWidth() * 0.5;
		if (horizontalDistanceSqr(this.position(), target.position()) > reach * reach) return false;
		long now = this.level().getGameTime();
		if (this.normalAttackTargetUuid != null && now < this.attackAnimationUntil) {
			return this.normalAttackTargetUuid.equals(target.getUUID());
		}
		float desiredYaw = yawToward(this.getX(), this.getZ(), target.getX(), target.getZ());
		float difference = Math.abs(Mth.wrapDegrees(desiredYaw - this.yBodyRot));
		if (difference <= NORMAL_ATTACK_ALIGNMENT_DEGREES) return true;
		if (isAnimationDebugEnabled() && now - this.lastMeleeAlignmentLogAt >= 5L) {
			this.lastMeleeAlignmentLogAt = now;
			logAnimationEvent("attack_wait_alignment", ANIMATION_ACTION_NONE,
					getAnimationActionStateForDiagnostics(), target,
					"desiredYaw=" + desiredYaw + " yawDifference=" + difference
							+ " threshold=" + NORMAL_ATTACK_ALIGNMENT_DEGREES);
		}
		return false;
	}

	@Override
	public void aiStep() {
		if (this.level() instanceof ServerLevel bindingLevel
				&& !EchoBindingSystem1201.validateAndSnapshot(this, bindingLevel)) {
			this.discard();
			return;
		}
		super.aiStep();
		if (!(this.level() instanceof ServerLevel level)) return;
		this.setAirSupply(this.getMaxAirSupply());
		if (this.isDeadOrDying()) {
			cancelCommittedActions(level.getGameTime(), "dead_ai_step");
			return;
		}
		LivingEntity resolvedOwner = this.getOwner();
		boolean controllerAvailable = resolvedOwner instanceof Player player && player.isAlive()
				&& !player.isSpectator() && player.level() == this.level();
		LivingEntity owner = controllerAvailable ? resolvedOwner : this;
		if (!controllerAvailable && this.activityMode == EchoRelicState1201.ActivityMode.FOLLOW) {
			this.getNavigation().stop();
		}

		long now = level.getGameTime();
		finishMeleeAttackPresentation(now);
		finishHurtPresentation(now);
		promotePendingRetaliation(level, now);
		if (getValorStacks() > 0 && now >= this.valorExpiresAt) {
			setValorStacks(0);
		}
		ItemStack relic = currentRelic();
		if (!relic.isEmpty()) {
			if (isComboActive()) tickCombo(level);
			else tryStartCombo(level, relic);
			if (this.tickCount % 20 == 0) {
				applyRelicState(relic, false);
				tickNaturalHealing(level, relic);
			}
		} else if (isComboActive()) {
			finishCombo();
		}
		tickNormalAttackPreparation(now);

		if (this.tickCount % 5 == 0 && !isComboActive()) {
			LivingEntity target = selectProtectiveTarget(owner);
			applySelectedCombatTarget(target);
			enforceActivityBoundary(owner);
		}
		if (this.tickCount % 20 == 0 && this.getTarget() != null) {
			EchoExperienceSystem1201.markParticipation(this, this.getTarget());
		}
		EchoActivityMovement1201.tick(level, this, this.activityMode, this.activityAnchor,
				this.getTarget() != null || isComboActive() || now < this.attackAnimationUntil
						|| this.visualBehavior.ownsMovement());
		if (controllerAvailable) this.visualBehavior.tick(level, owner);
		EchoWaterSafety1201.tick(level, this, owner,
				controllerAvailable && this.activityMode == EchoRelicState1201.ActivityMode.FOLLOW && !isComboActive());
	}

	@Override
	public void tick() {
		super.tick();
		if (!this.level().isClientSide()) {
			if (this.normalAttackTargetUuid != null && this.level().getGameTime() < this.attackAnimationUntil) {
				lockNormalAttackFacing();
			}
			// Body-facing is applied after the normal mob tick so vanilla rotation
			// control cannot overwrite mutual-gaze or presentation-owned turns.
			this.visualBehavior.tickBodyFacing(this.level().getGameTime());
		}
	}

	private void tryStartCombo(ServerLevel level, ItemStack relic) {
		if (this.isDeadOrDying()) return;
		if (!EchoRelicState1201.skillEnabled(relic, SKILL_COMBO)) return;
		long now = level.getGameTime();
		if (now < EchoRelicState1201.guandaoComboCooldownEnd(relic)) return;
		LivingEntity target = this.getTarget();
		if (target == null || !target.isAlive() || !this.canAttack(target) || !this.hasLineOfSight(target)) return;
		float desiredYaw = yawToward(this.getX(), this.getZ(), target.getX(), target.getZ());
		if (horizontalDistanceSqr(this.position(), target.position()) > 4.5 * 4.5
				|| !hasSafeForwardSupport(level, 0.7, desiredYaw)) return;

		AABB triggerArea = this.getBoundingBox().inflate(4.5, 2.5, 4.5);
		long enemies = level.getEntitiesOfClass(LivingEntity.class, triggerArea,
				candidate -> isValidCombatEnemy(candidate) && this.hasLineOfSight(candidate)).stream().limit(2).count();
		double normalDamage = this.getAttributeValue(Attributes.ATTACK_DAMAGE) * valorDamageMultiplier();
		if (enemies < 2 && target.getHealth() <= normalDamage * 2.0) return;

		EchoRelicState1201.setGuandaoComboCooldownEnd(relic, now + EchoRelicState1201.GUANDAO_COMBO_COOLDOWN_TICKS);
		persistCurrentRelic(relic);
		this.comboStartedAt = now;
		this.comboYaw = desiredYaw;
		this.comboOpeningTarget = target;
		this.comboOpeningCorrectionUsed = 0.0;
		this.comboOpeningCorrectionBlockedLogged = false;
		this.comboPhase = -1;
		this.comboPhaseHits.clear();
		this.deflectedProjectiles.clear();
		this.entityData.set(COMBO_ACTIVE, true);
		this.attackAnimationUntil = 0L;
		clearNormalAttackLock();
		this.hurtAnimationUntil = 0L;
		byte previousAction = getAnimationActionStateForDiagnostics();
		this.stopTriggeredAnimation(ACTION_CONTROLLER, ATTACK_TRIGGER);
		this.stopTriggeredAnimation(ACTION_CONTROLLER, HURT_TRIGGER);
		setAnimationAction(ANIMATION_ACTION_COMBO, now, now + COMBO_ANIMATION_TICKS);
		setComboStepHeight(true);
		lockComboFacing();
		this.getNavigation().stop();
		BrainUtils.clearMemory(this, net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET);
		this.triggerAnim(ACTION_CONTROLLER, COMBO_TRIGGER);
		logAnimationEvent("start", ANIMATION_ACTION_COMBO, previousAction, target,
				"budget=" + COMBO_ANIMATION_TICKS + " triggerDistance=" + horizontalDistance(this, target));
	}

	private void tickCombo(ServerLevel level) {
		if (this.isDeadOrDying()) {
			cancelCommittedActions(level.getGameTime(), "dead_combo_tick");
			return;
		}
		int elapsed = (int)(level.getGameTime() - this.comboStartedAt);
		if (elapsed >= COMBO_ANIMATION_TICKS) {
			finishCombo();
			return;
		}
		this.getNavigation().stop();
		BrainUtils.clearMemory(this, net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET);
		this.setDeltaMovement(0.0, this.getDeltaMovement().y, 0.0);
		if (elapsed == 30 || elapsed == 48 || elapsed == 65) retargetBetweenComboStrikes();
		trackOpeningTarget(elapsed);
		lockComboFacing();
		moveComboForward(level, elapsed);
		moveComboOpeningCorrection(level, elapsed);

		int phase = comboPhaseForTick(elapsed);
		if (phase >= 0) {
			if (elapsed == COMBO_HIT_TICKS[phase]) playComboStrikeFeedback(level, phase);
			if (phase != this.comboPhase) {
				this.comboPhase = phase;
				this.comboPhaseHits.clear();
				this.comboPhaseAwardedValor = false;
				this.comboPhaseValorMultiplier = valorDamageMultiplier();
				logAnimationEvent("hit_window_start", ANIMATION_ACTION_COMBO,
						ANIMATION_ACTION_COMBO, phase == 0 ? this.comboOpeningTarget : this.getTarget(),
						"phase=" + (phase + 1) + " elapsed=" + elapsed
								+ " openingCorrection=" + this.comboOpeningCorrectionUsed);
			}
			int hits = performSectorAttack(
					level,
					COMBO_RADIUS[phase],
					COMBO_ANGLE[phase],
					COMBO_FORWARD_OFFSET[phase],
					this.comboYaw,
					COMBO_YAW_OFFSET[phase],
					COMBO_DAMAGE[phase] * this.comboPhaseValorMultiplier,
					this.comboPhaseHits,
					phase < 3
			);
			if (hits > 0 && !this.comboPhaseAwardedValor) {
				this.comboPhaseAwardedValor = true;
				addValorStack(level.getGameTime());
			}
			if (hits > 0) {
				logAnimationEvent("hit", ANIMATION_ACTION_COMBO, ANIMATION_ACTION_COMBO,
						phase == 0 ? this.comboOpeningTarget : this.getTarget(),
						"phase=" + (phase + 1) + " elapsed=" + elapsed + " newHits=" + hits
								+ " totalHits=" + this.comboPhaseHits.size());
			}
			if (elapsed == COMBO_HIT_TICKS[phase] + 1) {
				logAnimationEvent("hit_window_finish", ANIMATION_ACTION_COMBO,
						ANIMATION_ACTION_COMBO, phase == 0 ? this.comboOpeningTarget : this.getTarget(),
						"phase=" + (phase + 1) + " hits=" + this.comboPhaseHits.size());
				if (phase == 0) this.comboOpeningTarget = null;
			}
		}
		if (elapsed >= 38 && elapsed <= 47) deflectFrontProjectiles(level);
	}

	private void playComboStrikeFeedback(ServerLevel level, int phase) {
		if (phase < 3) {
			level.playSound(null, this.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP,
					SoundSource.PLAYERS, COMBO_SWEEP_VOLUME[phase], COMBO_SWEEP_PITCH[phase]);
			return;
		}

		level.playSound(null, this.blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG,
				SoundSource.PLAYERS, 0.58F, 0.68F);
		level.playSound(null, this.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP,
				SoundSource.PLAYERS, 1.12F, 0.78F);
		level.playSound(null, this.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT,
				SoundSource.PLAYERS, 0.72F, 0.86F);

		Vec3 impactCenter = this.position().add(facing(this.comboYaw).scale(2.0)).add(0.0, 0.85, 0.0);
		level.sendParticles(ParticleTypes.CLOUD,
				impactCenter.x, impactCenter.y, impactCenter.z, 12, 0.45, 0.20, 0.45, 0.025);
		for (int index = 0; index < 7; index++) {
			float arcYaw = this.comboYaw - 80.0F + index * (160.0F / 6.0F);
			Vec3 gust = this.position().add(facing(arcYaw).scale(2.35)).add(0.0, 0.8, 0.0);
			level.sendParticles(ParticleTypes.CLOUD,
					gust.x, gust.y, gust.z, 1, 0.08, 0.16, 0.08, 0.015);
		}
	}

	private int comboPhaseForTick(int elapsed) {
		for (int index = 0; index < COMBO_HIT_TICKS.length; index++) {
			if (Math.abs(elapsed - COMBO_HIT_TICKS[index]) <= 1) return index;
		}
		return -1;
	}

	private void moveComboForward(ServerLevel level, int elapsed) {
		double distance = 0.0;
		if (elapsed >= 16 && elapsed <= 23) distance = 0.075;
		else if (elapsed >= 36 && elapsed <= 43) distance = 0.10;
		else if (elapsed >= 51 && elapsed <= 58) distance = 0.075;
		else if (elapsed >= 68 && elapsed <= 77) distance = 0.10;
		if (distance <= 0.0 || !hasSafeForwardSupport(level, distance + 0.35)) return;
		Vec3 movement = facing(this.comboYaw).scale(distance);
		this.move(MoverType.SELF, movement);
	}

	private void trackOpeningTarget(int elapsed) {
		if (elapsed < COMBO_OPENING_CORRECTION_START_TICK || elapsed > COMBO_OPENING_CORRECTION_END_TICK) return;
		LivingEntity target = this.comboOpeningTarget;
		if (target == null || !target.isAlive() || !this.canAttack(target) || !this.hasLineOfSight(target)) return;
		float desired = yawToward(this.getX(), this.getZ(), target.getX(), target.getZ());
		this.comboYaw += Mth.clamp(Mth.wrapDegrees(desired - this.comboYaw), -12.0F, 12.0F);
	}

	private void moveComboOpeningCorrection(ServerLevel level, int elapsed) {
		if (elapsed < COMBO_OPENING_CORRECTION_START_TICK || elapsed > COMBO_OPENING_CORRECTION_END_TICK
				|| this.comboOpeningCorrectionUsed >= COMBO_OPENING_CORRECTION_MAX) return;
		LivingEntity target = this.comboOpeningTarget;
		if (target == null || !target.isAlive() || !this.canAttack(target) || !this.hasLineOfSight(target)) return;

		double remainingAuthoredAdvance = Math.max(0, COMBO_HIT_TICKS[0] - Math.max(15, elapsed)) * 0.075;
		double reliableCenterReach = COMBO_FORWARD_OFFSET[0] + COMBO_RADIUS[0]
				+ target.getBbWidth() * 0.5 + remainingAuthoredAdvance - COMBO_OPENING_REACH_MARGIN;
		double shortfall = Math.sqrt(horizontalDistanceSqr(this.position(), target.position())) - reliableCenterReach;
		if (shortfall <= 0.0) return;

		double requested = Math.min(COMBO_OPENING_CORRECTION_STEP,
				Math.min(shortfall, COMBO_OPENING_CORRECTION_MAX - this.comboOpeningCorrectionUsed));
		if (!hasSafeForwardSupport(level, requested + 0.35)) {
			logOpeningCorrectionBlocked("unsafe_support", elapsed, target);
			return;
		}
		Vec3 before = this.position();
		this.move(MoverType.SELF, facing(this.comboYaw).scale(requested));
		double moved = Math.sqrt(horizontalDistanceSqr(before, this.position()));
		this.comboOpeningCorrectionUsed += moved;
		if (moved + 1.0E-4 < requested) logOpeningCorrectionBlocked("collision", elapsed, target);
	}

	private void logOpeningCorrectionBlocked(String reason, int elapsed, LivingEntity target) {
		if (this.comboOpeningCorrectionBlockedLogged) return;
		this.comboOpeningCorrectionBlockedLogged = true;
		logAnimationEvent("opening_correction_blocked", ANIMATION_ACTION_COMBO,
				ANIMATION_ACTION_COMBO, target,
				"reason=" + reason + " elapsed=" + elapsed + " used=" + this.comboOpeningCorrectionUsed);
	}

	private boolean hasSafeForwardSupport(ServerLevel level, double distance) {
		return hasSafeForwardSupport(level, distance, this.comboYaw);
	}

	private boolean hasSafeForwardSupport(ServerLevel level, double distance, float yaw) {
		Vec3 ahead = this.position().add(facing(yaw).scale(distance));
		HitResult floor = level.clip(new ClipContext(
				new Vec3(ahead.x, this.getY() + 1.10, ahead.z),
				new Vec3(ahead.x, this.getY() - 1.15, ahead.z),
				ClipContext.Block.COLLIDER,
				ClipContext.Fluid.NONE,
				this
		));
		return floor.getType() != HitResult.Type.MISS;
	}

	private void retargetBetweenComboStrikes() {
		long now = this.level().getGameTime();
		LivingEntity best = this.level().getEntitiesOfClass(
				LivingEntity.class,
				this.getBoundingBox().inflate(5.5, 2.75, 5.5),
				candidate -> isValidCombatEnemy(candidate)
						&& this.creeperTargeting.canTarget(this, candidate, now, false)
						&& this.hasLineOfSight(candidate)
		).stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
		if (best == null) return;
		BrainUtils.setTargetOfEntity(this, best);
		float desired = yawToward(this.getX(), this.getZ(), best.getX(), best.getZ());
		this.comboYaw += Mth.clamp(Mth.wrapDegrees(desired - this.comboYaw), -40.0F, 40.0F);
	}

	private void lockComboFacing() {
		this.setYRot(this.comboYaw);
		this.setYBodyRot(this.comboYaw);
		this.setYHeadRot(this.comboYaw);
	}

	private void finishCombo() {
		if (!isComboActive()) {
			setComboStepHeight(false);
			return;
		}
		byte previousAction = getAnimationActionStateForDiagnostics();
		logAnimationEvent("finish", ANIMATION_ACTION_COMBO, previousAction, this.getTarget(),
				"elapsed=" + Math.max(0L, this.level().getGameTime() - this.comboStartedAt)
						+ " openingCorrection=" + this.comboOpeningCorrectionUsed);
		this.stopTriggeredAnimation(ACTION_CONTROLLER, COMBO_TRIGGER);
		this.entityData.set(COMBO_ACTIVE, false);
		setAnimationAction(ANIMATION_ACTION_NONE, this.level().getGameTime(), 0L);
		this.comboPhase = -1;
		this.comboPhaseHits.clear();
		this.deflectedProjectiles.clear();
		this.comboOpeningTarget = null;
		this.comboOpeningCorrectionUsed = 0.0;
		setComboStepHeight(false);
	}

	private void cancelCommittedActions(long now, String reason) {
		byte previousAction = getAnimationActionStateForDiagnostics();
		boolean hadCommittedAction = isComboActive() || this.attackAnimationUntil > 0L
				|| this.hurtAnimationUntil > 0L || previousAction != ANIMATION_ACTION_NONE;
		if (!hadCommittedAction) {
			setComboStepHeight(false);
			return;
		}
		this.stopTriggeredAnimation(ACTION_CONTROLLER, ATTACK_TRIGGER);
		this.stopTriggeredAnimation(ACTION_CONTROLLER, COMBO_TRIGGER);
		this.stopTriggeredAnimation(ACTION_CONTROLLER, HURT_TRIGGER);
		this.entityData.set(COMBO_ACTIVE, false);
		setAnimationAction(ANIMATION_ACTION_NONE, now, 0L);
		this.attackAnimationUntil = 0L;
		this.hurtAnimationUntil = 0L;
		clearNormalAttackLock();
		this.pendingRetaliationTargetUuid = null;
		this.comboPhase = -1;
		this.comboPhaseHits.clear();
		discardDeflectedProjectiles();
		this.comboOpeningTarget = null;
		this.comboOpeningCorrectionUsed = 0.0;
		this.comboOpeningCorrectionBlockedLogged = false;
		setComboStepHeight(false);
		this.getNavigation().stop();
		BrainUtils.clearMemory(this, net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET);
		logAnimationEvent("cancel", ANIMATION_ACTION_NONE, previousAction, this.getTarget(), "reason=" + reason);
	}

	private void finishMeleeAttackPresentation(long now) {
		if (this.attackAnimationUntil <= 0L || now < this.attackAnimationUntil) return;
		byte previousAction = getAnimationActionStateForDiagnostics();
		LivingEntity lockedTarget = this.level() instanceof ServerLevel level
				? resolveLivingEntity(level, this.normalAttackTargetUuid) : null;
		logAnimationEvent("finish", ANIMATION_ACTION_ATTACK, previousAction, lockedTarget,
				"controllerStopped=true attackYaw=" + this.normalAttackYaw);
		this.attackAnimationUntil = 0L;
		this.stopTriggeredAnimation(ACTION_CONTROLLER, ATTACK_TRIGGER);
		clearNormalAttackLock();
		if (previousAction == ANIMATION_ACTION_ATTACK) setAnimationAction(ANIMATION_ACTION_NONE, now, 0L);
	}

	private void tickNormalAttackPreparation(long now) {
		if (isComboActive() || now < this.attackAnimationUntil || this.isDeadOrDying()) return;
		LivingEntity target = this.getTarget();
		if (target == null || !target.isAlive() || !this.canAttack(target) || !this.hasLineOfSight(target)) return;
		double reach = NORMAL_RADIUS + target.getBbWidth() * 0.5;
		if (horizontalDistanceSqr(this.position(), target.position()) > reach * reach) return;
		turnNormalAttackBodyToward(target, NORMAL_ATTACK_TURN_DEGREES_PER_TICK);
	}

	private void turnNormalAttackBodyToward(LivingEntity target, float maximumDegrees) {
		float desiredYaw = yawToward(this.getX(), this.getZ(), target.getX(), target.getZ());
		float difference = Mth.wrapDegrees(desiredYaw - this.yBodyRot);
		float step = Mth.clamp(difference, -maximumDegrees, maximumDegrees);
		this.yBodyRot += step;
		this.setYRot(this.yBodyRot);
		this.setYHeadRot(this.yBodyRot);
		this.getLookControl().setLookAt(target, maximumDegrees, maximumDegrees);
	}

	private void lockNormalAttackFacing() {
		this.setYRot(this.normalAttackYaw);
		this.setYBodyRot(this.normalAttackYaw);
		this.setYHeadRot(this.normalAttackYaw);
	}

	private void clearNormalAttackLock() {
		this.normalAttackTargetUuid = null;
	}

	private void queuePendingRetaliation(LivingEntity attacker, long now) {
		this.pendingRetaliationTargetUuid = attacker.getUUID();
		logAnimationEvent("retaliation_queued", getAnimationActionStateForDiagnostics(),
				getAnimationActionStateForDiagnostics(), attacker,
				"attackEndsAt=" + this.attackAnimationUntil + " comboActive=" + isComboActive());
	}

	private void promotePendingRetaliation(ServerLevel level, long now) {
		if (this.pendingRetaliationTargetUuid == null || isComboActive() || now < this.attackAnimationUntil) return;
		LivingEntity target = resolveLivingEntity(level, this.pendingRetaliationTargetUuid);
		this.pendingRetaliationTargetUuid = null;
		if (!canProtectAgainst(target)) return;
		BrainUtils.setTargetOfEntity(this, target);
		this.getNavigation().stop();
		BrainUtils.clearMemory(this, net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET);
		logAnimationEvent("retaliation_promoted", ANIMATION_ACTION_NONE,
				getAnimationActionStateForDiagnostics(), target,
				"yawDifference=" + Math.abs(Mth.wrapDegrees(
						yawToward(this.getX(), this.getZ(), target.getX(), target.getZ()) - this.yBodyRot)));
	}

	private static LivingEntity resolveLivingEntity(ServerLevel level, UUID uuid) {
		if (uuid == null) return null;
		Entity entity = level.getEntity(uuid);
		return entity instanceof LivingEntity living ? living : null;
	}

	private void finishHurtPresentation(long now) {
		if (this.hurtAnimationUntil <= 0L || now < this.hurtAnimationUntil) return;
		this.hurtAnimationUntil = 0L;
		this.stopTriggeredAnimation(ACTION_CONTROLLER, HURT_TRIGGER);
		if (getAnimationActionStateForDiagnostics() == ANIMATION_ACTION_HURT) {
			logAnimationEvent("finish", ANIMATION_ACTION_HURT, ANIMATION_ACTION_HURT, this.getTarget(),
					"controllerStopped=true");
			setAnimationAction(ANIMATION_ACTION_NONE, now, 0L);
		}
	}

	private float stepHeightBeforeCombo = Float.NaN;

	private void setComboStepHeight(boolean active) {
		if (active && Float.isNaN(this.stepHeightBeforeCombo)) {
			this.stepHeightBeforeCombo = this.maxUpStep();
			this.setMaxUpStep(this.stepHeightBeforeCombo + 0.45F);
		} else if (!active && !Float.isNaN(this.stepHeightBeforeCombo)) {
			this.setMaxUpStep(this.stepHeightBeforeCombo);
			this.stepHeightBeforeCombo = Float.NaN;
		}
	}

	private void deflectFrontProjectiles(ServerLevel level) {
		Vec3 facing = facing(this.comboYaw);
		boolean deflected = false;
		for (Projectile projectile : level.getEntitiesOfClass(Projectile.class, this.getBoundingBox().inflate(3.5, 2.5, 3.5))) {
			if (!projectile.isAlive() || this.deflectedProjectiles.contains(projectile.getUUID())) continue;
			Entity projectileOwner = projectile.getOwner();
			if (!(projectileOwner instanceof LivingEntity livingOwner) || !this.canAttack(livingOwner)) continue;
			Vec3 towardProjectile = projectile.position().subtract(this.position()).multiply(1.0, 0.0, 1.0);
			if (towardProjectile.lengthSqr() > 3.5 * 3.5 || towardProjectile.lengthSqr() < 1.0E-5) continue;
			Vec3 direction = towardProjectile.normalize();
			if (facing.dot(direction) < 0.0 || towardProjectile.dot(projectile.getDeltaMovement()) >= -0.01) continue;

			double speed = projectile.getDeltaMovement().length();
			if (speed < 0.01) continue;
			double side = facing.x * direction.z - facing.z * direction.x >= 0.0 ? 1.0 : -1.0;
			Vec3 perpendicular = new Vec3(-facing.z, 0.0, facing.x);
			Vec3 redirected = facing.scale(0.7).add(perpendicular.scale(side * 0.8)).add(0.0, 0.18, 0.0).normalize();
			projectile.setDeltaMovement(redirected.scale(speed));
			this.deflectedProjectiles.add(projectile.getUUID());
			level.sendParticles(ParticleTypes.CRIT, projectile.getX(), projectile.getY(), projectile.getZ(),
					5, 0.12, 0.12, 0.12, 0.12);
			deflected = true;
		}
		if (deflected) {
			level.playSound(null, this.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.25F, 1.75F);
		}
	}

	@Override
	public boolean doHurtTarget(Entity ignoredPrimaryTarget) {
		if (!(this.level() instanceof ServerLevel level)) return false;
		if (this.isDeadOrDying() || isComboActive()) return false;
		if ((this.normalAttackSkillSnapshot & 1 << SKILL_CRESCENT_BLADE) == 0) {
			return performBasicNormalAttack(level, ignoredPrimaryTarget);
		}
		Set<UUID> hits = new HashSet<>();
		float attackYaw = this.normalAttackTargetUuid == null ? this.getYRot() : this.normalAttackYaw;
		int hitCount = performSectorAttack(level, NORMAL_RADIUS, NORMAL_ANGLE, 0.45, attackYaw, 0.0,
				valorDamageMultiplier(), hits, false);
		logAnimationEvent("hit", ANIMATION_ACTION_ATTACK, getAnimationActionStateForDiagnostics(),
				ignoredPrimaryTarget instanceof LivingEntity living ? living : this.getTarget(),
				"hits=" + hitCount + " targetCount=" + hits.size() + " attackYaw=" + attackYaw
						+ " bodyYaw=" + this.yBodyRot + " lockedTarget=" + this.normalAttackTargetUuid);
		if (hitCount <= 0) return false;
		addValorStack(level.getGameTime());
		level.playSound(null, this.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP,
				SoundSource.PLAYERS, 0.55F, 0.9F);
		return true;
	}

	private boolean performBasicNormalAttack(ServerLevel level, Entity primaryTarget) {
		if (!(primaryTarget instanceof LivingEntity target) || !isValidCombatEnemy(target)
				|| !this.hasLineOfSight(target)) return false;
		double reach = NORMAL_RADIUS + target.getBbWidth() * 0.5;
		if (horizontalDistanceSqr(this.position(), target.position()) > reach * reach) return false;
		float damage = (float)(this.getAttributeValue(Attributes.ATTACK_DAMAGE) * valorDamageMultiplier());
		if (!target.hurt(level.damageSources().mobAttack(this), damage)) return false;
		EchoExperienceSystem1201.markParticipation(this, target);
		addValorStack(level.getGameTime());
		level.playSound(null, this.blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG,
				SoundSource.PLAYERS, 0.48F, 0.95F);
		return true;
	}

	private int performSectorAttack(
			ServerLevel level,
			double radius,
			double angle,
			double forwardOffset,
			float baseYaw,
			double yawOffset,
			double damageMultiplier,
			Set<UUID> alreadyHit,
			boolean launch
	) {
		if (this.isDeadOrDying()) return 0;
		Vec3 attackFacing = facing(baseYaw + (float)yawOffset);
		Vec3 origin = this.position().add(attackFacing.scale(forwardOffset));
		double cosine = Math.cos(Math.toRadians(angle * 0.5));
		float damage = (float)(this.getAttributeValue(Attributes.ATTACK_DAMAGE) * damageMultiplier);
		int hits = 0;
		AABB area = new AABB(origin.x - radius, this.getY() - 0.75, origin.z - radius,
				origin.x + radius, this.getY() + 2.75, origin.z + radius);
		for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area, this::isValidCombatEnemy)) {
			if (this.isDeadOrDying()) break;
			if (alreadyHit.contains(target.getUUID()) || !this.hasLineOfSight(target)) continue;
			Vec3 toward = target.getBoundingBox().getCenter().subtract(origin).multiply(1.0, 0.0, 1.0);
			double permittedRadius = radius + target.getBbWidth() * 0.5;
			if (toward.lengthSqr() > permittedRadius * permittedRadius) continue;
			if (toward.lengthSqr() > 1.0E-5 && attackFacing.dot(toward.normalize()) < cosine) continue;
			Vec3 movementBeforeHit = target.getDeltaMovement();
			if (!target.hurt(level.damageSources().mobAttack(this), damage)) continue;
			alreadyHit.add(target.getUUID());
			hits++;
			EchoExperienceSystem1201.markParticipation(this, target);
			if (launch) {
                launchTarget(target, origin, movementBeforeHit);
                EchoCombatState1201.of(target).restrictReach(level.getGameTime());
            }
			level.sendParticles(ParticleTypes.SWEEP_ATTACK,
					target.getX(), target.getY() + target.getBbHeight() * 0.55, target.getZ(),
					1, 0.0, 0.0, 0.0, 0.0);
		}
		return hits;
	}

	private void launchTarget(LivingEntity target, Vec3 origin, Vec3 movementBeforeHit) {
		double resistance = net.minecraft.util.Mth.clamp(target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0.0, 1.0);
		double strength = 1.0 - resistance;
		if (strength <= 0.0) {
			target.setDeltaMovement(movementBeforeHit);
			return;
		}
        double upward = Math.max(movementBeforeHit.y, COMBO_FLOAT_VERTICAL_SPEED * strength);
        // Preserve natural horizontal motion, replacing only the hit's knockback.
        target.setDeltaMovement(movementBeforeHit.x, upward, movementBeforeHit.z);
	}

    @Override public double skillTooltipAttackDamage() {
        // Skill formulas use current attributes; Growing Valor is applied only when dealing damage.
        return this.getAttributeValue(Attributes.ATTACK_DAMAGE);
    }

	private void addValorStack(long now) {
		if (!skillEnabled(SKILL_GROWING_VALOR)) return;
		setValorStacks(Math.min(MAX_VALOR_STACKS, getValorStacks() + 1));
		this.valorExpiresAt = now + VALOR_DURATION_TICKS;
	}

	private void setValorStacks(int stacks) {
		this.entityData.set(VALOR_STACKS, (byte)net.minecraft.util.Mth.clamp(stacks, 0, MAX_VALOR_STACKS));
	}

	public int getValorStacks() {
		return this.entityData.get(VALOR_STACKS);
	}

	private double valorDamageMultiplier() {
		return skillEnabled(SKILL_GROWING_VALOR)
				? 1.0 + getValorStacks() * VALOR_DAMAGE_PER_STACK : 1.0;
	}

	public boolean isComboActive() {
		return this.entityData.get(COMBO_ACTIVE);
	}

	public boolean isAnimationDebugEnabled() { return this.entityData.get(ANIMATION_DEBUG_ENABLED); }
	public byte getAnimationActionStateForDiagnostics() { return this.entityData.get(ANIMATION_ACTION); }
	public long getAnimationActionStartedAtForDiagnostics() { return this.entityData.get(ANIMATION_ACTION_STARTED_AT); }
	public long getAnimationActionEndsAtForDiagnostics() { return this.entityData.get(ANIMATION_ACTION_ENDS_AT); }
	public boolean isMovementAnimationActiveForDiagnostics() { return this.movementAnimationActive; }

	public void setAnimationDebugEnabled(boolean enabled) {
		this.entityData.set(ANIMATION_DEBUG_ENABLED, enabled);
		EchoWarrior1201.LOGGER.info("[GuandaoAnimationDebug] warrior={} tick={} enabled={}",
				this.getId(), this.level().getGameTime(), enabled);
	}

	private void setAnimationAction(byte action, long startedAt, long endsAt) {
		this.entityData.set(ANIMATION_ACTION, action);
		this.entityData.set(ANIMATION_ACTION_STARTED_AT, startedAt);
		this.entityData.set(ANIMATION_ACTION_ENDS_AT, endsAt);
	}

	private void logAnimationEvent(String event, byte action, byte previousAction,
			LivingEntity target, String detail) {
		if (!isAnimationDebugEnabled()) return;
		EchoWarrior1201.LOGGER.info(
				"[GuandaoAnimationServer] warrior={} tick={} event={} action={} previousAction={} "
						+ "target={} alive={} distance={} yaw={} start={} end={} movementBase={} detail={}",
				this.getId(), this.level().getGameTime(), event, animationActionName(action),
				animationActionName(previousAction), target == null ? -1 : target.getId(),
				target != null && target.isAlive(), horizontalDistance(this, target), this.getYRot(),
				this.entityData.get(ANIMATION_ACTION_STARTED_AT), this.entityData.get(ANIMATION_ACTION_ENDS_AT),
				this.movementAnimationActive, detail);
	}

	private static String animationActionName(byte action) {
		return switch (action) {
			case ANIMATION_ACTION_ATTACK -> "attack";
			case ANIMATION_ACTION_COMBO -> "combo";
			case ANIMATION_ACTION_HURT -> "hurt";
			default -> "none";
		};
	}

	private static double horizontalDistance(Entity source, Entity target) {
		return target == null ? Double.NaN
				: Math.sqrt(horizontalDistanceSqr(source.position(), target.position()));
	}

	private LivingEntity selectProtectiveTarget(LivingEntity owner) {
		long now = this.level().getGameTime();
		this.creeperTargeting.validate(this, now, this::canProtectAgainst);
		LivingEntity ownAttacker = EchoCombatState1201.lastHostileAttacker(this);
		if (isRecentWithin(this, this.getLastHurtByMobTimestamp(), EchoTargetVisibilityMemory1201.GRACE_TICKS)
				&& canProtectAgainst(ownAttacker)) {
			this.creeperTargeting.authorizeReactive(this, ownAttacker, now);
			this.targetVisibility.observe(this, ownAttacker, now);
			return ownAttacker;
		}
		if (this.alertMode == EchoRelicState1201.AlertMode.PEACEFUL) return null;
		LivingEntity ownerAttacker = EchoCombatState1201.lastHostileAttacker(owner);
		if (isRecentWithin(owner, owner.getLastHurtByMobTimestamp(), EchoTargetVisibilityMemory1201.GRACE_TICKS)
				&& canProtectAgainst(ownerAttacker)) {
			this.creeperTargeting.authorizeReactive(this, ownerAttacker, now);
			this.targetVisibility.observe(this, ownerAttacker, now);
			return ownerAttacker;
		}
		LivingEntity ownerTarget = EchoAssistPolicy1201.followsOwner(this) ? EchoCombatState1201.lastHostileTarget(owner) : null;
		if (isRecentWithin(owner, owner.getLastHurtMobTimestamp(), EchoTargetVisibilityMemory1201.GRACE_TICKS)
				&& canProtectAgainst(ownerTarget)) {
			this.creeperTargeting.authorizeReactive(this, ownerTarget, now);
			this.targetVisibility.observe(this, ownerTarget, now);
			return ownerTarget;
		}
		LivingEntity current = this.getTarget();
		if (canProtectAgainst(current) && this.creeperTargeting.canTarget(this, current, now, false)
				&& this.targetVisibility.canRetain(this, current, now)) return current;
		if (this.alertMode != EchoRelicState1201.AlertMode.AGGRESSIVE) return null;
		double range = EchoAccessorySystem1201.proactiveRange(this, 16.0,
				this.activityMode == EchoRelicState1201.ActivityMode.WAIT);
		AABB box = this.activityMode == EchoRelicState1201.ActivityMode.WAIT
				? new AABB(this.activityAnchor.x - range, this.activityAnchor.y - 4.0, this.activityAnchor.z - range,
					this.activityAnchor.x + range, this.activityAnchor.y + 4.0, this.activityAnchor.z + range)
				: this.getBoundingBox().inflate(range);
		LivingEntity selected = this.level().getEntitiesOfClass(Monster.class, box,
				candidate -> canProtectAgainst(candidate)
						&& this.creeperTargeting.canTarget(this, candidate, now,
								EchoAccessorySystem1201.has(this, ModContent1201.CAT_BELL_FISH_CHARM_ACCESSORY))
						&& this.hasLineOfSight(candidate)).stream()
				.min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
		this.targetVisibility.observe(this, selected, now);
		return selected;
	}

	private void applySelectedCombatTarget(LivingEntity target) {
		if (target != null) {
			BrainUtils.setTargetOfEntity(this, target);
			return;
		}
		this.setTarget(null);
		this.targetVisibility.clear();
		BrainUtils.clearMemory(this, net.minecraft.world.entity.ai.memory.MemoryModuleType.ATTACK_TARGET);
	}

	private static boolean isRecent(LivingEntity source, int timestamp) {
		return timestamp > 0 && source.tickCount - timestamp <= 100;
	}

	private static boolean isRecentWithin(LivingEntity source, int timestamp, int ticks) {
		return timestamp > 0 && source.tickCount - timestamp <= ticks;
	}

	private boolean canProtectAgainst(LivingEntity target) {
		if (target == null || !target.isAlive() || this.distanceToSqr(target) > 1024.0 || !this.canAttack(target)) return false;
		if (this.activityMode == EchoRelicState1201.ActivityMode.WAIT) return target.position().distanceToSqr(this.activityAnchor) <= 64.0;
		if (this.activityMode == EchoRelicState1201.ActivityMode.WANDER) return target.position().distanceToSqr(this.activityAnchor) <= 256.0;
		return true;
	}

	private boolean isValidCombatEnemy(LivingEntity target) {
		if (!this.canAttack(target)) return false;
		if (target == this.getTarget() || target instanceof Monster) return true;
		if (target == EchoCombatState1201.lastHostileAttacker(this) && isRecent(this, this.getLastHurtByMobTimestamp())) return true;
		LivingEntity owner = this.getOwner();
		return owner != null && (
				target == EchoCombatState1201.lastHostileAttacker(owner) && isRecent(owner, owner.getLastHurtByMobTimestamp())
						|| EchoAssistPolicy1201.followsOwner(this) && target == EchoCombatState1201.lastHostileTarget(owner) && isRecent(owner, owner.getLastHurtMobTimestamp())
		);
	}

	private void enforceActivityBoundary(LivingEntity owner) {
		LivingEntity target = this.getTarget();
		Vec3 center = this.activityMode == EchoRelicState1201.ActivityMode.FOLLOW ? owner.position() : this.activityAnchor;
		double giveUp = this.activityMode == EchoRelicState1201.ActivityMode.WAIT ? 8.0
				: this.activityMode == EchoRelicState1201.ActivityMode.WANDER ? 24.0 : 32.0;
		if (target != null && target.position().distanceToSqr(center) > giveUp * giveUp) {
			BrainUtils.clearMemory(this, net.minecraft.world.entity.ai.memory.MemoryModuleType.ATTACK_TARGET);
			this.setTarget(null);
		}
	}

	@Override
	public EchoRelicState1201.AssistMode assistMode() { return this.assistMode; }

    @Override
    public boolean canAttack(LivingEntity target) {
        if (!EchoAssistPolicy1201.allowsTarget(this, target)) return false;
		LivingEntity owner = this.getOwner();
		if (target == this || target == owner || target.isAlliedTo(this) || owner != null && owner.isAlliedTo(target)) return false;
		if (target instanceof Player player && (player.isCreative() || player.isSpectator())) return false;
		if (target instanceof EchoWarriorEntity1201 echo && owner != null && owner == echo.ownerEntity()) return false;
		if (target instanceof OwnableEntity ownable && owner != null && ownable.getOwner() == owner) return false;
		return super.canAttack(target);
	}

	@Override
	public boolean isAlliedTo(Entity other) {
		LivingEntity owner = this.getOwner();
		if (other == owner) return true;
		if (other instanceof EchoWarriorEntity1201 echo && owner != null && owner == echo.ownerEntity()) return true;
		return owner != null && owner.isAlliedTo(other) || super.isAlliedTo(other);
	}

	@Override
	public boolean hurt(DamageSource source, float damage) {
		if (!(this.level() instanceof ServerLevel level)) return false;
		Entity attacker = source.getEntity();
		if (attacker == this.getOwner()
				|| attacker instanceof EchoWarriorEntity1201 echo && echo.ownerEntity() == this.getOwner()) return false;
		float previousHealth = this.getHealth();
		boolean previousProjectileContext = this.projectileKnockbackContext;
		boolean projectile = source.is(DamageTypeTags.IS_PROJECTILE);
		this.projectileKnockbackContext = projectile;
		if (projectile) this.lastProjectileDamageTick = this.tickCount;
		boolean hurt;
		try {
			hurt = super.hurt(source, damage);
		} finally {
			this.projectileKnockbackContext = previousProjectileContext;
		}
		if (this.isDeadOrDying()) {
			cancelCommittedActions(level.getGameTime(), "lethal_damage");
			this.reflectModuleMeleeDamage(level, source, previousHealth);
			return hurt;
		}
		if (hurt && this.getHealth() < previousHealth) {
			long now = level.getGameTime();
			boolean combatWasActive = isVisualCombatActive(now);
			boolean committedAction = isComboActive() || now < this.attackAnimationUntil;
			LivingEntity livingAttacker = attacker instanceof LivingEntity living ? living : null;
			boolean directMelee = attacker instanceof LivingEntity && source.getDirectEntity() == attacker
					&& !source.is(DamageTypeTags.IS_PROJECTILE);
			boolean legalRetaliation = livingAttacker != null && canProtectAgainst(livingAttacker);
			if (legalRetaliation) this.creeperTargeting.authorizeReactive(this, livingAttacker, now);
			boolean immediateRetaliation = legalRetaliation && directMelee && !committedAction
					&& this.hasLineOfSight(livingAttacker)
					&& horizontalDistanceSqr(this.position(), livingAttacker.position())
					<= Math.pow(NORMAL_RADIUS + livingAttacker.getBbWidth() * 0.5, 2.0);

			if (legalRetaliation && committedAction) queuePendingRetaliation(livingAttacker, now);
			else if (legalRetaliation) BrainUtils.setTargetOfEntity(this, livingAttacker);
			if (immediateRetaliation) {
				byte previousAction = getAnimationActionStateForDiagnostics();
				this.stopTriggeredAnimation(ACTION_CONTROLLER, HURT_TRIGGER);
				this.hurtAnimationUntil = 0L;
				if (previousAction == ANIMATION_ACTION_HURT) {
					setAnimationAction(ANIMATION_ACTION_NONE, now, 0L);
				}
				faceImmediateRetaliation(livingAttacker);
				logAnimationEvent("retaliate_immediate", ANIMATION_ACTION_NONE,
						previousAction, livingAttacker, "directMelee=true");
			} else if (!combatWasActive) {
				byte previousAction = getAnimationActionStateForDiagnostics();
				this.hurtAnimationUntil = now + HURT_ANIMATION_TICKS;
				setAnimationAction(ANIMATION_ACTION_HURT, now, this.hurtAnimationUntil);
				this.triggerAnim(ACTION_CONTROLLER, HURT_TRIGGER);
				logAnimationEvent("start", ANIMATION_ACTION_HURT, previousAction, livingAttacker,
						"retaliation=" + (legalRetaliation ? "pursue" : "none"));
			}
			this.visualBehavior.onHurt(now, livingAttacker);
			if (projectile || directMelee) reduceComboCooldown(level, 10L);
		}
		this.reflectModuleMeleeDamage(level, source, previousHealth);
		return hurt;
	}

	private void faceImmediateRetaliation(LivingEntity attacker) {
		turnNormalAttackBodyToward(attacker, NORMAL_ATTACK_TURN_DEGREES_PER_TICK);
		this.getNavigation().stop();
		BrainUtils.clearMemory(this, net.minecraft.world.entity.ai.memory.MemoryModuleType.WALK_TARGET);
	}

	@Override
	public boolean isVisualCombatActive(long now) {
		LivingEntity target = this.getTarget();
		return isComboActive() || now < this.attackAnimationUntil || target != null && target.isAlive();
	}

	public Vec3 getSyncedAttentionPoint() {
		return new Vec3(this.entityData.get(ATTENTION_X), this.entityData.get(ATTENTION_Y), this.entityData.get(ATTENTION_Z));
	}

	public Vec3 getSyncedEyeAttentionPoint() {
		return new Vec3(this.entityData.get(EYE_ATTENTION_X), this.entityData.get(EYE_ATTENTION_Y), this.entityData.get(EYE_ATTENTION_Z));
	}

	public byte getVisualReaction() { return this.entityData.get(VISUAL_REACTION); }
	public long getVisualReactionUntil() { return this.entityData.get(VISUAL_REACTION_UNTIL); }
	public long getBlinkStart() { return this.entityData.get(BLINK_START); }
	public byte getBlinkCount() { return this.entityData.get(BLINK_COUNT); }
	public byte getCuriousTilt() { return this.entityData.get(CURIOUS_TILT); }
	public int getVisualSequence() { return this.entityData.get(VISUAL_SEQUENCE); }
	public long getAttentionStartedAt() { return this.entityData.get(ATTENTION_STARTED_AT); }
	public long getCaughtReactionStart() { return this.entityData.get(CAUGHT_REACTION_START); }

	@Override
	public void setVisualAttentionPoint(Vec3 point) {
		this.entityData.set(ATTENTION_X, (float)point.x);
		this.entityData.set(ATTENTION_Y, (float)point.y);
		this.entityData.set(ATTENTION_Z, (float)point.z);
	}

	@Override
	public void setVisualEyeAttentionPoint(Vec3 point) {
		this.entityData.set(EYE_ATTENTION_X, (float)point.x);
		this.entityData.set(EYE_ATTENTION_Y, (float)point.y);
		this.entityData.set(EYE_ATTENTION_Z, (float)point.z);
	}

	@Override
	public void setVisualReaction(byte reaction, long until) {
		this.entityData.set(VISUAL_REACTION, reaction);
		this.entityData.set(VISUAL_REACTION_UNTIL, until);
	}

	@Override
	public void setVisualBlink(long start, byte count) {
		this.entityData.set(BLINK_START, start);
		this.entityData.set(BLINK_COUNT, count);
	}

	@Override public void setVisualCuriousTilt(byte tilt) { this.entityData.set(CURIOUS_TILT, tilt); }
	@Override public void bumpVisualSequence() { this.entityData.set(VISUAL_SEQUENCE, this.entityData.get(VISUAL_SEQUENCE) + 1); }
	@Override public void setVisualAttentionStartedAt(long startedAt) { this.entityData.set(ATTENTION_STARTED_AT, startedAt); }
	@Override public void setVisualCaughtReactionStart(long startedAt) { this.entityData.set(CAUGHT_REACTION_START, startedAt); }
	@Override public float visualBodyYaw() { return this.yBodyRot; }

	@Override
	public void turnVisualBodyToward(Vec3 point, float maxDegrees) {
		float desiredYaw = yawToward(this.getX(), this.getZ(), point.x, point.z);
		float delta = Mth.wrapDegrees(desiredYaw - this.yBodyRot);
		this.yBodyRot += Mth.clamp(delta, -maxDegrees, maxDegrees);
		this.setYRot(this.yBodyRot);
	}

	private void reduceComboCooldown(ServerLevel level, long ticks) {
		ItemStack relic = currentRelic();
		if (relic.isEmpty()) return;
		long now = level.getGameTime();
		long end = EchoRelicState1201.guandaoComboCooldownEnd(relic);
		if (end <= now) return;
		EchoRelicState1201.setGuandaoComboCooldownEnd(relic, Math.max(now, end - ticks));
		persistCurrentRelic(relic);
	}

	@Override
	protected float getDamageAfterMagicAbsorb(DamageSource source, float damage) {
		float adjusted = super.getDamageAfterMagicAbsorb(source, damage);
		if (skillEnabled(SKILL_ARMOR_CLAD) && source.is(DamageTypeTags.IS_PROJECTILE)) adjusted *= 0.50F;
		boolean excluded = source.is(DamageTypeTags.IS_FIRE)
				|| source.is(DamageTypeTags.BYPASSES_EFFECTS)
				|| source.is(DamageTypeTags.BYPASSES_RESISTANCE)
				|| source.is(DamageTypes.IN_WALL);
		if (skillEnabled(SKILL_GROWING_VALOR) && !excluded && this.getMaxHealth() > 0.0F) {
			float missingHealth = 1.0F - this.getHealth() / this.getMaxHealth();
			adjusted *= 1.0F - net.minecraft.util.Mth.clamp(missingHealth * 0.30F, 0.0F, 0.30F);
		}
		return adjusted;
	}

	@Override
	public void knockback(double power, double xd, double zd) {
		if (skillEnabled(SKILL_ARMOR_CLAD)
				&& (this.projectileKnockbackContext || this.tickCount == this.lastProjectileDamageTick)) {
			double resistance = net.minecraft.util.Mth.clamp(this.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0.0, 1.0);
			double vanillaRetained = 1.0 - resistance;
			double desiredRetained = Math.min(vanillaRetained, 0.05);
			if (vanillaRetained <= 0.0) return;
			power *= desiredRetained / vanillaRetained;
		}
		super.knockback(power, xd, zd);
	}

	private void tickNaturalHealing(ServerLevel level, ItemStack relic) {
		long now = level.getGameTime();
		if (this.getHealth() >= this.getMaxHealth() || this.getTarget() != null || isComboActive()
				|| this.tickCount - this.getLastHurtByMobTimestamp() < 100 || now - this.lastNaturalHealAt < 40L) return;
		if (this.summonerUuid == null
				|| !EchoBindingSystem1201.tryNaturalHealing(level, this.summonerUuid, this, relic)) return;
		this.lastNaturalHealAt = now;
		level.sendParticles(ParticleTypes.SOUL, this.getX(), this.getY() + 1.0, this.getZ(), 2, 0.15, 0.3, 0.15, 0.0);
	}

	@Override
	public void bindTo(Player owner, UUID summonerUuid) {
		this.ownerUuid = owner.getUUID();
		this.summonerUuid = summonerUuid;
		this.activityAnchor = this.position();
		this.visualBehavior.bindTo(owner);
	}

	@Override
	public void applyRelicState(ItemStack relic, boolean resetAnchor) {
        if (this.assistMode != EchoRelicState1201.assistMode(relic)) {
            this.assistMode = EchoRelicState1201.assistMode(relic);
            this.setTarget(null);
            net.tslat.smartbrainlib.util.BrainUtils.clearMemory(this, net.minecraft.world.entity.ai.memory.MemoryModuleType.ATTACK_TARGET);
        }

		if (relic.isEmpty()) return;
		EchoRelicState1201.ActivityMode previousActivity = this.activityMode;
		EchoRelicState1201.AlertMode previousAlert = this.alertMode;
		int previousSkills = this.enabledSkills;
		this.activityMode = EchoRelicState1201.activityMode(relic);
		this.alertMode = EchoRelicState1201.alertMode(relic);
		this.enabledSkills = EchoRelicState1201.enabledSkills(relic);
		if ((previousSkills & 1 << SKILL_GROWING_VALOR) != 0
				&& !skillEnabled(SKILL_GROWING_VALOR)) {
			setValorStacks(0);
			this.valorExpiresAt = 0L;
			this.comboPhaseValorMultiplier = 1.0;
		}
		if (previousActivity != this.activityMode || previousAlert != this.alertMode || resetAnchor) {
			this.setTarget(null);
			this.targetVisibility.clear();
			BrainUtils.clearMemory(this, net.minecraft.world.entity.ai.memory.MemoryModuleType.ATTACK_TARGET);
		}
		if (previousActivity != this.activityMode || resetAnchor) EchoActivityMovement1201.reset(this);
		if (resetAnchor || this.activityAnchor == Vec3.ZERO) this.activityAnchor = this.position();
		double oldMaximum = this.getMaxHealth();
		this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(EchoRelicState1201.maximumHealth(relic));
		this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(EchoRelicState1201.attackDamage(relic));
		this.getAttribute(Attributes.ARMOR).setBaseValue(EchoRelicState1201.armor(relic));
		this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(EchoRelicState1201.movementSpeed(relic));
		this.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(EchoRelicState1201.knockbackResistance(relic));
		this.applyModuleState();
		if (this.getHealth() > this.getMaxHealth()) this.setHealth(this.getMaxHealth());
	}

	@Override
	public void writeMigrationState(CompoundTag tag) {
		tag.putLong("GuandaoLastNaturalHealAt", this.lastNaturalHealAt);
		tag.putInt("GuandaoValorStacks", getValorStacks());
		tag.putLong("GuandaoValorExpiresAt", this.valorExpiresAt);
	}

	@Override
	public void readMigrationState(CompoundTag tag) {
		this.lastNaturalHealAt = tag.getLong("GuandaoLastNaturalHealAt");
		setValorStacks(tag.getInt("GuandaoValorStacks"));
		this.valorExpiresAt = tag.getLong("GuandaoValorExpiresAt");
	}

	private int meleeAttackInterval() {
		ItemStack relic = currentRelic();
		return relic.isEmpty() ? EchoHeroType1201.GUANDAO_WARRIOR.baseAttackIntervalTicks()
				: EchoTalentSystem1201.attackIntervalTicks(this, relic);
	}

	private boolean skillEnabled(int skill) {
		return (this.enabledSkills & 1 << skill) != 0;
	}

	private ItemStack currentRelic() {
		if (!(this.level() instanceof ServerLevel level) || this.summonerUuid == null) return ItemStack.EMPTY;
		return EchoBindingSystem1201.relic(level, this.summonerUuid);
	}

	private void persistCurrentRelic(ItemStack relic) {
		if (this.level() instanceof ServerLevel level && this.summonerUuid != null) {
			EchoBindingSystem1201.persistRelic(level, this.summonerUuid, relic);
		}
	}

	@Override public LivingEntity livingEntity() { return this; }
	@Override public EchoHeroType1201 heroType() { return EchoHeroType1201.GUANDAO_WARRIOR; }
	@Override public boolean shouldFollowOwner() { return this.activityMode == EchoRelicState1201.ActivityMode.FOLLOW && !isComboActive(); }
	@Override public boolean isFollowMovementSuppressed() { return isComboActive() || this.visualBehavior.ownsMovement(); }
	@Override public UUID getOwnerUUID() {
		if (this.level() instanceof ServerLevel level && this.summonerUuid != null) {
			return EchoBindingSystem1201.controllerId(level, this.summonerUuid);
		}
		return this.ownerUuid;
	}
	@Override public UUID getSummonerId() { return this.summonerUuid; }
	@Override public long getBindingGeneration() { return this.bindingGeneration; }
	@Override public void setBindingGeneration(long generation) { this.bindingGeneration = Math.max(0L, generation); }

	@Override
	public void recallTo(Player player) {
		finishCombo();
		if (!EchoSafeTeleport1201.teleportBesideOwner(this, player)) return;
		if (this.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.SOUL, this.getX(), this.getY() + 1.0, this.getZ(), 12, 0.25, 0.5, 0.25, 0.01);
			level.playSound(null, this.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.45F, 1.45F);
		}
	}

	@Override
	public void dismiss() {
		if (this.isRemoved()) return;
		discardDeflectedProjectiles();
		finishCombo();
		if (this.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.SOUL, this.getX(), this.getY() + 1.0, this.getZ(), 24, 0.35, 0.7, 0.35, 0.02);
			level.playSound(null, this.blockPosition(), SoundEvents.SOUL_ESCAPE, SoundSource.PLAYERS, 0.7F, 0.75F);
		}
		this.discard();
	}

	@Override
	public void remove(Entity.RemovalReason reason) {
		discardDeflectedProjectiles();
		setComboStepHeight(false);
		super.remove(reason);
	}

	private void discardDeflectedProjectiles() {
		if (this.level() instanceof ServerLevel level) {
			for (UUID projectileId : this.deflectedProjectiles) {
				Entity entity = level.getEntity(projectileId);
				if (entity instanceof Projectile projectile) projectile.discard();
			}
		}
		this.deflectedProjectiles.clear();
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
        tag.putInt("AssistMode", this.assistMode.ordinal());
		if (this.ownerUuid != null) tag.putUUID("EchoOwner", this.ownerUuid);
		if (this.summonerUuid != null) tag.putUUID("SummonerUuid", this.summonerUuid);
		tag.putLong("BindingGeneration", this.bindingGeneration);
		tag.putInt("ActivityMode", this.activityMode.ordinal());
		tag.putInt("AlertMode", this.alertMode.ordinal());
		tag.putInt("EnabledSkills", this.enabledSkills);
		tag.putDouble("ActivityAnchorX", this.activityAnchor.x);
		tag.putDouble("ActivityAnchorY", this.activityAnchor.y);
		tag.putDouble("ActivityAnchorZ", this.activityAnchor.z);
		tag.putInt("ValorStacks", getValorStacks());
		tag.putLong("ValorExpiresAt", this.valorExpiresAt);
		tag.putLong("LastNaturalHealAt", this.lastNaturalHealAt);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
        this.assistMode = EchoRelicState1201.AssistMode.byOrdinal(tag.contains("AssistMode") ? tag.getInt("AssistMode") : 1);
		this.ownerUuid = tag.hasUUID("EchoOwner") ? tag.getUUID("EchoOwner") : null;
		this.summonerUuid = tag.hasUUID("SummonerUuid") ? tag.getUUID("SummonerUuid") : null;
		this.bindingGeneration = tag.getLong("BindingGeneration");
		this.activityMode = EchoRelicState1201.ActivityMode.byOrdinal(tag.getInt("ActivityMode"));
		this.alertMode = EchoRelicState1201.AlertMode.byOrdinal(
				tag.contains("AlertMode") ? tag.getInt("AlertMode") : 1);
		this.enabledSkills = tag.contains("EnabledSkills") ? tag.getInt("EnabledSkills")
				: EchoHeroType1201.GUANDAO_WARRIOR.allSkillsEnabledMask();
		this.activityAnchor = new Vec3(tag.contains("ActivityAnchorX") ? tag.getDouble("ActivityAnchorX") : this.getX(),
				tag.contains("ActivityAnchorY") ? tag.getDouble("ActivityAnchorY") : this.getY(),
				tag.contains("ActivityAnchorZ") ? tag.getDouble("ActivityAnchorZ") : this.getZ());
		setValorStacks(tag.getInt("ValorStacks"));
		this.valorExpiresAt = tag.getLong("ValorExpiresAt");
		this.lastNaturalHealAt = tag.getLong("LastNaturalHealAt");
	}

	@Override protected boolean shouldDropLoot() { return false; }

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<GuandaoWarriorEchoEntity1201>(this, "movement", 3, this::selectMovementAnimation));
		// The authored endpoints are idle-compatible. Blending the combo's equivalent
		// +/-180-degree Euler representation toward zero can take the long path for one frame.
		controllers.add(new AnimationController<GuandaoWarriorEchoEntity1201>(this, ACTION_CONTROLLER, 0, test -> PlayState.STOP)
				.triggerableAnim(ATTACK_TRIGGER, ATTACK)
				.triggerableAnim(COMBO_TRIGGER, COMBO)
				.triggerableAnim(HURT_TRIGGER, HURT));
	}

	private PlayState selectMovementAnimation(AnimationState<GuandaoWarriorEchoEntity1201> test) {
		int currentTick = test.getAnimatable().tickCount;
		boolean fullBodyAction = test.getAnimatable().getAnimationActionStateForDiagnostics() != ANIMATION_ACTION_NONE;
		if (fullBodyAction) this.movementActionReleaseUntil = currentTick + 4;
		// A walk transition can capture the action layer's equivalent +/-180 Euler
		// snapshot. Avoid that blend only at the authored full-body/locomotion seam;
		// ordinary idle/walk changes retain their three-tick smoothing.
		test.getController().setTransitionLength(currentTick < this.movementActionReleaseUntil ? 0 : 3);
		if (fullBodyAction) {
			// Maintain a stable idle layer beneath full-body actions. Their release can
			// then never reveal a cached walk-cycle phase for a single rendered frame.
			this.movementAnimationActive = false;
			this.movementAnimationLastMovingTick = currentTick;
			return test.setAndContinue(IDLE);
		}
		if (test.isMoving() && !test.getAnimatable().isComboActive()) {
			this.movementAnimationActive = true;
			this.movementAnimationLastMovingTick = currentTick;
		} else if (this.movementAnimationActive && currentTick - this.movementAnimationLastMovingTick >= 4) {
			this.movementAnimationActive = false;
		}
		return test.setAndContinue(this.movementAnimationActive ? WALK : IDLE);
	}

	@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return this.animationCache; }

	private static Vec3 facing(float yaw) {
		double radians = Math.toRadians(yaw);
		return new Vec3(-Math.sin(radians), 0.0, Math.cos(radians));
	}

	private static float yawToward(double fromX, double fromZ, double targetX, double targetZ) {
		return (float)(Math.atan2(targetZ - fromZ, targetX - fromX) * 180.0 / Math.PI) - 90.0F;
	}

	private static double horizontalDistanceSqr(Vec3 first, Vec3 second) {
		double x = first.x - second.x;
		double z = first.z - second.z;
		return x * x + z * z;
	}
}
