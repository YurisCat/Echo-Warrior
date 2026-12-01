package com.yuriscat.echowarrior.compat.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.yuriscat.echowarrior.compat.EchoWarrior1211;
import com.yuriscat.echowarrior.compat.entity.VikingBerserkerEchoEntity1211.ActionController;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.EasingType;
import software.bernie.geckolib.animation.keyframe.AnimationPoint;
import software.bernie.geckolib.animation.keyframe.BoneAnimation;
import software.bernie.geckolib.animation.keyframe.Keyframe;
import software.bernie.geckolib.animation.keyframe.KeyframeStack;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.loading.math.MathValue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Sample the animated blade endpoints against the same model, keyframes and easing Gecko renders. */
final class VikingAxeSweepLayer1211 {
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
	static final RenderType SWEEP = RenderType.breezeWind(EchoWarrior1211.id("textures/entity/viking_axe_sweep.png"), 0, 0);
    private final Map<Animation, Map<Stroke, Blade[]>> paths = new HashMap<>();
    private BakedGeoModel cachedModel;
	private record Blade(Vector3f edge, Vector3f cheek) {
		Blade lerp(Blade next, float t) {
			return new Blade(edge.lerp(next.edge, t, new Vector3f()), cheek.lerp(next.cheek, t, new Vector3f()));
		}
	}

    void draw(ActionController controller, BakedGeoModel model, Matrix4f modelMatrix, MultiBufferSource buffers) {
        if (controller.getAnimationState() == AnimationController.State.STOPPED || controller.getCurrentAnimation() == null) return;
        var clip = controller.getCurrentAnimation().animation();
        var strokes = STROKES.get(clip.name());
        if (strokes == null) return;
        if (model != cachedModel) { cachedModel = model; paths.clear(); }
        double time = controller.clipSeconds();
        for (Stroke stroke : strokes) {
            if (time <= stroke.start || time >= stroke.end + TRAIL) continue;
            var anchor = clip.name().equals(JUMP) ? null : model.getBone("Body").orElse(null);
            var path = paths.computeIfAbsent(clip, ignored -> new HashMap<>()).computeIfAbsent(stroke, key -> bake(model, clip, anchor, key));
            if (path.length == 0) continue;
            var matrix = new Matrix4f(modelMatrix);
            if (anchor != null) matrix.mul(anchor.getModelSpaceMatrix()).translate(-anchor.getPivotX()/16, -anchor.getPivotY()/16, -anchor.getPivotZ()/16);
            submitRibbon(buffers.getBuffer(SWEEP), matrix, path, stroke, time);
        }
    }

    private static Blade[] bake(BakedGeoModel model, Animation clip, GeoBone anchor, Stroke stroke) {
        var edge = model.getBone("AxeEdge_" + stroke.hand).orElse(null);
        var cheek = model.getBone("AxeCheek_" + stroke.hand).orElse(null);
        if (edge == null || cheek == null || edge.getParent() != cheek.getParent()) return new Blade[0];
        var joints = new ArrayList<GeoBone>();
        for (var bone = edge.getParent(); bone != anchor; bone = bone.getParent()) {
            if (bone == null) return new Blade[0];
            joints.add(bone);
        }
        var channels = new HashMap<String, BoneAnimation>();
        for (var channel : clip.boneAnimations()) channels.put(channel.boneName(), channel);
        Blade[] samples = new Blade[STEPS + 1];
        for (int i = 0; i <= STEPS; i++) {
            double tick = Mth.lerp((double)i / STEPS, stroke.start, stroke.end) * 20;
            var transform = new Matrix4f();
            for (int j = joints.size() - 1; j >= 0; j--) {
                var joint = joints.get(j);
                var initial = joint.getInitialSnapshot();
                var channel = channels.get(joint.getName());
                var pos = sample(channel == null ? null : channel.positionKeyFrames(), tick, 0);
                var rot = sample(channel == null ? null : channel.rotationKeyFrames(), tick, 0);
                var scale = sample(channel == null ? null : channel.scaleKeyFrames(), tick, 1);
                float x = joint.getPivotX()/16, y = joint.getPivotY()/16, z = joint.getPivotZ()/16;
                transform.translate(x - pos.x/16, y + pos.y/16, z + pos.z/16)
                        .rotateZYX(initial.getRotZ() + rot.z, initial.getRotY() + rot.y, initial.getRotX() + rot.x)
                        .scale(scale).translate(-x, -y, -z);
            }
            samples[i] = new Blade(position(transform, edge), position(transform, cheek));
        }
        return samples;
    }

    private static Vector3f sample(KeyframeStack<Keyframe<MathValue>> channel, double tick, float fallback) {
        return channel == null ? new Vector3f(fallback) : new Vector3f(sample(channel.xKeyframes(), tick, fallback),
                sample(channel.yKeyframes(), tick, fallback), sample(channel.zKeyframes(), tick, fallback));
    }

    private static float sample(List<Keyframe<MathValue>> frames, double tick, float fallback) {
        if (frames.isEmpty()) return fallback;
        double start = 0;
        for (var frame : frames) {
            if (start + frame.length() > tick) {
                var point = new AnimationPoint(frame, tick - start, frame.length(), frame.startValue().get(), frame.endValue().get());
                return (float)EasingType.lerpWithOverride(point, null);
            }
            start += frame.length();
        }
        return (float)frames.get(frames.size() - 1).endValue().get();
    }

	private static Vector3f position(Matrix4f transform, GeoBone bone) {
		return transform.transformPosition(bone.getPivotX() / 16, bone.getPivotY() / 16, bone.getPivotZ() / 16, new Vector3f());
	}

	private static void submitRibbon(VertexConsumer vertices, Matrix4f matrix, Blade[] path, Stroke stroke, double time) {
		double tail = Math.max(stroke.start, time - TRAIL), head = Math.min(stroke.end, time);
		int alpha = (int)Math.round(PEAK_ALPHA * Math.min(1, (stroke.end + TRAIL - time) / TRAIL));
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
	}

	private static void vertex(VertexConsumer vertices, Matrix4f matrix, Vector3f p, float u, float v, int alpha) {
		vertices.addVertex(matrix, p.x, p.y, p.z).setColor(255, 255, 255, alpha).setUv(u, v)
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
	}
}
