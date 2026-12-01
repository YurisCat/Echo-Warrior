package com.yuriscat.echowarrior.compat;

import java.util.function.BiConsumer;
import net.minecraft.resources.ResourceLocation;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public final class ModParticles1211 {
	public static final SimpleParticleType VIKING_RAGE_WAVE = new SimpleParticleType(false) {};
	public static final SimpleParticleType VIKING_HOOK_BITE = new SimpleParticleType(false) {};
	public static final SimpleParticleType VIKING_HAMMER_ARC = new SimpleParticleType(false) {};
	public static final SimpleParticleType VIKING_ANGER = new SimpleParticleType(false) {};
	public static final SimpleParticleType VIKING_HURT_ANGER = new SimpleParticleType(false) {};

	public record RageMote(int ownerId) implements ParticleOptions {
		@Override public ParticleType<RageMote> getType() { return VIKING_RAGE_MOTE; }
	}
	public static final ParticleType<RageMote> VIKING_RAGE_MOTE = new ParticleType<>(false) {
		private final MapCodec<RageMote> codec = Codec.INT.fieldOf("owner").xmap(RageMote::new, RageMote::ownerId);
		private final StreamCodec<RegistryFriendlyByteBuf, RageMote> stream =
				StreamCodec.composite(ByteBufCodecs.VAR_INT, RageMote::ownerId, RageMote::new);
		@Override public MapCodec<RageMote> codec() { return codec; }
		@Override public StreamCodec<RegistryFriendlyByteBuf, RageMote> streamCodec() { return stream; }
	};

	private ModParticles1211() {}

	public static void register(BiConsumer<ResourceLocation, ParticleType<?>> registrar) {
		registrar.accept(ModContent1211.id("viking_rage_wave"), VIKING_RAGE_WAVE);
		registrar.accept(ModContent1211.id("viking_hook_bite"), VIKING_HOOK_BITE);
		registrar.accept(ModContent1211.id("viking_hammer_arc"), VIKING_HAMMER_ARC);
		registrar.accept(ModContent1211.id("viking_anger"), VIKING_ANGER);
		registrar.accept(ModContent1211.id("viking_hurt_anger"), VIKING_HURT_ANGER);
		registrar.accept(ModContent1211.id("viking_rage_mote"), VIKING_RAGE_MOTE);
	}
}
