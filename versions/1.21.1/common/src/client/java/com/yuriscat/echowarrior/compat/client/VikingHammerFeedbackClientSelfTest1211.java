package com.yuriscat.echowarrior.compat.client;

import com.yuriscat.echowarrior.compat.EchoWarrior1211;
import com.yuriscat.echowarrior.compat.item.VikingAccessoryCombat1211;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.client.ParticleStatus;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Method;
import java.util.concurrent.CompletableFuture;

/** Check the real integrated-server arc packets at the client's particle engine and sound manager. */
final class VikingHammerFeedbackClientSelfTest1211 implements SoundEventListener {
    private static VikingHammerFeedbackClientSelfTest1211 running;
    private static boolean passed;
    private final Minecraft client;
    private final Method playArc = VikingAccessoryCombat1211.class.getDeclaredMethod("playArc", ServerLevel.class, Vec3.class, Vec3.class);
    private final ParticleStatus oldParticles;
    private CompletableFuture<Void> sent;
    private Vec3 start, end;
    private int hop, startedAt, soundTick, particleTick, maxOffset;

    private VikingHammerFeedbackClientSelfTest1211(Minecraft client) throws ReflectiveOperationException {
        this.client = client;
        playArc.setAccessible(true);
        oldParticles = client.options.particles().get();
        client.options.particles().set(ParticleStatus.ALL);
        client.getSoundManager().addListener(this);
    }

    static void onArcCreated(Vec3 origin, Vec3 span) {
        if (running != null && running.start != null && origin.distanceToSqr(running.start) < 1.0E-6
                && origin.add(span).distanceToSqr(running.end) < 1.0E-6)
            running.particleTick = running.client.player.tickCount;
    }

    static boolean finished(Minecraft client) {
        if (passed || client.getSingleplayerServer() == null) return true;
        boolean waitForNextTick = false;
        try {
            if (running == null) running = new VikingHammerFeedbackClientSelfTest1211(client);
            passed = running.tick();
            waitForNextTick = !passed;
            return passed;
        } catch (ReflectiveOperationException failure) {
            throw new IllegalStateException("Cannot observe Viking hammer feedback", failure);
        } finally {
            if (!waitForNextTick && running != null) {
                client.getSoundManager().removeListener(running);
                client.options.particles().set(running.oldParticles);
                running = null;
            }
        }
    }

    private boolean tick() {
        int tick = client.player.tickCount;
        if (sent == null) {
            startedAt = tick;
            soundTick = particleTick = -1;
            start = client.player.getEyePosition().add(0.25 + hop * 0.5, 0, 2);
            end = start.add(1.5, 0, 0);
            Vec3 from = start, to = end;
            var server = client.getSingleplayerServer();
            var levelKey = client.level.dimension();
            sent = server.submit(() -> {
                try {
                    playArc.invoke(null, server.getLevel(levelKey), from, to);
                } catch (ReflectiveOperationException failure) {
                    throw new IllegalStateException(failure);
                }
            });
        }
        if (sent.isDone()) sent.join();
        if (soundTick >= 0 && particleTick >= 0) {
            maxOffset = Math.max(maxOffset, Math.abs(soundTick - particleTick));
            if (maxOffset > 1) throw new IllegalStateException("Hammer sound and arc arrived apart: " + soundTick + "/" + particleTick);
            if (tick - startedAt < 5) return false;
            if (++hop == 4) {
                EchoWarrior1211.LOGGER.info("VIKING HAMMER CLIENT FEEDBACK PASSED hops=4 sound=resolved particle=arc max-offset-ticks={}", maxOffset);
                return true;
            }
            sent = null;
        } else if (tick - startedAt > 100) {
            throw new IllegalStateException("Missing hammer feedback on hop " + hop + ": sound=" + soundTick + ", particle=" + particleTick);
        }
        return false;
    }

    @Override public void onPlaySound(SoundInstance sound, WeighedSoundEvents event, float range) {
        if (end == null || !sound.getLocation().equals(EchoWarrior1211.id("viking_hammer_arc"))
                || end.distanceToSqr(new Vec3(sound.getX(), sound.getY(), sound.getZ())) > 0.05) return;
        if (sound.getSound() == null || sound.getSound() == SoundManager.EMPTY_SOUND) throw new IllegalStateException("Unresolved hammer audio");
        soundTick = client.player.tickCount;
    }
}
