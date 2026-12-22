"""Encode only the selected tablet mix, keeping the preview's relative levels."""
import io
import json
import subprocess

import numpy as np
import soundfile as sf

import render


def main():
    render.render()
    assets = render.ROOT / "common/src/mainline/resources/assets/echo_warrior"
    folder = assets / "sounds/tuner"
    folder.mkdir(parents=True, exist_ok=True)
    manifest = assets / "sounds.json"
    events = json.loads(manifest.read_bytes())
    levels = {}
    for key in render.CUES:
        profile = render.voice(render.DEFAULTS["preset"], key)
        source = render.OUT / "audio" / profile / (key + ".wav")
        data = subprocess.check_output([
            "ffmpeg", "-v", "error", "-i", str(source), "-map_metadata", "-1",
            "-c:a", "libvorbis", "-q:a", "9.5" if key == "hover" else "9",
            "-fflags", "+bitexact", "-f", "ogg", "pipe:1"
        ])
        original, rate = sf.read(source)
        decoded, new_rate = sf.read(io.BytesIO(data))
        assert decoded.ndim == 1 and rate == new_rate == 48000 and len(decoded) == len(original), key
        assert np.corrcoef(original, decoded)[0, 1] > .995, key
        assert abs(render.event_level(decoded) - render.event_level(original)) < .15, key
        (folder / (key + ".ogg")).write_bytes(data)
        events["tuner." + key] = {"sounds": [{"name": "echo_warrior:tuner/" + key, "preload": True}]}
        levels[key] = render.event_level(decoded)
        print(f"{key:6} {profile}  {len(decoded)/48:5.1f} ms  {levels[key]:6.2f} LUFS")
    ratio = render.amplitude(levels["hover"] - np.mean([levels[k] for k in render.EDIT_DB]))
    assert abs(ratio - render.HOVER_RATIO) < .005, ratio
    print(f"Decoded hover / edit controls: {ratio:.2%}")
    manifest.write_text(json.dumps(events, indent=2) + "\n", encoding="utf-8", newline="\n")


if __name__ == "__main__":
    main()
