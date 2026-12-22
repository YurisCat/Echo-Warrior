package com.yuriscat.echowarrior.client;

import com.geckolib.constant.DataTickets;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.RenderPassInfo;
import com.yuriscat.echowarrior.EchoWarrior;
import com.yuriscat.echowarrior.ModEntities;
import com.yuriscat.echowarrior.entity.VikingBerserkerEchoEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

public final class VikingBerserkerEchoRenderer extends GeoEntityRenderer<VikingBerserkerEchoEntity, EntityRenderState> {
	private static final float EYE_YAW_LIMIT = 34.0F;
	private static final float EYE_PITCH_LIMIT = 24.0F;
	private static final float LOCOMOTION_HEAD_YAW_LIMIT = 15.0F;
	private static final float LOCOMOTION_EYE_YAW_LIMIT = 10.0F;
	private static final float MAX_EYE_X = 0.82F;
	private static final float MAX_EYE_Y = 0.46F;
	private static final float FULL_IDLE_PARENT_COMPENSATION_DEGREES = 3.0F;
	private static final float NO_PARENT_COMPENSATION_DEGREES = 8.0F;
	private static final DataTicket<Integer> ENTITY_ID = DataTickets.create("echo_warrior_viking_entity_id", Integer.class);
	private static final DataTicket<Vec3> ENTITY_POSITION = DataTickets.create("echo_warrior_viking_entity_position", Vec3.class);
	private static final DataTicket<Vec3> ATTENTION_POINT = DataTickets.create("echo_warrior_viking_attention_point", Vec3.class);
	private static final DataTicket<Vec3> EYE_ATTENTION_POINT = DataTickets.create("echo_warrior_viking_eye_attention_point", Vec3.class);
	private static final DataTicket<Float> BODY_YAW = DataTickets.create("echo_warrior_viking_body_yaw", Float.class);
	private static final DataTicket<Byte> REACTION = DataTickets.create("echo_warrior_viking_reaction", Byte.class);
	private static final DataTicket<Long> GAME_TIME = DataTickets.create("echo_warrior_viking_game_time", Long.class);
	private static final DataTicket<Long> BLINK_START = DataTickets.create("echo_warrior_viking_blink_start", Long.class);
	private static final DataTicket<Byte> BLINK_COUNT = DataTickets.create("echo_warrior_viking_blink_count", Byte.class);
	private static final DataTicket<Byte> CURIOUS_TILT = DataTickets.create("echo_warrior_viking_curious_tilt", Byte.class);
	private static final DataTicket<Integer> VISUAL_SEQUENCE = DataTickets.create("echo_warrior_viking_visual_sequence", Integer.class);
	private static final DataTicket<Long> ATTENTION_STARTED_AT = DataTickets.create("echo_warrior_viking_attention_started_at", Long.class);
	private static final DataTicket<Long> CAUGHT_REACTION_START = DataTickets.create("echo_warrior_viking_caught_reaction_start", Long.class);
	private static final DataTicket<Boolean> ENRAGED = DataTickets.create("echo_warrior_viking_enraged", Boolean.class);
	static final DataTicket<Boolean> IN_WORLD = DataTickets.create("echo_warrior_viking_in_world", Boolean.class);
	private final Map<Integer, VisualState> visualStates = new HashMap<>();
	private ClientLevel visualLevel;
	private final EchoGearTextures gearTextures = new EchoGearTextures();

	public VikingBerserkerEchoRenderer(EntityRendererProvider.Context context) {
		super(context, new com.geckolib.model.DefaultedEntityGeoModel<VikingBerserkerEchoEntity>(ModEntities.VIKING_BERSERKER_ECHO) {
			@Override public net.minecraft.resources.Identifier getTextureResource(com.geckolib.renderer.base.GeoRenderState state) {
				return EchoGearTextures.texture(state, state.getOrDefaultGeckolibData(ENRAGED, false)
						? EchoWarrior.id("textures/entity/viking_berserker_echo_enraged.png") : super.getTextureResource(state));
			}
		});
		this.shadowRadius = 0.5F;
		this.shadowStrength = 0.75F;
		withRenderLayer(new VikingAxeSweepLayer(this));
	}

