"""Build the four spatial mono hammer sounds from the approved dry edit (NumPy, SciPy, SoundFile, ffmpeg)."""
import json
import subprocess
from pathlib import Path

import numpy as np
import soundfile as sf
from scipy.signal import butter, fftconvolve, sosfilt

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "common/src/mainline/resources/assets/echo_warrior"
SOURCE = ROOT / "assets-source/audio/viking_hammer_arc_dry.ogg"
# Name, start of source grain (ms), grain length, upper cutoff (Hz), decay (ms),
# tail RMS below the main discharge (dB), change to the dry high frequencies.
EDITS = [
    ("viking_hammer_arc",       84, 24, 7200, 37, -16,  0.00),
    ("viking_hammer_arc_soft",  56, 32, 4750, 46, -15, -0.18),
    ("viking_hammer_arc_fine", 121, 18, 8800, 32, -18,  0.13),
    ("viking_hammer_arc_split", 97, 21, 6250, 40, -16, -0.06),
]


def rms(audio):
    return np.sqrt(np.mean(audio ** 2))


def edit(dry, rate, index, grain_ms, duration_ms, cutoff, decay_ms, tail_db, high_gain):
    def samples(ms):
        return round(ms * rate / 1000)

    high = sosfilt(butter(2, 3300, fs=rate, btype="highpass", output="sos"), dry)
    sound = dry + high_gain * high
    sound *= rms(dry) / rms(sound)
    filtered = sosfilt(butter(2, [1000, cutoff], fs=rate, btype="bandpass", output="sos"), dry)
    grain = filtered[samples(grain_ms):samples(grain_ms + duration_ms)] * np.hanning(samples(duration_ms))

    # A few close reflections merge into a soft, diffuse decay. Each take has different spacing.
    rng = np.random.default_rng(1729 + index)
    size = samples(94 + 7 * index)
    response = np.zeros(size)
    delays = np.arange(0, size - samples(3), samples(3))
    delays += rng.integers(0, samples(2), size=len(delays))
    response[delays] = rng.choice([-1, 1], len(delays)) * np.exp(-delays / samples(decay_ms))
    tail = fftconvolve(grain, response)
    if index == 3:
        # A second, much smaller contact before the reflections disperse.
        offset = samples(21)
        tail[offset:offset + len(grain)] += grain * 0.15
    tail *= (rms(dry) * 10 ** (tail_db / 20)) / rms(tail)

    start = samples([173, 168, 179, 170][index])
    mix = np.zeros(max(len(sound), start + len(tail)))
    mix[:len(sound)] = sound
    mix[start:start + len(tail)] += tail
    mix[-samples(15):] *= np.linspace(1, 0, samples(15))
    return mix


def main():
    dry, rate = sf.read(SOURCE)
    assert dry.ndim == 1 and rate == 48000
    folder = ASSETS / "sounds/accessory"
    sounds = []
    for index, (name, *settings) in enumerate(EDITS):
        audio = edit(dry, rate, index, *settings)
        assert np.abs(audio).max() < 1
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "f32le", "-ar", str(rate), "-ac", "1",
                        "-i", "pipe:0", "-c:a", "libvorbis", "-q:a", "6", str(folder / (name + ".ogg"))],
                       input=audio.astype("<f4").tobytes(), check=True)
        sounds.append({"name": "echo_warrior:accessory/" + name, "preload": True})
    path = ASSETS / "sounds.json"
    events = json.loads(path.read_bytes())
    events["viking_hammer_arc"]["sounds"] = sounds
    path.write_text(json.dumps(events, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
