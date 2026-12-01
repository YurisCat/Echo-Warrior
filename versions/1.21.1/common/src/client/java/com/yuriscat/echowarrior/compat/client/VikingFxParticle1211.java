package com.yuriscat.echowarrior.compat.client;

import com.yuriscat.echowarrior.compat.ModParticles1211;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

public final class VikingFxParticle1211 extends TextureSheetParticle {
	// Vanilla's fully opened angry-villager quad is at least 0.30 blocks across for eight texels.
	static float halfWidth(int authoredPixels) {
		return authoredPixels * (0.30F / 8F) / 2F;
	}

	private final SpriteSet sprites;
	private final boolean wave;
	private final Vec3 start;
	private final Vec3 pull;

	private VikingFxParticle1211(ClientLevel level, double x, double y, double z, Vec3 pull, SpriteSet sprites, boolean wave) {
		super(level, x, y, z);
		setSprite(sprites.get(0, 1));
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
		return (type, level, x, y, z, dx, dy, dz) -> new VikingFxParticle1211(level, x, y, z,
				new Vec3(dx, dy, dz), sprites, type == ModParticles1211.VIKING_RAGE_WAVE);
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

	@Override public void render(VertexConsumer state, Camera camera, float partial) {
		if (wave) {
			float tilt = camera.getPosition().y >= y ? -Mth.HALF_PI : Mth.HALF_PI;
			renderRotatedQuad(state, camera, new Quaternionf().rotationX(tilt), partial);
		} else {
			if (age > 0 && age < 5) {
				Vec3 tail = alongPull(age - 1.6F + partial).subtract(camera.getPosition());
				alpha = 0.35F;
				renderRotatedQuad(state, camera.rotation(), (float)tail.x, (float)tail.y, (float)tail.z, partial);
				alpha = 1F;
			}
			super.render(state, camera, partial);
		}
	}

	@Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
	@Override public int getLightColor(float partialTick) { return LightTexture.FULL_BRIGHT; }
}