	@Override
	public void captureDefaultRenderState(
			VikingBerserkerEchoEntity entity,
			Void relatedObject,
			EntityRenderState renderState,
			float partialTick
	) {
		super.captureDefaultRenderState(entity, relatedObject, renderState, partialTick);
		gearTextures.capture(entity, renderState, entity.enraged());
		renderState.addGeckolibData(ENTITY_ID, entity.getId());
		renderState.addGeckolibData(ENTITY_POSITION, new Vec3(
				Mth.lerp(partialTick, entity.xo, entity.getX()),
				Mth.lerp(partialTick, entity.yo, entity.getY()) + entity.getEyeHeight(),
				Mth.lerp(partialTick, entity.zo, entity.getZ())
		));
		float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
		Vec3 aim = entity.getEyePosition(partialTick).add(Vec3.directionFromRotation(0, bodyYaw).scale(4));
		renderState.addGeckolibData(ATTENTION_POINT, entity.hasDirectedAction() ? aim : entity.getSyncedAttentionPoint());
		renderState.addGeckolibData(EYE_ATTENTION_POINT, entity.hasDirectedAction() ? aim : entity.getSyncedEyeAttentionPoint());
		renderState.addGeckolibData(BODY_YAW, bodyYaw);
		renderState.addGeckolibData(REACTION, entity.getVisualReaction());
		renderState.addGeckolibData(GAME_TIME, entity.level().getGameTime());
		renderState.addGeckolibData(BLINK_START, entity.getBlinkStart());
		renderState.addGeckolibData(BLINK_COUNT, entity.getBlinkCount());
		renderState.addGeckolibData(CURIOUS_TILT, entity.getCuriousTilt());
		renderState.addGeckolibData(VISUAL_SEQUENCE, entity.getVisualSequence());
		renderState.addGeckolibData(ATTENTION_STARTED_AT, entity.getAttentionStartedAt());
		renderState.addGeckolibData(CAUGHT_REACTION_START, entity.getCaughtReactionStart());
		renderState.addGeckolibData(ENRAGED, entity.enraged());
		renderState.addGeckolibData(IN_WORLD, entity.level().getEntity(entity.getId()) == entity && !entity.isInvisible());
	}

