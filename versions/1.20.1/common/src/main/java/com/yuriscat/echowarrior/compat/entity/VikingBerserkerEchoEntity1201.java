package com.yuriscat.echowarrior.compat.entity;

import com.yuriscat.echowarrior.compat.EchoWarrior1201;
import com.yuriscat.echowarrior.compat.ModContent1201;
import com.yuriscat.echowarrior.compat.ModParticles1201;
import com.yuriscat.echowarrior.compat.binding.EchoBindingSystem1201;
import com.yuriscat.echowarrior.compat.entity.behavior.EchoActivityMovement1201;
import com.yuriscat.echowarrior.compat.entity.behavior.EchoFollowOwner1201;
import com.yuriscat.echowarrior.compat.entity.behavior.EchoSafeTeleport1201;
import com.yuriscat.echowarrior.compat.entity.behavior.EchoWaterSafety1201;
import com.yuriscat.echowarrior.compat.EchoHeroType1201;
import com.yuriscat.echowarrior.compat.item.EchoSkillScaling1201;
import com.yuriscat.echowarrior.compat.item.EchoAccessorySystem1201;
import com.yuriscat.echowarrior.compat.item.EchoRelicState1201;
import com.yuriscat.echowarrior.compat.item.EchoTalentSystem1201;
import com.yuriscat.echowarrior.compat.progress.EchoExperienceSystem1201;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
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
import net.tslat.smartbrainlib.api.core.behaviour.custom.move.MoveToWalkTarget;
import net.tslat.smartbrainlib.api.core.behaviour.custom.path.SetWalkTargetToAttackTarget;
import net.tslat.smartbrainlib.api.core.behaviour.custom.target.InvalidateAttackTarget;
import net.tslat.smartbrainlib.api.core.sensor.ExtendedSensor;
import net.tslat.smartbrainlib.api.core.sensor.vanilla.NearbyLivingEntitySensor;
import net.tslat.smartbrainlib.util.BrainUtils;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import com.mojang.serialization.Dynamic;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.util.GeckoLibUtil;
import net.minecraft.world.entity.ai.Brain;
import net.tslat.smartbrainlib.api.core.BrainActivityGroup;
import net.tslat.smartbrainlib.api.core.SmartBrainProvider;

