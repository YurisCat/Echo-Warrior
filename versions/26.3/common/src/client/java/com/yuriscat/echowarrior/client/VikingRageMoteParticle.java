package com.yuriscat.echowarrior.client;

import com.yuriscat.echowarrior.ModParticles;
import com.yuriscat.echowarrior.entity.VikingBerserkerEchoEntity;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

public final class VikingRageMoteParticle extends SingleQuadParticle {
	private final @Nullable VikingBerserkerEchoEntity owner;
	private final float phase;

	private VikingRageMoteParticle(ClientLevel level, double x, double y, double z, ModParticles.RageMote options, SpriteSet sprites) {
		super(level, x, y, z, sprites.first());
		owner = level.getEntity(options.ownerId()) instanceof VikingBerserkerEchoEntity viking ? viking : null;
		phase = random.nextFloat() * Mth.TWO_PI;
		// Keep the random base size and apply the vanilla entity-effect multiplier.
		quadSize *= 0.75F;
		yd = 0.018 + random.nextDouble() * 0.010;
		lifetime = 26 + random.nextInt(10);
		alpha = 0;
		hasPhysics = false;
		setSize(0.06F, 0.06F);
	}

	public static ParticleProvider<ModParticles.RageMote> provider(SpriteSet sprites) {
		return (options, level, x, y, z, dx, dy, dz, random) -> new VikingRageMoteParticle(level, x, y, z, options, sprites);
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

	@Override protected Layer getLayer() { return Layer.TRANSLUCENT; }
	@Override public int getLightCoords(float partialTick) { return LightCoordsUtil.FULL_BRIGHT; }
}