	@Override
	public void adjustModelBonesForRender(RenderPassInfo<EntityRenderState> renderPass, BoneSnapshots snapshots) {
		super.adjustModelBonesForRender(renderPass, snapshots);

		int entityId = renderPass.getGeckolibData(ENTITY_ID);
		Vec3 entityPosition = renderPass.getGeckolibData(ENTITY_POSITION);
		Vec3 attentionPoint = renderPass.getGeckolibData(ATTENTION_POINT);
		Vec3 eyeAttentionPoint = renderPass.getGeckolibData(EYE_ATTENTION_POINT);
		float bodyYaw = renderPass.getGeckolibData(BODY_YAW);
		byte reaction = renderPass.getGeckolibData(REACTION);
		long gameTime = renderPass.getGeckolibData(GAME_TIME);
		float partialTick = renderPass.renderState().getPartialTick();
		int sequence = renderPass.getGeckolibData(VISUAL_SEQUENCE);
		float attentionAge = gameTime + partialTick - renderPass.getGeckolibData(ATTENTION_STARTED_AT);
		float caughtReactionAge = gameTime + partialTick - renderPass.getGeckolibData(CAUGHT_REACTION_START);

		if (visualLevel != Minecraft.getInstance().level) {
			visualLevel = Minecraft.getInstance().level;
			visualStates.clear();
		}
		if (this.visualStates.size() > 256 && !this.visualStates.containsKey(entityId)) this.visualStates.clear();
		VisualState state = this.visualStates.computeIfAbsent(entityId, ignored -> new VisualState());
		float age = renderPass.renderState().ageInTicks;
		float deltaTicks = state.lastAge < 0.0F ? 1.0F : Mth.clamp(age - state.lastAge, 0.0F, 1.0F);
		state.lastAge = age;

		Vec3 headDelta = attentionPoint.subtract(entityPosition);
		double headHorizontal = Math.sqrt(headDelta.x * headDelta.x + headDelta.z * headDelta.z);
		boolean locomotionGaze = reaction == VikingBerserkerEchoEntity.VISUAL_LOCOMOTION;
		float headYawLimit = locomotionGaze ? LOCOMOTION_HEAD_YAW_LIMIT : 75.0F;
		float desiredHeadWorldYaw = headHorizontal < 1.0E-4 ? bodyYaw : worldYawToward(headDelta);
		float desiredHeadYaw = Mth.clamp(Mth.wrapDegrees(desiredHeadWorldYaw - bodyYaw), -headYawLimit, headYawLimit);
		float desiredHeadPitch = headHorizontal < 1.0E-4 ? 0.0F
				: Mth.clamp(worldPitchToward(headDelta, headHorizontal), -35.0F, 40.0F);
		float desiredTilt = reaction == VikingBerserkerEchoEntity.VISUAL_CURIOUS
				? renderPass.getGeckolibData(CURIOUS_TILT) * 10.0F : 0.0F;

		float headResponsiveness;
		if (reaction == VikingBerserkerEchoEntity.VISUAL_STARTLED
				|| reaction == VikingBerserkerEchoEntity.VISUAL_HURT) {
			headResponsiveness = 0.55F;
		} else if (reaction == VikingBerserkerEchoEntity.VISUAL_CAUGHT) {
			headResponsiveness = 0.36F;
		} else if (reaction == VikingBerserkerEchoEntity.VISUAL_MUTUAL_GAZE) {
			headResponsiveness = attentionAge < 2.0F ? 0.0F : 0.24F;
		} else if (locomotionGaze) {
			headResponsiveness = 0.28F;
		} else {
			headResponsiveness = 0.18F;
		}
		state.headYaw = approach(state.headYaw, desiredHeadYaw, headResponsiveness, deltaTicks);
		state.headPitch = approach(state.headPitch, desiredHeadPitch, headResponsiveness, deltaTicks);
		state.headTilt = approach(state.headTilt, desiredTilt, 0.16F, deltaTicks);

		Vec3 eyeDelta = eyeAttentionPoint.subtract(entityPosition);
		double eyeHorizontal = Math.sqrt(eyeDelta.x * eyeDelta.x + eyeDelta.z * eyeDelta.z);
		float desiredEyeWorldYaw = eyeHorizontal < 1.0E-4 ? desiredHeadWorldYaw : worldYawToward(eyeDelta);
		float desiredEyeWorldPitch = eyeHorizontal < 1.0E-4 ? desiredHeadPitch : worldPitchToward(eyeDelta, eyeHorizontal);
		float eyeYawLimit = locomotionGaze ? LOCOMOTION_EYE_YAW_LIMIT : EYE_YAW_LIMIT;
		float eyeTargetYaw = Mth.clamp(Mth.wrapDegrees(desiredEyeWorldYaw - bodyYaw - state.headYaw), -eyeYawLimit, eyeYawLimit);
		float eyeTargetPitch = Mth.clamp(desiredEyeWorldPitch - state.headPitch, -EYE_PITCH_LIMIT, EYE_PITCH_LIMIT);
		float unrolledEyeX = -eyeTargetYaw / EYE_YAW_LIMIT * MAX_EYE_X;
		float unrolledEyeY = -eyeTargetPitch / EYE_PITCH_LIMIT * MAX_EYE_Y;
		float tiltRadians = toRadians(state.headTilt);
		float tiltCos = Mth.cos(tiltRadians);
		float tiltSin = Mth.sin(tiltRadians);
		float desiredEyeX = unrolledEyeX * tiltCos + unrolledEyeY * tiltSin;
		float desiredEyeY = -unrolledEyeX * tiltSin + unrolledEyeY * tiltCos;
		float eyeResponsiveness = reaction == VikingBerserkerEchoEntity.VISUAL_STARTLED
				|| reaction == VikingBerserkerEchoEntity.VISUAL_HURT ? 0.92F
				: reaction == VikingBerserkerEchoEntity.VISUAL_CAUGHT ? 0.9F
				: reaction == VikingBerserkerEchoEntity.VISUAL_MUTUAL_GAZE ? 0.82F : 0.58F;
		state.eyeX = approach(state.eyeX, desiredEyeX, eyeResponsiveness, deltaTicks);
		state.eyeY = approach(state.eyeY, desiredEyeY, eyeResponsiveness, deltaTicks);

		float desiredPupilScale = switch (reaction) {
			case VikingBerserkerEchoEntity.VISUAL_HURT -> 0.6F;
			case VikingBerserkerEchoEntity.VISUAL_STARTLED -> 0.48F;
			case VikingBerserkerEchoEntity.VISUAL_CAUGHT -> Mth.lerp(
					Mth.clamp((caughtReactionAge - 3.0F) / 7.0F, 0.0F, 1.0F), 0.8F, 1.0F);
			default -> 1.0F;
		};
		state.pupilScale = approach(state.pupilScale, desiredPupilScale,
				desiredPupilScale < state.pupilScale ? 0.8F : 0.18F, deltaTicks);

		float convergence = eyeHorizontal < 3.0 && eyeHorizontal > 0.1
				? (float)((3.0 - eyeHorizontal) / 3.0) * 0.09F : 0.0F;
		float blink = reaction == VikingBerserkerEchoEntity.VISUAL_STARTLED ? 0.0F
				: reaction == VikingBerserkerEchoEntity.VISUAL_HURT
						? calculateHurtBlink(gameTime + partialTick, renderPass.getGeckolibData(BLINK_START))
						: calculateBlink(gameTime + partialTick, renderPass.getGeckolibData(BLINK_START),
						renderPass.getGeckolibData(BLINK_COUNT));

		float inheritedRotX = snapshots.get("Main").map(bone -> bone.getRotX()).orElse(0.0F)
				+ snapshots.get("Body").map(bone -> bone.getRotX()).orElse(0.0F)
				+ snapshots.get("Upper_Body2").map(bone -> bone.getRotX()).orElse(0.0F);
		float inheritedRotY = snapshots.get("Main").map(bone -> bone.getRotY()).orElse(0.0F)
				+ snapshots.get("Body").map(bone -> bone.getRotY()).orElse(0.0F)
				+ snapshots.get("Upper_Body2").map(bone -> bone.getRotY()).orElse(0.0F);
		float inheritedRotZ = snapshots.get("Main").map(bone -> bone.getRotZ()).orElse(0.0F)
				+ snapshots.get("Body").map(bone -> bone.getRotZ()).orElse(0.0F)
				+ snapshots.get("Upper_Body2").map(bone -> bone.getRotZ()).orElse(0.0F);
		float inheritedMagnitude = Math.max(Math.abs(inheritedRotX), Math.max(Math.abs(inheritedRotY), Math.abs(inheritedRotZ)));
		float inheritedMagnitudeDegrees = inheritedMagnitude * Mth.RAD_TO_DEG;
		float parentCompensation = 1.0F - (float)Mth.smoothstep(Mth.clamp(
				(inheritedMagnitudeDegrees - FULL_IDLE_PARENT_COMPENSATION_DEGREES)
						/ (NO_PARENT_COMPENSATION_DEGREES - FULL_IDLE_PARENT_COMPENSATION_DEGREES), 0.0F, 1.0F));

		snapshots.ifPresent("Head", bone -> bone.setRotation(
				bone.getRotX() + toRadians(-state.headPitch) - inheritedRotX * parentCompensation,
				bone.getRotY() + toRadians(-state.headYaw) - inheritedRotY * parentCompensation,
				bone.getRotZ() + toRadians(state.headTilt) - inheritedRotZ * parentCompensation));
		snapshots.ifPresent("Eyes_Left", bone -> bone
				.setTranslation(state.eyeX - convergence, state.eyeY, 0.0F)
				.setScale(state.pupilScale, state.pupilScale, 1.0F));
		snapshots.ifPresent("Eyes_Right", bone -> bone
				.setTranslation(state.eyeX + convergence, state.eyeY, 0.0F)
				.setScale(state.pupilScale, state.pupilScale, 1.0F));
		snapshots.ifPresent("Eyebrow", bone -> bone.setTranslation(0.0F, -2.0F * blink, 0.0F));

		if (state.lastSequence != sequence) {
			state.lastSequence = sequence;
			state.lastAge = age;
		}
		if (renderPass.getGeckolibData(ENRAGED) && renderPass.getGeckolibData(IN_WORLD) && blink < 0.85F) {
			addEyeTrace(renderPass, state.left, "Eyes_Left_Glow", gameTime);
			addEyeTrace(renderPass, state.right, "Eyes_Right_Glow", gameTime);
		} else {
			state.left.previous = null;
			state.right.previous = null;
		}
	}

