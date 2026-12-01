package com.yuriscat.echowarrior.compat.client;

import com.yuriscat.echowarrior.compat.ModParticles1201;
import net.minecraft.client.particle.HeartParticle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;

public final class VikingAngerParticle1201 {
	private VikingAngerParticle1201() { }

	public static ParticleProvider<SimpleParticleType> provider(SpriteSet sprites) {
		var vanilla = new HeartParticle.AngryVillagerProvider(sprites);
		return (type, level, x, y, z, dx, dy, dz) -> {
			// Compensate for the vanilla provider’s fixed Y offset. It supplies the upward drift.
			var mark = vanilla.createParticle(type, level, x, y - 0.5, z, 0, 0, 0);
			// HeartParticle scales the base half-width by 1.5. Entity-effect particles use 0.75.
			mark.scale(0.5F);
			mark.setLifetime((type == ModParticles1201.VIKING_HURT_ANGER ? 4 : 5) + level.random.nextInt(3));
			return mark;
		};
	}
}
