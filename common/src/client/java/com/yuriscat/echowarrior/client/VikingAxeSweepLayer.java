package com.yuriscat.echowarrior.client;

import com.geckolib.animation.AnimationProcessor;
import com.geckolib.animation.object.LoopType;
import com.geckolib.animation.state.AnimationPoint;
import com.geckolib.animation.state.BoneSnapshot;
import com.geckolib.animation.state.ControllerState;
import com.geckolib.cache.animation.Animation;
import com.geckolib.cache.model.BakedGeoModel;
import com.geckolib.cache.model.GeoBone;
import com.geckolib.constant.DataTickets;
import com.geckolib.renderer.base.RenderPassInfo;
import com.geckolib.renderer.layer.GeoRenderLayer;
import com.geckolib.util.RenderUtil;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.yuriscat.echowarrior.EchoWarrior;
import com.yuriscat.echowarrior.entity.VikingBerserkerEchoEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** A short white ribbon swept out by the cutting edge of the animated axe. */
final class VikingAxeSweepLayer extends GeoRenderLayer<VikingBerserkerEchoEntity, Void, EntityRenderState> {
	private static final double TRAIL = 0.085;
	private static final int STEPS = 30;
	private static final int PEAK_ALPHA = 128;
	private static final String JUMP = "animation.viking_berserker.jump_slash";
	private record Stroke(String hand, double start, double end) {}
	// Seconds on the authored clips, so haste and the enraged hook also accelerate the trail.
	private static final Map<String, List<Stroke>> STROKES = Map.of(
			"animation.viking_berserker.attack_right", List.of(new Stroke("Right", 1.0 / 3, 0.535)),
			"animation.viking_berserker.attack_left", List.of(new Stroke("Left", 1.0 / 3, 0.535)),
			"animation.viking_berserker.hook_axe", List.of(
					new Stroke("Right", 0.25, 0.50),       // Cast out.
					new Stroke("Right", 0.59, 0.75),       // Hook back.
					new Stroke("Left", 0.96, 1.085)),      // Chop with the other axe.
			JUMP, List.of(new Stroke("Right", 1.0 / 3, 0.50), new Stroke("Left", 1.0 / 3, 0.50),
					new Stroke("Right", 0.72, 0.855), new Stroke("Left", 0.72, 0.855)));
	// Zero texture scroll. Vanilla's wind layer draws both sides without face-dependent shading.
	static final RenderType SWEEP = RenderTypes.breezeWind(EchoWarrior.id("textures/entity/viking_axe_sweep.png"), 0, 0);
	private static final ControllerState[] NO_CONTROLLERS = {};
	private final Map<Animation, Map<Stroke, Blade[]>> paths = new HashMap<>();
	private BakedGeoModel cachedModel;

	VikingAxeSweepLayer(VikingBerserkerEchoRenderer renderer) {
		super(renderer);
	}

	private record Blade(Vector3f edge, Vector3f cheek) {
		Blade lerp(Blade next, float t) {
			return new Blade(edge.lerp(next.edge, t, new Vector3f()), cheek.lerp(next.cheek, t, new Vector3f()));
		}
	}

	@Override public void submitRenderTask(RenderPassInfo<EntityRenderState> pass, SubmitNodeCollector collector) {
		if (!pass.willRender() || !pass.getOrDefaultGeckolibData(VikingBerserkerEchoRenderer.IN_WORLD, false)) return;
		if (pass.model() != cachedModel) {
			cachedModel = pass.model();
			paths.clear();
		}
		for (ControllerState controller : pass.getOrDefaultGeckolibData(DataTickets.ANIMATION_CONTROLLER_STATES, NO_CONTROLLERS)) {
			AnimationPoint point = controller.animationPoint();
			if (point == null) continue;
			String clip = point.animation().name();
			var strokes = STROKES.get(clip);
			if (strokes == null) continue;
			double time = point.animTime();
			for (Stroke stroke : strokes) {
				if (time <= stroke.start || time >= stroke.end + TRAIL) continue;
				// The jump drops the model root as the axes descend. Sample that displacement too.
				GeoBone anchor = clip.equals(JUMP) ? null : pass.model().getBone("Body").orElse(null);
				var clipPaths = paths.computeIfAbsent(point.animation(), ignored -> new HashMap<>());
				var path = clipPaths.computeIfAbsent(stroke, key -> bake(pass.model(), controller, anchor, key));
				if (path.length == 0) continue;
				var pose = pass.poseStack();
				pose.pushPose();
				try {
					if (anchor != null) pass.renderPosed(() -> {
						RenderUtil.transformToBone(pose, anchor);
						anchor.translateAwayFromPivotPoint(pose);
					});
					submitRibbon(collector, pose, path, stroke, time);
				} finally {
					pose.popPose();
				}
			}
		}
	}