	private static void addEyeTrace(RenderPassInfo<EntityRenderState> pass, Trace trace, String bone, long tick) {
		var client = Minecraft.getInstance();
		if (trace.tick == tick || client.isPaused() || client.level == null) return;
		pass.addBonePositionListener(bone, (point, modelPosition, localPosition) -> {
			if (point == null || trace.tick == tick || client.gameRenderer.getMainCamera().position().distanceToSqr(point) > 1024) return;
			Vec3 start = trace.previous;
			if (trace.tick != tick - 1 || start == null || start.distanceToSqr(point) > 2.25) start = point;
			trace.tick = tick;
			trace.previous = point;
			int count = Math.clamp((int)Math.ceil(start.distanceTo(point) / 0.045), 1, 8);
			for (int i = 1; i <= count; i++) {
				Vec3 pos = start.lerp(point, (double)i / count);
				var spark = client.particleEngine.createParticle(ParticleTypes.GLOW, pos.x, pos.y, pos.z, 0, 0, 0);
				if (spark instanceof net.minecraft.client.particle.SingleQuadParticle pixel) {
					pixel.setColor(1F, 0.055F, 0.08F);
					pixel.setLifetime(4);
					pixel.setParticleSpeed(0, 0, 0);
					pixel.scale(0.32F);
				}
			}
		});
	}