public final class VikingBerserkerEchoEntity1201 extends PathfinderMob
		implements EchoWarriorEntity1201, SmartBrainOwner<VikingBerserkerEchoEntity1201>, GeoEntity,
		GuandaoVisualBehavior1201.Host {
	public static final byte VISUAL_NORMAL = 0;
	public static final byte VISUAL_ALERT = 1;
	public static final byte VISUAL_STARTLED = 2;
	public static final byte VISUAL_HURT = 3;
	public static final byte VISUAL_CURIOUS = 4;
	public static final byte VISUAL_MUTUAL_GAZE = 5;
	public static final byte VISUAL_CAUGHT = 6;
	public static final byte VISUAL_LOCOMOTION = 7;
	private static final EntityDataAccessor<Float> ATTENTION_X = SynchedEntityData.defineId(
			VikingBerserkerEchoEntity1201.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> ATTENTION_Y = SynchedEntityData.defineId(
			VikingBerserkerEchoEntity1201.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> ATTENTION_Z = SynchedEntityData.defineId(
			VikingBerserkerEchoEntity1201.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> EYE_ATTENTION_X = SynchedEntityData.defineId(
			VikingBerserkerEchoEntity1201.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> EYE_ATTENTION_Y = SynchedEntityData.defineId(
			VikingBerserkerEchoEntity1201.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> EYE_ATTENTION_Z = SynchedEntityData.defineId(
			VikingBerserkerEchoEntity1201.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Byte> VISUAL_REACTION = SynchedEntityData.defineId(
			VikingBerserkerEchoEntity1201.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Long> VISUAL_REACTION_UNTIL = SynchedEntityData.defineId(
			VikingBerserkerEchoEntity1201.class, EntityDataSerializers.LONG);
	private static final EntityDataAccessor<Long> BLINK_START = SynchedEntityData.defineId(
			VikingBerserkerEchoEntity1201.class, EntityDataSerializers.LONG);
	private static final EntityDataAccessor<Byte> BLINK_COUNT = SynchedEntityData.defineId(
			VikingBerserkerEchoEntity1201.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Byte> CURIOUS_TILT = SynchedEntityData.defineId(
			VikingBerserkerEchoEntity1201.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Integer> VISUAL_SEQUENCE = SynchedEntityData.defineId(
			VikingBerserkerEchoEntity1201.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Long> ATTENTION_STARTED_AT = SynchedEntityData.defineId(
			VikingBerserkerEchoEntity1201.class, EntityDataSerializers.LONG);
	private static final EntityDataAccessor<Long> CAUGHT_REACTION_START = SynchedEntityData.defineId(
			VikingBerserkerEchoEntity1201.class, EntityDataSerializers.LONG);
	private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
	private final GuandaoVisualBehavior1201<VikingBerserkerEchoEntity1201> visualBehavior = new GuandaoVisualBehavior1201<>(this);
	private final EchoTargetVisibilityMemory1201 targetVisibility = new EchoTargetVisibilityMemory1201();
	private final EchoCreeperTargeting1201 creeperTargeting = new EchoCreeperTargeting1201();
	private @Nullable UUID ownerUuid;
	private @Nullable UUID summonerUuid;
	private long bindingGeneration;
	private EchoRelicState1201.ActivityMode activityMode = EchoRelicState1201.ActivityMode.FOLLOW;
	private EchoRelicState1201.AssistMode assistMode = EchoRelicState1201.AssistMode.SAFE;
	private EchoRelicState1201.AlertMode alertMode = EchoRelicState1201.AlertMode.DEFENSIVE;
	private int enabledSkills = EchoHeroType1201.VIKING_BERSERKER.allSkillsEnabledMask();
	private Vec3 activityAnchor = Vec3.ZERO;
	private long lastNaturalHealAt;
	private static final int RAIDER = 0, HOOK = 1, RUSH = 2, SHIP = 3, RAGE = 4;
	private static final int HOOK_COOLDOWN_TICKS = 160, RUSH_COOLDOWN_TICKS = 100;
	private static final ResourceLocation BLOOD_RUSH_SPEED = ModContent1201.id("blood_rush_speed");
	private static final int IDLE = 0, RIGHT = 1, LEFT = 2, HOOKING = 3, LEAP = 4, ROAR = 5;
	private static final String[] CLIPS = {"idle", "attack_right", "attack_left", "hook_axe", "jump_slash", "blessing"};
	private static final RawAnimation[] ACTION_CLIPS = java.util.Arrays.stream(CLIPS)
			.map(name -> RawAnimation.begin().thenPlay("animation.viking_berserker." + name)).toArray(RawAnimation[]::new);
	private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.viking_berserker.walk");
	private static final RawAnimation REST = RawAnimation.begin().thenLoop("animation.viking_berserker.idle");
	private static final EntityDataAccessor<Boolean> ENRAGED = SynchedEntityData.defineId(
			VikingBerserkerEchoEntity1201.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(
			VikingBerserkerEchoEntity1201.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> SPEED = SynchedEntityData.defineId(
			VikingBerserkerEchoEntity1201.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> CAST_YAW = SynchedEntityData.defineId(
			VikingBerserkerEchoEntity1201.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Integer> RAGE_AMOUNT = SynchedEntityData.defineId(
			VikingBerserkerEchoEntity1201.class, EntityDataSerializers.INT);
	private static final float TURN_PER_TICK = 48F;
	private int hasteStacks;
	private int moteCharge = 260;
	private long nextDecay, hookReady, rushReady, nextAttack, actionEnd, impactAt;
	private long rushSpeedEnds;
	private boolean leftNext, impactDone;
	private @Nullable UUID relicIdentity;
	private boolean empoweredHook;
	private static final double AXE_REACH_SCALE = 0.75;
	private static final double HOOK_RANGE = 4.0;
	private static final double HOOK_FOLLOW_THROUGH = HOOK_RANGE + 1.5;
	private final Set<UUID> hookTargets = new HashSet<>();
	private @Nullable UUID actionTarget;
	private Vec3 leapStart = Vec3.ZERO, leapEnd = Vec3.ZERO;
	private long leapAt;
	private long lastAimAt;
	private float castTurnStep = TURN_PER_TICK;

	public boolean enraged() { return this.entityData.get(ENRAGED); }
	public void setPreviewEnraged(boolean value) { if (level().isClientSide()) entityData.set(ENRAGED, value); }
	public int rage() { return entityData.get(RAGE_AMOUNT); }
	public record SkillStatus(int rage, boolean enraged, int hookRemaining, int rushRemaining) {
		public static final SkillStatus IDLE = new SkillStatus(0, false, 0, 0);

		private static SkillStatus at(long now, int rage, boolean enraged, long hookReady, long rushReady) {
			return new SkillStatus(rage, enraged && rage > 0, (int)Mth.clamp(hookReady - now, 0, HOOK_COOLDOWN_TICKS),
					(int)Mth.clamp(rushReady - now, 0, RUSH_COOLDOWN_TICKS));
		}

		public static SkillStatus fromSnapshot(CompoundTag state, long now) {
			int rage = Mth.clamp(state.getInt("Rage"), 0, 100);
			long nextDecay = state.getLong("NextDecay");
			if (now >= nextDecay) rage = Math.max(0, rage - 5 * (int)Math.min(20, 1 + (now - nextDecay) / 20));
			return at(now, rage, state.getBoolean("Enraged"), state.getLong("HookReady"), state.getLong("RushReady"));
		}

		public static float cooldownProgress(int skill, int hookRemaining, int rushRemaining) {
			return switch (skill) {
				case HOOK -> 1F - (float)hookRemaining / HOOK_COOLDOWN_TICKS;
				case RUSH -> 1F - (float)rushRemaining / RUSH_COOLDOWN_TICKS;
				default -> 1F;
			};
		}
	}

	public SkillStatus skillStatus(long now) {
		return SkillStatus.at(now, rage(), enraged(), hookReady, rushReady);
	}
	public float attackSpeedMultiplier() { return 1F + rage() / 100F + 0.10F * hasteStacks; }
	public boolean hasDirectedAction() {
		int action = entityData.get(ACTION);
		return action == LEFT || action == RIGHT || action == HOOKING || action == LEAP;
	}
	UUID plunderIdentity() { return relicIdentity == null ? getUUID() : relicIdentity; }
	private boolean busy() { return this.entityData.get(ACTION) != IDLE; }
	private boolean skillEnabled(int slot) { return (enabledSkills & (1 << slot)) != 0; }
	@Override public boolean isVisualCombatActive(long now) { return busy() || getTarget() != null; }

	private record RageMark(long tick, boolean attack, double offsetX, double offsetZ) { }
	private final List<RageMark> pendingRageMarks = new ArrayList<>(4);

	private void startRageBurst(ServerLevel world, long now, boolean attack) {
		var random = world.getRandom();
		float angle = random.nextFloat() * Mth.TWO_PI;
		double radius = getBbWidth() * 0.22;
		double dx = Mth.cos(angle) * radius, dz = Mth.sin(angle) * radius;
		sendRageMark(world, new RageMark(now, attack, 0, 0));
		pendingRageMarks.add(new RageMark(now + 1, attack, dx, dz));
		if (random.nextBoolean()) pendingRageMarks.add(new RageMark(now + 2, attack, -dx, -dz));
	}

	void tickRageMarks(ServerLevel world, long now) {
		for (var iter = pendingRageMarks.iterator(); iter.hasNext();) {
			var mark = iter.next();
			if (now < mark.tick) continue;
			if (now == mark.tick) sendRageMark(world, mark);
			iter.remove();
		}
	}

	private void sendRageMark(ServerLevel world, RageMark mark) {
		world.sendParticles(mark.attack ? ModParticles1201.VIKING_ANGER : ModParticles1201.VIKING_HURT_ANGER,
				getX() + mark.offsetX, getBoundingBox().maxY + 0.20 * getScale(), getZ() + mark.offsetZ,
				1, 0, 0, 0, 0);
	}

	private void addRage(ServerLevel world, int points, boolean fromAttack) {
		int rage = rage();
		if (!skillEnabled(RAGE) || rage >= 100) return;
		long now = world.getGameTime();
		if (rage == 0) nextDecay = now + 20;
		rage = Math.min(100, rage + points);
		entityData.set(RAGE_AMOUNT, rage);
		startRageBurst(world, now, fromAttack);
		if (rage == 100 && !enraged()) {
			this.entityData.set(ENRAGED, true);
			start(ROAR, now, 20, 8, null, 1F);
		}
	}

	private void clearRage() {
		pendingRageMarks.clear();
		entityData.set(RAGE_AMOUNT, 0);
		hasteStacks = 0;
		if (this.entityData.get(ACTION) == ROAR) finishAction();
		this.entityData.set(ENRAGED, false);
	}

	@Override
	public void aiStep() {
		if (level() instanceof ServerLevel world && !EchoBindingSystem1201.validateAndSnapshot(this, world)) {
			discard();
			return;
		}
		if (!level().isClientSide() && rushSpeedEnds != 0) updateRushSpeed(level().getGameTime());
		super.aiStep();
		if (!(level() instanceof ServerLevel world) || !isAlive()) return;
		long now = world.getGameTime();
		LivingEntity owner = getOwner();
		boolean ownerHere = owner instanceof Player player && player.isAlive() && !player.isSpectator() && player.level() == world;
		if (!ownerHere) owner = this;
		if (tickCount % 20 == 0) {
			ItemStack relic = activeRelic();
			applyRelicState(relic, false);
			if (!relic.isEmpty()) tickNaturalHealing(world, relic);
			if (getTarget() != null) EchoExperienceSystem1201.markParticipation(this, getTarget());
		}
		if (!pendingRageMarks.isEmpty()) tickRageMarks(world, now);
		tickRage(now);
		if (tickCount % 5 == 0 && !busy()) {
			applySelectedCombatTarget(selectProtectiveTarget(owner));
			enforceActivityBoundary(owner);
		}
		tickCombat(world, now);
		EchoActivityMovement1201.tick(world, this, activityMode, activityAnchor,
				getTarget() != null || busy() || visualBehavior.ownsMovement());
		if (ownerHere) visualBehavior.tick(world, owner);
		EchoWaterSafety1201.tick(world, this, owner, ownerHere && shouldFollowOwner());
	}

	void tickRage(long now) {
		int rage = rage();
		if (rage <= 0 || now < nextDecay) return;
		int seconds = (int)Math.min(20, 1 + (now - nextDecay) / 20);
		nextDecay += seconds * 20L;
		if (enraged() && seconds == 1) heal(getMaxHealth() * 0.01F);
		int remaining = rage - 5 * seconds;
		if (remaining <= 0) clearRage();
		else entityData.set(RAGE_AMOUNT, remaining);
	}

	@Override
	public void tick() {
		super.tick();
		if (hasDirectedAction()) {
			float aim = entityData.get(CAST_YAW);
			yBodyRot = level().isClientSide() ? Mth.approachDegrees(yBodyRotO, aim, 60F) : aim;
			setYRot(yBodyRot);
			setYHeadRot(yBodyRot);
		} else if (!level().isClientSide()) visualBehavior.tickBodyFacing(level().getGameTime());
		if (level().isClientSide() && isAlive() && !isInvisible() && shouldEmitRageMote()) {
			float angle = random.nextFloat() * Mth.TWO_PI;
			double radius = getBbWidth() * (0.38 + random.nextDouble() * 0.32);
			level().addParticle(new ModParticles1201.RageMote(getId()), getX() + Mth.cos(angle) * radius,
					getY() + getBbHeight() * (0.12 + random.nextDouble() * 0.64),
					getZ() + Mth.sin(angle) * radius, 0, 0, 0);
		}
	}

	private boolean shouldEmitRageMote() {
		if (rage() == 0) {
			moteCharge = 260;
			return false;
		}
		moteCharge += 5 + rage();
		if (moteCharge < 280) return false;
		moteCharge -= 280;
		return true;
	}

	private void aimAt(LivingEntity target, long now) {
		lastAimAt = now;
		Vec3 offset = target.position().subtract(position());
		if (offset.horizontalDistanceSqr() < 0.0001) return;
		float aim = Mth.approachDegrees(entityData.get(CAST_YAW),
				yawToward(getX(), getZ(), target.getX(), target.getZ()), castTurnStep);
		entityData.set(CAST_YAW, aim);
		yBodyRot = aim;
		setYRot(aim);
		setYHeadRot(aim);
	}

	private void start(int action, long now, int duration, int impact, @Nullable LivingEntity target, float speed) {
		hookTargets.clear();
		this.entityData.set(ACTION, action);
		this.entityData.set(SPEED, speed);
		actionEnd = now + Math.max(1, Math.round(duration / speed));
		impactAt = now + Math.max(1, Math.round(impact / speed));
		impactDone = false;
		actionTarget = target == null ? null : target.getUUID();
		getNavigation().stop();
		entityData.set(CAST_YAW, yBodyRot);
		if (target != null) {
			float turn = Math.abs(Mth.wrapDegrees(yawToward(getX(), getZ(), target.getX(), target.getZ()) - yBodyRot));
			long aimTicks = Math.max(1, impactAt - now - (action == HOOKING ? 1 : 0));
			castTurnStep = Math.max(TURN_PER_TICK, turn / aimTicks);
			aimAt(target, now);
		}
		if (action == HOOKING) empoweredHook = enraged();
	}

	private void finishAction() {
		hookTargets.clear();
		this.entityData.set(ACTION, IDLE);
		actionTarget = null;
	}

	private void tickCombat(ServerLevel world, long now) {
		int action = this.entityData.get(ACTION);
		if (action != IDLE) {
			getNavigation().stop();
			// Let the release pose settle before contact, especially for the long hook.
			LivingEntity target = actionTarget != null && world.getEntity(actionTarget) instanceof LivingEntity living ? living : null;
			if (!impactDone && now > lastAimAt && now <= impactAt - (action == HOOKING ? 2 : 1)
					&& target != null && target.isAlive() && hasLineOfSight(target))
				aimAt(target, now);
			if (action == LEAP && !impactDone && !advanceLeap(world, now)) {
				finishAction();
				return;
			}
			if (!impactDone && now >= impactAt && now < actionEnd) {
				impactDone = true;
				if (action == HOOKING) hookEnemies(world);
				else if (action == ROAR) roarWave(world);
				else strike(world, target);
			}
			if (now < actionEnd) return;
			finishAction();
		}
		LivingEntity target = getTarget();
		boolean hookReadyToCast = skillEnabled(HOOK) && now >= hookReady;
		if (target == null || (!hookReadyToCast && now < nextAttack) || !canProtectAgainst(target) || !hasLineOfSight(target)) return;
		if (hookReadyToCast && tryStartHook(world, target, now)) return;
		if (now < nextAttack || !inAxeStartRange(target)) return;
		ItemStack relic = activeRelic();
		int interval = Math.max(8, Math.round((relic.isEmpty() ? heroType().baseAttackIntervalTicks()
				: EchoTalentSystem1201.attackIntervalTicks(this, relic)) / attackSpeedMultiplier()));
		nextAttack = now + interval;
		start(leftNext ? LEFT : RIGHT, now, 18, 8, target, (float)heroType().baseAttackIntervalTicks() / interval);
		leftNext = !leftNext;
	}

	private boolean inAxeStartRange(LivingEntity target) {
		double reach = AXE_REACH_SCALE * Math.min(7.0, 2.5 + target.getBbWidth() * 0.5);
		return distanceToSqr(target) <= reach * reach;
	}

	@Override
	public boolean isWithinMeleeAttackRange(LivingEntity target) {
		// SmartBrain uses this check to stop approaching, including on diagonals.
		return inAxeStartRange(target) && super.isWithinMeleeAttackRange(target);
	}

	void strike(ServerLevel world, @Nullable LivingEntity target) {
		if (!isAlive()) return;
		int action = entityData.get(ACTION);
		double reachScale = action == LEAP ? 1.0 : AXE_REACH_SCALE;
		Vec3 forward = facing(entityData.get(CAST_YAW));
		boolean primaryInReach = target != null && target.isAlive() && isValidCombatEnemy(target) && canProtectAgainst(target)
				&& hasLineOfSight(target) && distanceTo(target) <= reachScale * (3.0 + target.getBbWidth() * 0.5)
				&& (!hasDirectedAction() || forward.dot(target.position().subtract(position())) >= 0);
		Vec3 swingAxis = forward.yRot((float)Math.toRadians(action == RIGHT ? -14 : 14));
		List<LivingEntity> nearby = action == LEFT || action == RIGHT
				? world.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(2.6, 0.6, 2.6),
						enemy -> enemy != target && inAxeArc(enemy, swingAxis))
				: List.of();
		resolveHits(world, primaryInReach ? target : null, nearby);
	}

	void resolveHits(ServerLevel world, @Nullable LivingEntity target, List<LivingEntity> secondary) {
		float attack = (float)getAttributeValue(Attributes.ATTACK_DAMAGE);
		float damage = entityData.get(ACTION) == LEAP ? EchoSkillScaling1201.vikingLeapDamage(attack) : attack;
		boolean active = enraged();
		int gained = target != null && damageTarget(world, target, damage, active) ? 10 : 0;
		for (LivingEntity extra : secondary) {
			if (!isAlive()) return;
			if (extra.isAlive() && damageTarget(world, extra, EchoSkillScaling1201.vikingSweepDamage(attack), active))
				gained = Math.min(30, gained + 3);
		}
		finishAttack(world, gained, active);
	}

	private void finishAttack(ServerLevel world, int gained, boolean wasEnraged) {
		if (gained <= 0 || !isAlive()) return;
		if (wasEnraged) {
			long now = world.getGameTime();
			if (hookReady > now) {
				int refundTicks = random.nextBoolean() ? 10 : 20;
				hookReady = Math.max(now, hookReady - refundTicks);
			}
			if (random.nextFloat() < 0.30F) hasteStacks = Math.min(5, hasteStacks + 1);
		}
		addRage(world, gained, true);
	}

	private boolean inAxeArc(LivingEntity enemy, Vec3 axis) {
		Vec3 offset = enemy.position().subtract(position()).multiply(1, 0, 1);
		double distance = offset.length();
		return enemy.isAlive() && distance <= AXE_REACH_SCALE * (2.35 + enemy.getBbWidth() * 0.5)
				&& axis.dot(offset) >= distance * 0.643 // 100-degree sweep
				&& isValidCombatEnemy(enemy) && canProtectAgainst(enemy) && hasLineOfSight(enemy);
	}

	private boolean damageTarget(ServerLevel world, LivingEntity target, float damage, boolean active) {
		boolean raider = skillEnabled(RAIDER);
		if (raider && target.getType().builtInRegistryHolder().is(VikingPlunder1201.RAIDER_TARGETS)) damage *= 1.5F;
		float before = target.getHealth();
		DamageSource source = damageSources().mobAttack(this);
		if (!target.hurt(source, damage)) return false;
		float dealt = before - target.getHealth();
		if (dealt <= 0 || !isAlive()) return false;
		EchoExperienceSystem1201.markParticipation(this, target);
		if (raider) {
			VikingPlunder1201.trySteal(world, this, target, source);
			if (active && random.nextFloat() < 0.30F) heal(dealt * 0.10F);
		}
		return true;
	}

	private void roarWave(ServerLevel world) {
		world.sendParticles(ModParticles1201.VIKING_RAGE_WAVE, getX(), getY() + 0.86, getZ(), 1, 0, 0, 0, 0);
		world.playSound(null, blockPosition(), net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_KNOCKBACK,
				getSoundSource(), 0.8F, 0.65F);
		for (LivingEntity enemy : world.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(3.25, 1, 3.25),
				target -> target.isAlive() && distanceToSqr(target) <= 3.25 * 3.25
						&& isValidCombatEnemy(target) && canProtectAgainst(target) && hasLineOfSight(target))) {
			Vec3 outward = enemy.position().subtract(position());
			if (outward.horizontalDistanceSqr() < 1e-6) outward = facing(yBodyRot);
			enemy.knockback(0.55, -outward.x, -outward.z);
		}
	}

	private boolean inHookSector(LivingEntity enemy, Vec3 direction, boolean locked) {
		Vec3 offset = enemy.position().subtract(position());
		double length = offset.horizontalDistance();
		return (locked || length >= 2.75) && length <= (locked ? HOOK_FOLLOW_THROUGH : HOOK_RANGE) && Math.abs(offset.y) <= 2
				&& direction.dot(offset) >= length * (locked ? 0.173648 : 0.5) // 80° or 60° on each side
				&& enemy.isAlive() && isValidCombatEnemy(enemy) && canProtectAgainst(enemy) && hasLineOfSight(enemy);
	}

	private boolean tryStartHook(ServerLevel world, LivingEntity target, long now) {
		Vec3 direction = target.position().subtract(position()).multiply(1, 0, 1).normalize();
		var candidates = world.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(HOOK_RANGE, 2, HOOK_RANGE),
				enemy -> inHookSector(enemy, direction, false));
		if (candidates.isEmpty()) return false;
		LivingEntity aim = candidates.contains(target) ? target : candidates.stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElseThrow();
		start(HOOKING, now, 34, 16, aim, enraged() ? 1.5F : 1F);
		for (LivingEntity candidate : candidates) hookTargets.add(candidate.getUUID());
		hookReady = now + HOOK_COOLDOWN_TICKS;
		return true;
	}

	private void hookEnemies(ServerLevel world) {
		Vec3 direction = facing(entityData.get(CAST_YAW));
		Vec3 front = position().add(direction.scale(1.45));
		float attack = (float)getAttributeValue(Attributes.ATTACK_DAMAGE);
		float hookDamage = EchoSkillScaling1201.vikingHookDamage(attack);
		int armorBreak = EchoSkillScaling1201.vikingArmorBreak(attack);
		boolean active = enraged();
		int hits = 0;
		for (LivingEntity enemy : world.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(HOOK_FOLLOW_THROUGH, 2, HOOK_FOLLOW_THROUGH),
				candidate -> inHookSector(candidate, direction, hookTargets.contains(candidate.getUUID())))) {
			if (!isAlive()) break;
			Vec3 start = enemy.position();
			if (start.subtract(position()).horizontalDistanceSqr() > 1.45 * 1.45) pullToHook(world, enemy, front);
			VikingControl1201.apply(enemy, empoweredHook, armorBreak);
			Vec3 path = enemy.position().subtract(start);
			// A zero-count vanilla particle packet delivers the exact displacement to the provider.
			world.sendParticles(ModParticles1201.VIKING_HOOK_BITE, start.x, start.y + enemy.getBbHeight() * 0.55,
					start.z, 0, path.x, path.y, path.z, 1);
			double reach = 0.6 + enemy.getBbWidth() * 0.5;
			boolean inHand = enemy.position().subtract(position()).horizontalDistanceSqr() <= 1.45 * 1.45;
			if (enemy.isAlive() && (inHand || enemy.position().subtract(front).horizontalDistanceSqr() <= reach * reach)
					&& hasLineOfSight(enemy) && damageTarget(world, enemy, hookDamage, active)) hits++;
			// Hold the landing point through the hit's normal knockback.
			enemy.setDeltaMovement(Vec3.ZERO);
		}
		if (hits > 0) finishAttack(world, Math.min(30, 10 + (hits - 1) * 3), active);
	}

	private void pullToHook(ServerLevel world, LivingEntity enemy, Vec3 front) {
		enemy.move(MoverType.SELF, front.subtract(enemy.position()).multiply(1, 0, 1));
		Vec3 remaining = front.subtract(enemy.position()).multiply(1, 0, 1);
		if (remaining.lengthSqr() < 1.0E-8 || enemy.getY() >= front.y) return;

		// Find the actual top face under the intended landing point (including partial blocks).
		// Vanilla samples 0.1% into the ray for inside hits; begin above that margin.
		var floor = world.clip(new ClipContext(front.add(0, 0.01, 0),
				new Vec3(front.x, enemy.getY(), front.z), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, enemy));
		if (floor.getType() != HitResult.Type.BLOCK || floor.isInside() || floor.getDirection() != Direction.UP) return;
		double lift = floor.getLocation().y - enemy.getY();
		if (lift <= 0 || lift > 2 || floor.getLocation().y > front.y + 1.0E-6) return;

		// Check both legs before lifting so a low ceiling or blocked landing leaves the mob at the lip.
		AABB bounds = enemy.getBoundingBox();
		Vec3 up = new Vec3(0, lift, 0);
		if (!world.noCollision(enemy, bounds.expandTowards(up))) return;
		AABB raised = bounds.move(up);
		Vec3 clear = Entity.collideBoundingBox(enemy, remaining, raised, world,
				world.getEntityCollisions(enemy, raised.expandTowards(remaining)));
		if (clear.distanceToSqr(remaining) > 1.0E-12) return;
		enemy.move(MoverType.SELF, up);
		if (Math.abs(enemy.getY() - floor.getLocation().y) < 1.0E-6) enemy.move(MoverType.SELF, remaining);
	}

	@Override
	protected float getDamageAfterMagicAbsorb(DamageSource source, float damage) {
		float result = super.getDamageAfterMagicAbsorb(source, damage);
		if (!skillEnabled(SHIP)) return result;
		Vec3 origin = source.getSourcePosition();
		Vec3 incoming = origin == null ? Vec3.ZERO : origin.subtract(position()).multiply(1, 0, 1);
		if (source.getDirectEntity() instanceof Projectile shot && shot.getDeltaMovement().horizontalDistanceSqr() > 1E-6)
			incoming = shot.getDeltaMovement().reverse().multiply(1, 0, 1);
		if (facing(yBodyRot).dot(incoming) >= -1E-6) return result;
		return result * (enraged() || source.is(DamageTypeTags.IS_PROJECTILE) || source.getDirectEntity() instanceof Projectile ? 0.50F : 0.75F);
	}

	@Override
	public boolean hurt(DamageSource source, float damage) {
		if (!(level() instanceof ServerLevel world)) return super.hurt(source, damage);
		if (entityData.get(ACTION) == ROAR && world.getGameTime() < actionEnd
				&& !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
		Entity attacker = source.getEntity();
		LivingEntity owner = getOwner();
		if (owner != null && (attacker == owner || attacker instanceof EchoWarriorEntity1201 other && other.getOwner() == owner)) return false;
		float before = getHealth();
		boolean hit = super.hurt(source, damage);
		if (hit && isAlive() && before > getHealth()) {
			long now = world.getGameTime();
			LivingEntity enemy = attacker instanceof LivingEntity living ? living : null;
			visualBehavior.onHurt(now, enemy);
			if (canProtectAgainst(enemy)) creeperTargeting.authorizeReactive(this, enemy, now);
			addRage(world, 5, false);
			if (skillEnabled(RUSH) && now >= rushReady) {
				if (!enraged()) {
					rushSpeedEnds = now + EchoSkillScaling1201.VIKING_RUSH_DURATION_TICKS;
					updateRushSpeed(now);
					rushReady = now + RUSH_COOLDOWN_TICKS;
				} else if (!busy() && enemy != null && canProtectAgainst(enemy) && hasLineOfSight(enemy)
						&& onGround() && tryLeap(world, enemy, now)) rushReady = now + RUSH_COOLDOWN_TICKS;
			}
		}
		reflectModuleMeleeDamage(world, source, before);
		return hit;
	}

	void updateRushSpeed(long now) {
		var movement = getAttribute(Attributes.MOVEMENT_SPEED);
		long remaining = rushSpeedEnds - now;
		if (remaining <= 0 || !skillEnabled(RUSH)) {
			rushSpeedEnds = 0;
			movement.removeModifier(com.yuriscat.echowarrior.compat.LegacyAttributes1201.id(BLOOD_RUSH_SPEED));
			return;
		}
		movement.removeModifier(com.yuriscat.echowarrior.compat.LegacyAttributes1201.id(BLOOD_RUSH_SPEED));
		movement.addTransientModifier(com.yuriscat.echowarrior.compat.LegacyAttributes1201.create(BLOOD_RUSH_SPEED, EchoSkillScaling1201.vikingRushSpeedBonus(remaining),
				AttributeModifier.Operation.MULTIPLY_TOTAL));
	}

	private boolean tryLeap(ServerLevel world, LivingEntity enemy, long now) {
		Vec3 towards = enemy.position().subtract(position()).multiply(1, 0, 1);
		double distance = towards.length();
		if (distance < 4 || distance > 10 || Math.abs(enemy.getY() - getY()) > 3) return false;
		Vec3 end = enemy.position().subtract(towards.normalize().scale(1.35));
		var floor = net.minecraft.core.BlockPos.containing(end.add(0, -0.05, 0));
		if (!world.getBlockState(floor).isFaceSturdy(world, floor, net.minecraft.core.Direction.UP)
				|| !world.getFluidState(floor.above()).isEmpty() || world.getBlockState(floor.above()).is(net.minecraft.tags.BlockTags.FIRE)
				|| world.getBlockState(floor).is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)) return false;
		leapStart = position();
		leapEnd = end;
		for (int step = 1; step <= 16; step++) {
			if (!world.noCollision(this, getBoundingBox().move(arc(step / 16.0).subtract(position())))) return false;
		}
		leapAt = now;
		start(LEAP, now, 25, 16, enemy, 1F);
		return true;
	}

	private Vec3 arc(double t) { return leapStart.lerp(leapEnd, t).add(0, 5.6 * t * (1-t), 0); }

	private boolean advanceLeap(ServerLevel world, long now) {
		Vec3 next = arc(Mth.clamp((now - leapAt) / 16.0, 0.0, 1.0));
		Vec3 step = next.subtract(position());
		if (!world.noCollision(this, getBoundingBox().move(step))) return false;
		move(MoverType.SELF, step);
		setDeltaMovement(Vec3.ZERO);
		fallDistance = 0;
		return position().distanceToSqr(next) < 0.03;
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<VikingBerserkerEchoEntity1201>(this, "movement", 3,
				test -> test.setAndContinue(!busy() && test.isMoving() ? WALK : REST)));
		controllers.add(new ActionController(this, test -> {
			test.getController().setAnimationSpeed(this.entityData.get(SPEED));
			int action = this.entityData.get(ACTION);
			return action == IDLE ? PlayState.STOP : test.setAndContinue(ACTION_CLIPS[action]);
		}));
	}

	/** Gecko 4 measures clips in ticks. Expose the actual action playhead to the blade ribbon. */
	public static final class ActionController extends AnimationController<VikingBerserkerEchoEntity1201> {
		private double clipTicks;
		private ActionController(VikingBerserkerEchoEntity1201 entity, AnimationStateHandler<VikingBerserkerEchoEntity1201> handler) {
			super(entity, "action", 0, handler);
		}
		@Override protected double adjustTick(double tick) { return clipTicks = super.adjustTick(tick); }
		public double clipSeconds() { return clipTicks / 20.0; }
	}

	@Override public void recallTo(Player player) {
		finishAction();
		EchoSafeTeleport1201.teleportBesideOwner(this, player);
	}

	@Override public void dismiss() {
        if (isRemoved()) return;
        if (level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.SOUL, getX(), getY() + 1, getZ(), 24, 0.35, 0.7, 0.35, 0.02);
            level.playSound(null, blockPosition(), net.minecraft.sounds.SoundEvents.SOUL_ESCAPE, net.minecraft.sounds.SoundSource.PLAYERS, 0.7F, 0.75F);
        }
        discard();
    }

	@Override public void writeMigrationState(CompoundTag tag) {
		tag.putInt("Rage", rage());
		tag.putBoolean("Enraged", enraged());
		tag.putInt("HasteStacks", hasteStacks);
		tag.putLong("NextDecay", nextDecay);
		tag.putLong("HookReady", hookReady);
		tag.putLong("RushReady", rushReady);
		tag.putLong("RushSpeedEnds", rushSpeedEnds);
		tag.putLong("NextAttack", Math.max(nextAttack, actionEnd));
		if (entityData.get(ACTION) == ROAR) {
			tag.putLong("BlessingEnds", actionEnd);
			tag.putLong("BlessingWaveAt", impactAt);
			tag.putBoolean("BlessingWaveSent", impactDone);
		}
	}

	@Override public void readMigrationState(CompoundTag tag) {
		int rage = Mth.clamp(tag.getInt("Rage"), 0, 100);
		entityData.set(RAGE_AMOUNT, rage);
		this.entityData.set(ENRAGED, rage > 0 && tag.getBoolean("Enraged"));
		hasteStacks = enraged() ? Mth.clamp(tag.getInt("HasteStacks"), 0, 5) : 0;
		nextDecay = tag.getLong("NextDecay");
		hookReady = tag.getLong("HookReady");
		rushReady = tag.getLong("RushReady");
		nextAttack = tag.getLong("NextAttack");
		long now = level().getGameTime();
		rushSpeedEnds = tag.getLong("RushSpeedEnds");
		updateRushSpeed(now);
		long blessingEnds = tag.getLong("BlessingEnds");
		if (enraged() && blessingEnds > now && blessingEnds <= now + 20) {
			entityData.set(ACTION, ROAR);
			entityData.set(SPEED, 1F);
			actionEnd = blessingEnds;
			impactAt = (tag.contains("BlessingWaveAt") ? tag.getLong("BlessingWaveAt") : blessingEnds - 12);
			impactDone = tag.getBoolean("BlessingWaveSent") || impactAt < now;
		}
	}
	public VikingBerserkerEchoEntity1201(EntityType<? extends VikingBerserkerEchoEntity1201> type, Level level) {
		super(type, level);
		this.setPersistenceRequired();
	}

    @Override
    protected float getStandingEyeHeight(net.minecraft.world.entity.Pose pose, net.minecraft.world.entity.EntityDimensions size) {
        return 1.60F;
    }

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, EchoHeroType1201.VIKING_BERSERKER.baseMaximumHealth())
				.add(Attributes.ARMOR, EchoHeroType1201.VIKING_BERSERKER.baseArmor())
				.add(Attributes.ATTACK_DAMAGE, EchoHeroType1201.VIKING_BERSERKER.baseAttackDamage())
				.add(Attributes.MOVEMENT_SPEED, EchoHeroType1201.VIKING_BERSERKER.baseMovementSpeed())
				.add(Attributes.FOLLOW_RANGE, 32.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, EchoHeroType1201.VIKING_BERSERKER.baseKnockbackResistance());
	}

	@Override
	protected void defineSynchedData() {
		super.defineSynchedData();
		this.entityData.define(ATTENTION_X, 0.0F);
		this.entityData.define(ENRAGED, false);
		this.entityData.define(ACTION, 0);
		this.entityData.define(SPEED, 1.0F);
		this.entityData.define(CAST_YAW, 0F);
		this.entityData.define(RAGE_AMOUNT, 0);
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
	public List<? extends ExtendedSensor<? extends VikingBerserkerEchoEntity1201>> getSensors() {
		return List.of(new NearbyLivingEntitySensor<>());
	}

	@Override
	public BrainActivityGroup<? extends VikingBerserkerEchoEntity1201> getCoreTasks() {
		return BrainActivityGroup.coreTasks(new MoveToWalkTarget<>());
	}

	@Override
	public BrainActivityGroup<? extends VikingBerserkerEchoEntity1201> getIdleTasks() {
		return BrainActivityGroup.idleTasks(new EchoFollowOwner1201<VikingBerserkerEchoEntity1201>());
	}

	@Override
	public BrainActivityGroup<? extends VikingBerserkerEchoEntity1201> getFightTasks() {
		return BrainActivityGroup.fightTasks(
				new InvalidateAttackTarget<VikingBerserkerEchoEntity1201>(),
				new SetWalkTargetToAttackTarget<VikingBerserkerEchoEntity1201>()
						.speedMod(1.0F)
						.closeEnoughDist((entity, target) -> 0)
		);
	}

	private @Nullable LivingEntity selectProtectiveTarget(LivingEntity owner) {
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

	private void applySelectedCombatTarget(@Nullable LivingEntity target) {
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

	private boolean canProtectAgainst(@Nullable LivingEntity target) {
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
		if (target instanceof EchoWarriorEntity1201 echo && owner != null && owner == echo.getOwner()) return false;
		if (target instanceof OwnableEntity ownable && owner != null && ownable.getOwner() == owner) return false;
		return super.canAttack(target);
	}

	@Override
	public boolean isAlliedTo(Entity other) {
		LivingEntity owner = this.getOwner();
		if (other == owner) return true;
		if (other instanceof EchoWarriorEntity1201 echo && owner != null && owner == echo.getOwner()) return true;
		return owner != null && owner.isAlliedTo(other) || super.isAlliedTo(other);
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

	@Override
	public boolean canBreatheUnderwater() {
		return true;
	}

	private void tickNaturalHealing(ServerLevel level, ItemStack relic) {
		long now = level.getGameTime();
		if (this.getHealth() >= this.getMaxHealth() || this.getTarget() != null || busy()
				|| this.tickCount - this.getLastHurtByMobTimestamp() < 100 || now - this.lastNaturalHealAt < 40L) return;
		if (this.summonerUuid == null || !EchoBindingSystem1201.tryNaturalHealing(level, this.summonerUuid, this, relic)) return;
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
		if (relic.isEmpty()) return;
		String relicId = EchoRelicState1201.relicId(relic);
		if (!relicId.isEmpty() && (relicIdentity == null || !relicId.equals(relicIdentity.toString()))) {
			try { relicIdentity = UUID.fromString(relicId); }
			catch (IllegalArgumentException invalidId) { relicIdentity = null; }
		}
		EchoRelicState1201.ActivityMode previousActivity = this.activityMode;
		EchoRelicState1201.AssistMode previousAssist = this.assistMode;
		EchoRelicState1201.AlertMode previousAlert = this.alertMode;

		this.activityMode = EchoRelicState1201.activityMode(relic);
		this.alertMode = EchoRelicState1201.alertMode(relic);
		this.assistMode = EchoRelicState1201.assistMode(relic);
		this.enabledSkills = EchoRelicState1201.enabledSkills(relic);
		if (!skillEnabled(RAGE)) clearRage();
		if (!skillEnabled(RUSH) && rushSpeedEnds != 0) updateRushSpeed(level().getGameTime());
		if (previousActivity != this.activityMode || previousAlert != this.alertMode || previousAssist != this.assistMode || resetAnchor) {
			this.setTarget(null);
			this.targetVisibility.clear();
			BrainUtils.clearMemory(this, net.minecraft.world.entity.ai.memory.MemoryModuleType.ATTACK_TARGET);
		}
		if (previousActivity != this.activityMode || resetAnchor) EchoActivityMovement1201.reset(this);
		if (resetAnchor || this.activityAnchor == Vec3.ZERO) this.activityAnchor = this.position();
		this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(EchoRelicState1201.maximumHealth(relic));
		this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(EchoRelicState1201.attackDamage(relic));
		this.getAttribute(Attributes.ARMOR).setBaseValue(EchoRelicState1201.armor(relic));
		this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(EchoRelicState1201.movementSpeed(relic));
		this.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(EchoRelicState1201.knockbackResistance(relic));
		this.applyModuleState();
		if (this.getHealth() > this.getMaxHealth()) this.setHealth(this.getMaxHealth());
	}

	@Override public LivingEntity livingEntity() { return this; }
	@Override public EchoHeroType1201 heroType() { return EchoHeroType1201.VIKING_BERSERKER; }
	@Override public boolean shouldFollowOwner() { return this.activityMode == EchoRelicState1201.ActivityMode.FOLLOW && !busy(); }
	@Override public boolean isFollowMovementSuppressed() { return busy() || this.visualBehavior.ownsMovement(); }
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
	public void addAdditionalSaveData(CompoundTag output) {
		super.addAdditionalSaveData(output);
		if (this.ownerUuid != null) output.putUUID("EchoOwner", this.ownerUuid);
		if (this.summonerUuid != null) output.putString("SummonerUuid", this.summonerUuid.toString());
		output.putLong("BindingGeneration", this.bindingGeneration);
		output.putInt("ActivityMode", this.activityMode.ordinal());
		output.putInt("AssistMode", this.assistMode.ordinal());
		output.putInt("AlertMode", this.alertMode.ordinal());
		output.putInt("EnabledSkills", this.enabledSkills);
		output.putDouble("ActivityAnchorX", this.activityAnchor.x);
		output.putDouble("ActivityAnchorY", this.activityAnchor.y);
		output.putDouble("ActivityAnchorZ", this.activityAnchor.z);
		output.putLong("LastNaturalHealAt", this.lastNaturalHealAt);
		CompoundTag combat = new CompoundTag();
		writeMigrationState(combat);
		output.put("VikingCombat", combat);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag input) {
		super.readAdditionalSaveData(input);
		this.ownerUuid = input.hasUUID("EchoOwner") ? input.getUUID("EchoOwner") : null;
		try { this.summonerUuid = UUID.fromString(input.getString("SummonerUuid")); }
		catch (IllegalArgumentException ignored) { this.summonerUuid = null; }
		this.bindingGeneration = input.getLong("BindingGeneration");
		this.activityMode = EchoRelicState1201.ActivityMode.byOrdinal(input.getInt("ActivityMode"));
		this.assistMode = EchoRelicState1201.AssistMode.byOrdinal((input.contains("AssistMode") ? input.getInt("AssistMode") : 1));
		this.alertMode = EchoRelicState1201.AlertMode.byOrdinal((input.contains("AlertMode") ? input.getInt("AlertMode") : 1));
		this.enabledSkills = (input.contains("EnabledSkills") ? input.getInt("EnabledSkills") : EchoHeroType1201.VIKING_BERSERKER.allSkillsEnabledMask());
		this.activityAnchor = new Vec3((input.contains("ActivityAnchorX") ? input.getDouble("ActivityAnchorX") : this.getX()),
			(input.contains("ActivityAnchorY") ? input.getDouble("ActivityAnchorY") : this.getY()), (input.contains("ActivityAnchorZ") ? input.getDouble("ActivityAnchorZ") : this.getZ()));
		this.lastNaturalHealAt = input.getLong("LastNaturalHealAt");
		if (input.contains("VikingCombat")) readMigrationState(input.getCompound("VikingCombat"));
	}

	@Override protected boolean shouldDropLoot() { return false; }
	@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return this.animationCache; }

	private static Vec3 facing(float yaw) {
		double radians = Math.toRadians(yaw);
		return new Vec3(-Math.sin(radians), 0.0, Math.cos(radians));
	}

	private static float yawToward(double fromX, double fromZ, double targetX, double targetZ) {
		return (float)(Math.atan2(targetZ - fromZ, targetX - fromX) * 180.0 / Math.PI) - 90.0F;
	}

}
