package com.yuriscat.echowarrior.compat.client;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class VikingHammerArcParticle1211 extends TextureSheetParticle {
	private static final int SHAPES = 4;
	private static final int FRAMES = 3;
	private final SpriteSet sprites;
	private final int firstFrame;
	private final Vector3f axis;
	private final boolean flip;

	private VikingHammerArcParticle1211(ClientLevel level, Vec3 start, Vec3 span, SpriteSet sprites, int shape, boolean flip) {
		super(level, start.x + span.x * 0.5, start.y + span.y * 0.5, start.z + span.z * 0.5);
		setSprite(sprites.get(0, 1));
		VikingHammerFeedbackClientSelfTest1211.onArcCreated(start, span);
		this.sprites = sprites;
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
		return (type, level, x, y, z, dx, dy, dz) -> {
			Vec3 span = new Vec3(dx, dy, dz);
			return span.lengthSqr() < 1.0E-6 ? null : new VikingHammerArcParticle1211(level, new Vec3(x, y, z),
					span, sprites, level.random.nextInt(SHAPES), level.random.nextBoolean());
		};
	}

	@Override public void tick() {
		if (++age >= lifetime) remove();
		else setSprite(sprites.get(firstFrame + age, SHAPES * FRAMES - 1));
	}

	@Override public void render(VertexConsumer state, Camera camera, float partial) {
		// Keep the sprite's X axis on the two impact points and turn its face toward the viewer.
		Vector3f toCamera = camera.getPosition().subtract(x, y, z).toVector3f();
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
		renderRotatedQuad(state, camera, rotation, partial);
	}

	@Override protected float getV0() { return flip ? super.getV1() : super.getV0(); }
	@Override protected float getV1() { return flip ? super.getV0() : super.getV1(); }
	@Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
	@Override public int getLightColor(float partial) { return LightTexture.FULL_BRIGHT; }
}
