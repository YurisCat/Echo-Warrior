package com.yuriscat.echowarrior.compat;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Codec;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import java.util.function.BiConsumer;

public final class ModParticles1201 {
    public static final SimpleParticleType VIKING_RAGE_WAVE = new SimpleParticleType(false) {};
    public static final SimpleParticleType VIKING_HOOK_BITE = new SimpleParticleType(false) {};
    public static final SimpleParticleType VIKING_HAMMER_ARC = new SimpleParticleType(false) {};
    public static final SimpleParticleType VIKING_ANGER = new SimpleParticleType(false) {};
    public static final SimpleParticleType VIKING_HURT_ANGER = new SimpleParticleType(false) {};
    public record RageMote(int ownerId) implements ParticleOptions {
        public ParticleType<RageMote> getType() { return VIKING_RAGE_MOTE; }
        public void writeToNetwork(FriendlyByteBuf buffer) { buffer.writeVarInt(ownerId); }
        public String writeToString() { return "echo_warrior:viking_rage_mote " + ownerId; }
    }
    private static final ParticleOptions.Deserializer<RageMote> MOTE_DESERIALIZER = new ParticleOptions.Deserializer<>() {
        public RageMote fromCommand(ParticleType<RageMote> type, StringReader reader) throws CommandSyntaxException {
            reader.expect(' ');
            return new RageMote(reader.readInt());
        }
        public RageMote fromNetwork(ParticleType<RageMote> type, FriendlyByteBuf buffer) { return new RageMote(buffer.readVarInt()); }
    };
    public static final ParticleType<RageMote> VIKING_RAGE_MOTE = new MoteType();
    private static final class MoteType extends ParticleType<RageMote> {
        private MoteType() { super(false, MOTE_DESERIALIZER); }
        public Codec<RageMote> codec() { return Codec.INT.fieldOf("owner").xmap(RageMote::new, RageMote::ownerId).codec(); }
    }
    public static void register(BiConsumer<ResourceLocation, ParticleType<?>> registrar) {
        registrar.accept(ModContent1201.id("viking_rage_wave"), VIKING_RAGE_WAVE);
        registrar.accept(ModContent1201.id("viking_hook_bite"), VIKING_HOOK_BITE);
        registrar.accept(ModContent1201.id("viking_hammer_arc"), VIKING_HAMMER_ARC);
        registrar.accept(ModContent1201.id("viking_anger"), VIKING_ANGER);
        registrar.accept(ModContent1201.id("viking_hurt_anger"), VIKING_HURT_ANGER);
        registrar.accept(ModContent1201.id("viking_rage_mote"), VIKING_RAGE_MOTE);
    }
    private ModParticles1201() {}
}