	private static Blade[] bake(BakedGeoModel model, ControllerState controller, GeoBone anchor, Stroke stroke) {
		GeoBone edge = model.getBone("AxeEdge_" + stroke.hand).orElse(null);
		GeoBone cheek = model.getBone("AxeCheek_" + stroke.hand).orElse(null);
		if (edge == null || cheek == null || edge.parent() != cheek.parent()) return new Blade[0];
		var joints = new java.util.ArrayList<GeoBone>();
		for (GeoBone bone = edge.parent(); bone != anchor; bone = bone.parent()) {
			if (bone == null) return new Blade[0];
			joints.add(bone);
		}
		var samples = new Blade[STEPS + 1];
		for (int i = 0; i <= STEPS; i++) {
			var time = Mth.lerp((double)i / STEPS, stroke.start, stroke.end);
			var point = AnimationPoint.createFor(controller.animationPoint().animation(), controller.easingOverride(), LoopType.PLAY_ONCE, time);
			var at = new ControllerState(point, null, -1, 0, false, controller.easingOverride(), controller.renderState(), controller.queryValues());
			var snapshots = new HashMap<String, BoneSnapshot>();
			for (var joint : joints) snapshots.put(joint.name(), BoneSnapshot.create(joint));
			AnimationProcessor.createBoneSnapshots(at, name -> Optional.ofNullable(snapshots.get(name)));
			var transform = new Matrix4f();
			for (var joint : joints.reversed()) {
				var bone = snapshots.get(joint.name());
				float x = joint.pivotX() / 16, y = joint.pivotY() / 16, z = joint.pivotZ() / 16;
				transform.translate(x - bone.getTranslateX() / 16, y + bone.getTranslateY() / 16, z + bone.getTranslateZ() / 16)
						.rotateZYX(joint.baseRotZ() + bone.getRotZ(), joint.baseRotY() + bone.getRotY(), joint.baseRotX() + bone.getRotX())
						.scale(bone.getScaleX(), bone.getScaleY(), bone.getScaleZ()).translate(-x, -y, -z);
			}
			samples[i] = new Blade(position(transform, edge), position(transform, cheek));
		}
		return samples;
	}

	private static Vector3f position(Matrix4f transform, GeoBone bone) {
		return transform.transformPosition(bone.pivotX() / 16, bone.pivotY() / 16, bone.pivotZ() / 16, new Vector3f());
	}

	private static void submitRibbon(SubmitNodeCollector collector, PoseStack pose, Blade[] path, Stroke stroke, double time) {
		double tail = Math.max(stroke.start, time - TRAIL), head = Math.min(stroke.end, time);
		int alpha = (int)Math.round(PEAK_ALPHA * Math.min(1, (stroke.end + TRAIL - time) / TRAIL));
		collector.submitCustomGeometry(pose, SWEEP, (matrix, vertices) -> {
			Blade previous = null;
			float previousU = 0;
			for (int i = 0; i <= 12; i++) {
				double sample = Mth.lerp(i / 12.0, tail, head);
				// Clip the texture to the motion window instead of compressing all its texels at release.
				float u = (float)Mth.clamp(1 - (time - sample) / TRAIL, 0, 1);
				double index = Mth.clamp((sample - stroke.start) / (stroke.end - stroke.start), 0, 1) * STEPS;
				int segment = Math.min(STEPS - 1, (int)index);
				Blade blade = path[segment].lerp(path[segment + 1], (float)(index - segment));
				if (previous != null) {
					vertex(vertices, matrix, previous.edge, previousU, 0, alpha);
					vertex(vertices, matrix, blade.edge, u, 0, alpha);
					vertex(vertices, matrix, blade.cheek, u, 1, alpha);
					vertex(vertices, matrix, previous.cheek, previousU, 1, alpha);
				}
				previous = blade;
				previousU = u;
			}
		});
	}

	private static void vertex(VertexConsumer vertices, PoseStack.Pose matrix, Vector3f p, float u, float v, int alpha) {
		vertices.addVertex(matrix, p).setColor(255, 255, 255, alpha).setUv(u, v)
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(0, 1, 0);
	}
}
