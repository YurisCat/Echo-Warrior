package com.yuriscat.echowarrior;

import com.yuriscat.echowarrior.platform.RegistryRegistrar;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;

public final class ModParticles {
	public static final SimpleParticleType VIKING_RAGE_WAVE = new SimpleParticleType(false) {};
	public static final SimpleParticleType VIKING_HOOK_BITE = new SimpleParticleType(false) {};

	private ModParticles() {}

	public static void register(RegistryRegistrar<ParticleType<?>> registrar) {
		registrar.register(EchoWarrior.id("viking_rage_wave"), VIKING_RAGE_WAVE);
		registrar.register(EchoWarrior.id("viking_hook_bite"), VIKING_HOOK_BITE);
	}
}
