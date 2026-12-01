package com.yuriscat.echowarrior.client;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class VikingHammerArcParticle extends SingleQuadParticle {
	private static final int SHAPES = 4;
	private static final int FRAMES = 3;
	private final SpriteSet sprites;
	private final int firstFrame;
	private final Vector3f axis;
	private final boolean flip;

	private VikingHammerArcParticle(ClientLevel level, Vec3 start, Vec3 span, SpriteSet sprites, int shape, boolean flip) {
		super(level, start.x + span.x * 0.5, start.y + span.y * 0.5, start.z + span.z * 0.5, sprites.first());
		this.sprites = sprites;
		VikingHammerFeedbackClientSelfTest.onArcCreated(start, span);
		this.firstFrame = shape * FRAMES;
		this.flip = flip;
		axis = span.normalize().toVector3f();
		lifetime = FRAMES;
		quadSize = (float)span.length() * 0.5F;
		hasPhysics = false;
		setBoundingBox(new AABB(start, start.add(span)).inflate(quadSize));
		setSprite(sprites.get(firstFrame, SHAPES * FRAMES - 1));
	}

	public static ParticleProvider<SimpleParticleType> provider(SpriteSet sprites) {
		return (type, level, x, y, z, dx, dy, dz, random) -> {
			Vec3 span = new Vec3(dx, dy, dz);
			return span.lengthSqr() < 1.0E-6 ? null : new VikingHammerArcParticle(level, new Vec3(x, y, z),
					span, sprites, random.nextInt(SHAPES), random.nextBoolean());
		};
	}

	@Override public void tick() {
		if (++age >= lifetime) remove();
		else setSprite(sprites.get(firstFrame + age, SHAPES * FRAMES - 1));
	}

	@Override public void extract(QuadParticleRenderState state, Camera camera, float partial) {
		// Keep the sprite's X axis on the two impact points and turn its face toward the viewer.
		Vector3f toCamera = camera.position().subtract(x, y, z).toVector3f();
		Vector3f up = toCamera.cross(axis, new Vector3f());
		if (up.lengthSquared() < 1.0E-8F) {
			if (Math.abs(axis.y) < .9F) up.set(0, 1, 0);
			else up.set(0, 0, 1);
			up.cross(axis);
		}
		up.normalize();
		Vector3f normal = axis.cross(up, new Vector3f());
		// Mirror the motif via its texture coordinates, keeping the front facing the player.
		Quaternionf rotation = new Quaternionf().lookAlong(normal.negate(), up).conjugate();
		extractRotatedQuad(state, camera, rotation, partial);
	}

	@Override protected float getV0() { return flip ? super.getV1() : super.getV0(); }
	@Override protected float getV1() { return flip ? super.getV0() : super.getV1(); }
	@Override protected Layer getLayer() { return Layer.TRANSLUCENT; }
	@Override public int getLightCoords(float partial) { return LightCoordsUtil.FULL_BRIGHT; }
}
