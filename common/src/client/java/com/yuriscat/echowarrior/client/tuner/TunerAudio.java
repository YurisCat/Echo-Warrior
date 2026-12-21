package com.yuriscat.echowarrior.client.tuner;

import com.yuriscat.echowarrior.config.TunerSchema;
import com.yuriscat.echowarrior.ModSounds.Tuner;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;

import java.util.Objects;

import static com.yuriscat.echowarrior.ModSounds.Tuner.*;

/** Per-screen feedback. Only the local UI mixer hears these sounds. */
final class TunerAudio {
	private static final float VOLUME = .75f;
	private final SoundManager sounds;
	private SimpleSoundInstance lastHover;
	private Object contact;
	private long nextTick, nextSnap;

	TunerAudio(SoundManager sounds) {
		this.sounds = sounds;
	}

	void play(Tuner cue) { play(cue, 1, 1); }
	// The footer shares the number editor's sample (+1.29 dB). A single-row
	// reset shares the undo sample (-2 dB). All other gains are in the OGGs.
	void footer() { play(PUSH, 1, 1.16f); }
	void resetOne() { play(UNDO, 1, .79433f); }

	private void play(Tuner cue, float pitch, float gain) {
		var sound = SimpleSoundInstance.forUI(cue.event, pitch, VOLUME * gain);
		if (cue == HOVER) {
			if (lastHover != null) sounds.stop(lastHover);
			lastHover = sound;
		}
		sounds.play(sound);
	}

	void hover(Object target) {
		if (Objects.equals(contact, target)) return;
		contact = target;
		if (target != null) play(HOVER);
	}

	void beginDrag() { nextTick = nextSnap = 0; }

	void slide(TunerSchema.Field field, double from, double to, boolean number, long millis) {
		double before = Math.clamp(field.position(from), 0, 1);
		double after = Math.clamp(field.position(to), 0, 1);
		boolean crossed = field.split() && from != field.start() && (from - field.start()) * (to - field.start()) <= 0;
		boolean edge = to == field.min() || to == field.trackMax();
		if ((crossed || edge) && millis >= nextSnap) {
			nextSnap = millis + 150;
			nextTick = millis + 76;
			play(SNAP, edge ? .92f : 1, 1);
		} else if (millis >= nextTick && (number || Math.round(before * 16) != Math.round(after * 16))) {
			nextTick = millis + 76;
			play(TICK, (float)(.9 + .2 * after), 1);
		}
	}
}
