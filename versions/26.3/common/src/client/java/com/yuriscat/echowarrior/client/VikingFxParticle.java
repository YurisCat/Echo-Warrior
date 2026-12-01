package com.yuriscat.echowarrior.client;

import com.yuriscat.echowarrior.ModParticles;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

public final class VikingFxParticle extends SingleQuadParticle {
	// Vanilla's fully opened angry-villager quad is at least 0.30 blocks across for eight texels.
	static float halfWidth(int authoredPixels) {
		return authoredPixels * (0.30F / 8F) / 2F;
	}

	private final SpriteSet sprites;
	private final boolean wave;
	private final Vec3 start;
	private final Vec3 pull;

	private VikingFxParticle(ClientLevel level, double x, double y, double z, Vec3 pull, SpriteSet sprites, boolean wave) {
		super(level, x, y, z, sprites.first());
		this.sprites = sprites;
		this.wave = wave;
		this.start = new Vec3(x, y, z);
		this.pull = pull;
		this.lifetime = wave ? 10 : 7;
		this.quadSize = halfWidth(wave ? 200 : 28);
		this.hasPhysics = false;
		setSize(quadSize * 2, wave ? 0.15F : quadSize * 2);
	}

	public static ParticleProvider<SimpleParticleType> provider(SpriteSet sprites) {
		return (type, level, x, y, z, dx, dy, dz, random) -> new VikingFxParticle(level, x, y, z,
				new Vec3(dx, dy, dz), sprites, type == ModParticles.VIKING_RAGE_WAVE);
	}

	@Override public void tick() {
		xo = x; yo = y; zo = z;
		if (++age >= lifetime) {
			remove();
			return;
		}
		setSprite(sprites.get(age, lifetime - 1));
		if (!wave) {
			Vec3 point = alongPull(age);
			setPos(point.x, point.y, point.z);
		}
	}

	private Vec3 alongPull(float tick) {
		double remaining = 1 - Mth.clamp(tick / 4F, 0F, 1F);
		return start.add(pull.scale(1 - remaining * remaining));
	}

	@Override public void extract(QuadParticleRenderState state, Camera camera, float partial) {
		if (wave) {
			float tilt = camera.position().y >= y ? -Mth.HALF_PI : Mth.HALF_PI;
			extractRotatedQuad(state, camera, new Quaternionf().rotationX(tilt), partial);
		} else {
			if (age > 0 && age < 5) {
				Vec3 tail = alongPull(age - 1.6F + partial).subtract(camera.position());
				alpha = 0.35F;
				extractRotatedQuad(state, camera.rotation(), (float)tail.x, (float)tail.y, (float)tail.z, partial);
				alpha = 1F;
			}
			super.extract(state, camera, partial);
		}
	}

	@Override protected Layer getLayer() { return Layer.TRANSLUCENT; }
	@Override public int getLightCoords(float partialTick) { return LightCoordsUtil.FULL_BRIGHT; }
}
