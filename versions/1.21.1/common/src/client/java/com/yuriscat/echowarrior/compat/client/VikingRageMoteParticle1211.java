package com.yuriscat.echowarrior.compat.client;

import com.yuriscat.echowarrior.compat.ModParticles1211;
import com.yuriscat.echowarrior.compat.entity.VikingBerserkerEchoEntity1211;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

public final class VikingRageMoteParticle1211 extends TextureSheetParticle {
	private final @Nullable VikingBerserkerEchoEntity1211 owner;
	private final float phase;

	private VikingRageMoteParticle1211(ClientLevel level, double x, double y, double z, ModParticles1211.RageMote options, SpriteSet sprites) {
		super(level, x, y, z);
		setSprite(sprites.get(0, 1));
		owner = level.getEntity(options.ownerId()) instanceof VikingBerserkerEchoEntity1211 viking ? viking : null;
		phase = random.nextFloat() * Mth.TWO_PI;
		// Keep the random base size and apply the vanilla entity-effect multiplier.
		quadSize *= 0.75F;
		yd = 0.018 + random.nextDouble() * 0.010;
		lifetime = 26 + random.nextInt(10);
		alpha = 0;
		hasPhysics = false;
		setSize(0.06F, 0.06F);
	}

	public static ParticleProvider<ModParticles1211.RageMote> provider(SpriteSet sprites) {
		return (options, level, x, y, z, dx, dy, dz) -> new VikingRageMoteParticle1211(level, x, y, z, options, sprites);
	}

	@Override public void tick() {
		xo = x; yo = y; zo = z;
		boolean frenzied = owner != null && owner.enraged();
		age += frenzied ? 3 : 1;
		if (age >= lifetime) {
			remove();
			return;
		}
		float wave = phase + age * 0.12F;
		move(0.005 * Mth.cos(wave), yd * (frenzied ? 2.8 : 1), 0.005 * Mth.sin(wave));
		alpha = 0.72F * Math.min(1F, age / 4F) * Math.min(1F, (lifetime - age) / 9F);
	}

	@Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
	@Override public int getLightColor(float partialTick) { return LightTexture.FULL_BRIGHT; }
}