	private static final class Trace {
		long tick = Long.MIN_VALUE;
		Vec3 previous;
	}

	private static float calculateBlink(float now, long blinkStart, byte blinkCount) {
		if (blinkCount <= 0) return 0.0F;
		float result = blinkPulse(now - blinkStart);
		if (blinkCount > 1) result = Math.max(result, blinkPulse(now - blinkStart - 4.0F));
		return result;
	}

	private static float blinkPulse(float elapsed) {
		if (elapsed < 0.0F || elapsed > 3.0F) return 0.0F;
		return Mth.sin(elapsed / 3.0F * (float)Math.PI);
	}

	private static float calculateHurtBlink(float now, long blinkStart) {
		float elapsed = now - blinkStart;
		if (elapsed < 0.0F || elapsed > 6.0F) return 0.0F;
		if (elapsed <= 1.6F) return elapsed / 1.6F;
		if (elapsed <= 2.2F) return 1.0F;
		return 1.0F - (elapsed - 2.2F) / 3.8F;
	}

	private static float approach(float current, float target, float responsiveness, float deltaTicks) {
		float weight = 1.0F - (float)Math.pow(1.0F - responsiveness, Math.max(0.0F, deltaTicks));
		return Mth.lerp(weight, current, target);
	}

	private static float toRadians(float degrees) {
		return degrees * ((float)Math.PI / 180.0F);
	}

	private static float worldYawToward(Vec3 delta) {
		return (float)(Math.atan2(delta.z, delta.x) * 180.0 / Math.PI) - 90.0F;
	}

	private static float worldPitchToward(Vec3 delta, double horizontal) {
		return Mth.clamp((float)(-Math.atan2(delta.y, horizontal) * 180.0 / Math.PI), -35.0F, 40.0F);
	}

	private static final class VisualState {
		private final Trace left = new Trace();
		private final Trace right = new Trace();
		private float headYaw;
		private float headPitch;
		private float headTilt;
		private float eyeX;
		private float eyeY;
		private float pupilScale = 1.0F;
		private float lastAge = -1.0F;
		private int lastSequence = -1;
	}
}
