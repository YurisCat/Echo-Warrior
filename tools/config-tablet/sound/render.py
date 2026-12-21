"""Render the tablet listening test from a small, local subset of Kenney's CC0 packs."""
import base64
from fractions import Fraction
import hashlib
import json
from pathlib import Path
import re
import shutil
import subprocess
import zipfile
from concurrent.futures import ThreadPoolExecutor

import numpy as np
from scipy import signal
import soundfile as sf

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
OUT = ROOT / "out/config-tablet/sound"
RAW = HERE / "samples"
RATE = 48000
PACKS = {"i": "Interface Sounds", "u": "UI Audio", "d": "Digital Audio"}
PROFILES = {"A": "复古终端", "B": "机械按键", "C": "像素街机", "D": "轻触面板"}
DEFAULTS = {"preset": "B", "volume": 75, "over": True, "mix": {"B": {
    "boot": "D", "halt": "D", "tab": "D", "push": "D", "tick": "C", "snap": "C"}}}
# Match repeated edits against the chosen confirmation using equal 400 ms
# windows. Keep their pitch, transient shape, and timing intact.
EDIT_DB = {"up": -9.1, "down": -9.0, "on": -1.1, "off": -1.3}
HOVER_RATIO = .60  # Relative to the mean weighted level of B's four edit sounds.
EDITS_LUFS = -44.2
OUTER_LUFS = EDITS_LUFS + 2
OUTER_CUES = {"boot", "halt", "undo", "save", "deny"}
EDIT_PASS = [(0, "push"), (400, "up"), (770, "down"), (1140, "on"), (1510, "off")]
COMPARE = [(at, key, -EDIT_DB.get(key, 0)) for at, key in EDIT_PASS] + [
    (at + 2400, key, 0) for at, key in EDIT_PASS]
# Match the same 6.7 s gesture sequence across profiles, preserving the level
# difference between a quiet slider and a deliberate confirmation.
TRIM = {"A": 1.9, "B": 1.9, "C": -1.8, "D": 0}
# Action, display name, target short-term level (dB), peak ceiling (dBFS).
# Individual layers use pack/name, pitch in semitones, relative gain in dB, start in ms.
CUES = {
    "boot": ("打开平板", -20, -8, [
        "u/switch17 -2 -3 0, i/maximize_008 3 0 14, i/select_002 5 -5 195",
        "u/switch22 -3 0 0, u/switch10 -4 -4 94, i/back_002 -3 -6 98",
        "i/click_002 0 -6 0, d/highUp -4 0 6, i/glass_006 -5 -7 280"]),
    "halt": ("关闭平板", -21, -9, [
        "i/minimize_008 3 0 0, u/switch17 -4 -2 161",
        "u/switch21 -2 -3 0, u/switch23 -3 0 75, i/bong_001 -3 -5 101",
        "d/highDown -4 0 0, i/click_005 2 -5 390"]),
    "tab": ("切换分类", -24, -11, [
        "i/select_002 -2 0 0, i/click_001 -1 -5 0, i/drop_003 -3 -9 21",
        "u/switch10 -2 0 0, u/rollover5 -4 -6 4",
        "i/select_005 -7 0 0, i/click_002 1 -7 0"]),
    "push": ("按键确认", -25, -12, [
        "i/click_001 1 0 0, i/back_004 2 -6 1",
        "u/switch17 -1 0 0",
        "i/drop_002 3 0 0, i/click_003 -3 -5 0"]),
    "tick": ("滑动刻度", -33, -18, [
        "i/click_002 -7 0 0, i/click_005 3 -3 1",
        "u/click1 2 0 0",
        "i/select_002 6 0 0"]),
    "snap": ("越过中点", -27, -14, [
        "i/drop_003 -3 0 0, i/click_002 -5 -4 0",
        "u/switch24 -4 0 0",
        "i/glass_006 -6 0 0, i/click_002 0 -6 0"]),
    "up": ("增加数值", -28, -13, [
        "i/select_002 1 0 0, i/click_002 -3 -7 0",
        "u/switch28 -4 0 0",
        "i/drop_002 2 0 0"]),
    "down": ("减少数值", -28, -13, [
        "i/select_002 -4 0 0, i/click_002 -7 -7 0",
        "u/switch28 -9 0 0",
        "i/drop_002 -3 0 0"]),
    "on": ("开启选项", -24, -11, [
        "u/switch17 -1 0 0, i/toggle_001 -6 -4 9",
        "u/rollover2 -1 0 0",
        "d/powerUp2 -3 0 0"]),
    "off": ("关闭选项", -24, -11, [
        "u/switch17 -4 0 0, i/toggle_001 -11 -4 7",
        "u/rollover2 -5 0 0",
        "d/powerUp6 -8 0 0"]),
    "undo": ("还原撤销", -24, -11, [
        "i/back_003 -1 0 0, i/back_002 3 -3 29",
        "u/switch21 -2 0 0, u/click3 -7 -3 47",
        "i/minimize_009 -7 0 0"]),
    "hover": ("悬停提示", -36, -21, [
        "i/click_001 2 0 0",
        "u/rollover2 1 0 0",
        "i/select_002 9 0 0"]),
    "save": ("保存成功", -20, -9, [
        "i/confirmation_001 1 0 0, u/switch24 -2 -5 0",
        "u/switch10 -3 0 0, u/switch11 1 -2 63, i/drop_004 2 -5 93",
        "d/powerUp8 -4 0 0, i/glass_006 -4 -7 177"]),
    "deny": ("操作驳回", -22, -10, [
        "i/error_004 -2 0 0, i/error_004 -5 -3 76",
        "u/switch30 -5 0 0, u/switch30 -7 -1 78, i/back_002 -3 -5 80",
        "i/back_001 -2 0 0, i/back_001 -7 -1 88, i/glitch_002 0 -7 100"]),
}
# Only D's new cues need separate files. The other actions retain their B/C sources.
# recipe, RMS target, peak limit, optional duration (ms), low pass (Hz), fade exponent
QUIET = {
    "boot": ("u/switch17 -4 0 0, i/click_005 -1 -6 4", -27.5, -13.8, 74, 3800, 2),
    "halt": ("u/switch17 -9 0 0, i/click_005 -4 -5 5", -28.8, -14.5, 86, 2600, 2),
    "tab": ("u/rollover2 -3 0 0, i/select_005 -11 -4 0", -32, -14.8, 42, 3300, 4),
    "push": ("u/switch17 -3 0 0", -33, -17.5, 38, 2850, 2),
    # B's original contact, exactly 3 dB down with its pitch and timing intact.
    "hover": (CUES["hover"][3][1], -37.1, -22.1),
}
DEFAULTS["mix"]["D"] = {key:DEFAULTS["mix"]["B"].get(key, "B") for key in CUES if key not in QUIET}
QUICK = [(0,"boot"), (420,"hover"), (545,"hover"), (690,"tab"),
         (1100,"hover"), (1240,"hover"), (1490,"push"), (1980,"halt")]
DEMO = [(0,"boot"), (640,"tab"), (990,"tab"), (1310,"hover"), (1410,"push"), (1720,"tick"), (1810,"tick"),
        (1900,"snap"), (2020,"tick"), (2110,"tick"), (2450,"up"), (2600,"up"), (2840,"down"),
        (3050,"hover"), (3230,"on"), (3620,"off"), (4040,"undo"), (4440,"deny"), (4980,"push","footer"), (5280,"save"), (6070,"halt")]
ZONES = [(0,"hover"), (200,"hover"), (360,"tick"), (480,"tick"), (600,"tick"),
         (910,"up"), (1210,"down"), (1510,"on"), (1810,"off"),
         (2400,"boot"), (2810,"push","footer"), (3210,"undo"), (3690,"save"), (4170,"halt")]


def voice(profile, key):
    return DEFAULTS["mix"].get(profile, {}).get(key, profile)


def sequence(samples, profile, events, seconds):
    out = np.zeros(round(RATE * seconds))
    for at, key, *offset in events:
        clip = samples[voice(profile, key), key]
        if offset:
            gain = OUTER_LUFS - event_level(clip) if offset[0] == "footer" else offset[0]
            clip = clip * amplitude(gain)
        start = round(at * RATE / 1000)
        out[start:start+len(clip)] += clip
    assert abs(out).max() < .5
    return out


def amplitude(db):
    return 10 ** (db / 20)


def db(x):
    return round(float(20 * np.log10(max(x, 1e-12))), 2)


def event_level(x):
    # K-weight a single 48 kHz mono event. Refer all its energy to 400 ms,
    # including the tail of the two longer C effects. No filtering of the WAV.
    filters = [[1.53512485958697, -2.69169618940638, 1.19839281085285, 1, -1.69065929318241, .73248077421585],
               [1, -2, 1, 1, -1.99004745483398, .99007225036621]]
    y = signal.sosfilt(filters, np.pad(x, (0, 2400)))
    return float(-.691 + 10*np.log10(np.sum(y*y)/(.4*RATE)))


def level(x):
    # Maximum 32 ms RMS, padded for very short taps. The separate peak limit
    # prevents short samples with a high crest factor from becoming spikes.
    n = int(.032 * RATE)
    energy = np.cumsum(np.pad(x * x, (n, n)))
    return np.sqrt(np.max(energy[n:] - energy[:-n]) / n)


def part(ref, semitones, gain, start):
    pack, name = ref.split("/")
    path = RAW / PACKS[pack] / (name + ".ogg")
    x, sr = sf.read(path, always_2d=True)
    x = x.mean(axis=1)
    active = np.flatnonzero(abs(x) > abs(x).max() * .014)
    x = x[max(0,active[0]-int(.001*sr)):active[-1]+int(.015*sr)]
    r = Fraction(RATE / sr / 2**(float(semitones)/12)).limit_denominator(1500)
    x = signal.resample_poly(x, r.numerator, r.denominator)
    filters = signal.butter(2, [72, 7200], fs=RATE, btype="bandpass", output="sos")
    x = signal.sosfilt(filters, x)
    a, b = 10, min(len(x)//3, 420)
    x[:a] *= np.linspace(0, 1, a)
    x[-b:] *= np.linspace(1, 0, b)**2
    # Preserve the set's relative mix after accounting for the wildly different
    # source recording levels of UI Audio and Interface Sounds.
    x *= amplitude(float(gain)) / max(level(x), abs(x).max()*.16)
    return int(start)*48, x


def mix(recipe, target, ceiling, contour=None):
    layers = [part(*s.split()) for s in recipe.split(",")]
    out = np.zeros(max(t+len(x) for t,x in layers))
    for t,x in layers:
        out[t:t+len(x)] += x
    if contour:
        ms, cutoff, exponent = contour
        # Taper the attack into silence before a second click or melodic tail.
        out = out[:round(ms * RATE / 1000)]
        out = signal.sosfilt(signal.butter(2, cutoff, fs=RATE, output="sos"), out)
        out *= np.cos(np.linspace(0, np.pi / 2, len(out))) ** exponent
        out[-1] = 0
    out *= min(amplitude(target)/level(out), amplitude(ceiling)/abs(out).max())
    return out


def metrics(x):
    return {"ms": round(1000*len(x)/RATE), "peak_dbfs": db(abs(x).max()),
            "peak4x_db": db(abs(signal.resample_poly(x,4,1)).max()), "rms32_db": db(level(x))}


def probe(path):
    info=json.loads(subprocess.check_output([
        "ffprobe", "-v", "error", "-show_entries", "stream=sample_rate,channels,bits_per_sample,duration",
        "-of", "json", str(path)]))["streams"][0]
    if path.suffix == ".wav":
        assert int(info["sample_rate"]) == RATE and info["bits_per_sample"] == 24 and info["channels"] == 1
        # One full block even for a 30 ms click. Do not use the clip's file
        # length as its integration window or a long silent tail will bias it.
        short = float(info["duration"]) <= .4
        filters = ("apad=whole_dur=0.4," if short else "") + "ebur128=peak=true"
        report = subprocess.run(["ffmpeg", "-hide_banner", "-nostats", "-i", str(path), "-af", filters,
                                 "-f", "null", "-"],capture_output=True,check=True).stderr.decode(errors="replace")
        summary = report.split("Summary:")[-1]
        info["dBTP"] = float(re.search(r"Peak:\s+(-?[\d.]+) dBFS",summary)[1])
        assert info["dBTP"] < -5, path
        if short or path.name.startswith("demo-"):
            info["lufs_400ms" if short else "LUFS"] = float(re.search(r"I:\s+(-?[\d.]+) LUFS",summary)[1])
    return path.relative_to(ROOT).as_posix(),info


def render():
    OUT.mkdir(parents=True,exist_ok=True)
    sources = {}
    for pack in PACKS.values():
        license_file = RAW / pack / "License.txt"
        assert "CC0" in license_file.read_text(encoding="utf-8-sig")
        for path in sorted((RAW/pack).glob("*.ogg")):
            sources[path.relative_to(RAW).as_posix()] = hashlib.sha256(path.read_bytes()).hexdigest()
    meta = {"rate": RATE, "profiles":PROFILES, "defaults":DEFAULTS, "trim_db": TRIM, "packs": PACKS,
            "samples_sha256": sources, "events": {}, "demo": DEMO, "quick": QUICK, "edit_db": EDIT_DB,
            "hover_to_edits": HOVER_RATIO, "outer_lufs": OUTER_LUFS, "zones": ZONES}
    web, samples = {}, {}
    for i, profile in enumerate(PROFILES):
        folder = OUT / "audio" / profile
        folder.mkdir(exist_ok=True,parents=True)
        web[profile] = {}
        for key, (name, target, ceiling, recipes) in CUES.items():
            contour = None
            if profile == "D":
                if key not in QUIET:
                    continue
                recipe, target, ceiling, *contour = QUIET[key]
            else:
                recipe = recipes[i]
            # Recreate the previous mix first so the comparison can undo only
            # the level adjustment and keep all four source sounds unchanged.
            if profile == "B" and key in ("on", "off"):
                target, ceiling = -33, -15.5
            x = mix(recipe,target,ceiling,contour)*amplitude(TRIM[profile])
            if profile == "B" and key in EDIT_DB:
                x *= amplitude(EDIT_DB[key])
            if key == "hover":
                if profile in ("B", "D"):
                    reference = np.mean([event_level(samples["B", edit]) for edit in EDIT_DB])
                    x *= HOVER_RATIO * amplitude(reference - event_level(x) - (3 if profile == "D" else 0))
                else:
                    x *= .5  # Preserve the independent A and C auditions.
            if key in OUTER_CUES:
                x *= amplitude(OUTER_LUFS - event_level(x))
            wav = folder / (key+".wav")
            sf.write(wav, x, RATE, subtype="PCM_24")
            y, sr = sf.read(wav)
            assert sr == RATE and abs(y).max() < .5 and y[0]==y[-1]==0
            stat = metrics(y)
            level_db = event_level(y)
            if key in OUTER_CUES:
                assert abs(level_db - OUTER_LUFS) < .01
            # A numeric editor and a physical footer button share the push WAV.
            # The one-row reset is quieter than the footer undo.
            if key == "push":
                stat["footer_db"] = round(OUTER_LUFS - level_db, 2)
            if key == "undo":
                stat["row_db"] = round(EDITS_LUFS - level_db, 2)
            if contour:
                stat.update(low_pass_hz=contour[1], fade_exponent=contour[2])
            meta["events"][profile+"/"+key] = {"label":name, "recipe":recipe, **stat}
            pcm = np.rint(y*32767).astype("<i2")
            web[profile][key] = {"name":name, "ms":stat["ms"], "pcm":base64.b64encode(pcm.tobytes()).decode(),
                                 "footer":stat.get("footer_db",0), "row":stat.get("row_db",0)}
            samples[profile,key] = y
    for profile in PROFILES:
        demo = sequence(samples, profile, DEMO, 6.7)
        sf.write(OUT / f"demo-{profile}.wav", demo, RATE, subtype="PCM_24")
        print(profile, PROFILES[profile],metrics(demo))
    assert all(len(samples["B",key]) <= RATE * .06 for key in ("on","off"))
    for key in QUIET.keys() - {"hover"}:
        old = samples["C" if key == "tab" else "B",key]
        new = samples["D",key]
        assert len(new) < len(old) / 2
        if key not in OUTER_CUES:
            assert level(new) < level(old)*amplitude(-6)
    assert np.allclose(samples["D","hover"], samples["B","hover"]*amplitude(-3), atol=2**-22)
    assert level(samples["D","hover"]) < level(samples["D","push"])
    assert abs(db(level(samples["D","tab"])) - db(level(samples["B","on"]))) < 2
    sf.write(OUT/"quick-D.wav", sequence(samples, "D", QUICK, 2.5), RATE, subtype="PCM_24")
    sf.write(OUT/"level-check.wav", sequence(samples, "B", COMPARE, 4.4)*DEFAULTS["volume"]/100, RATE, subtype="PCM_24")
    sf.write(OUT/"zones.wav", sequence(samples, "B", ZONES, 4.6)*DEFAULTS["volume"]/100, RATE, subtype="PCM_24")
    check = [(120,"hover"), (520,"on"), (920,"off"), (1320,"up"), (1800,"on"), (2200,"off")]
    sf.write(OUT/"switch-check.wav", sequence(samples, "B", check, 2.6), RATE, subtype="PCM_24")
    (OUT/"measurements.json").write_text(json.dumps(meta,ensure_ascii=False,indent=2),encoding="utf8")
    files = [*sorted((OUT/"audio").glob("*/*.wav")), *sorted(OUT.glob("demo-?.wav")), OUT/"switch-check.wav", OUT/"quick-D.wav", OUT/"level-check.wav",
             OUT/"zones.wav", *sorted(RAW.glob("*/*.ogg"))]
    with ThreadPoolExecutor(4) as pool:
        result=dict(pool.map(probe,files))
    loudness={Path(k).stem[-1]:v["LUFS"] for k,v in result.items() if "LUFS" in v}
    def measured(key):
        path = OUT/"audio"/voice("B",key)/(key+".wav")
        return result[path.relative_to(ROOT).as_posix()]["lufs_400ms"]
    edits = [measured(key) for key in EDIT_DB]
    assert max(edits) - min(edits) <= .3, edits
    assert measured("hover") < measured("tick") < min(edits) <= max(edits) < measured("push") < measured("snap")
    outer = {key:measured(key) for key in OUTER_CUES}
    outer["footer"] = measured("push") + web[voice("B","push")]["push"]["footer"]
    assert all(abs(v - OUTER_LUFS) <= .1 for v in outer.values()), outer
    print("B external controls, LUFS over 400 ms", outer)
    print("B repeated edits, LUFS over 400 ms", dict(zip(EDIT_DB, edits)))
    # B and D now differ only in the contact sound. Do not normalize the
    # whole program and raise the other thirteen actions to compensate.
    assert abs(loudness["B"]-loudness["D"]) < .5 and max(loudness["B"],loudness["D"]) < min(loudness["A"],loudness["C"]), loudness
    print("Demo LUFS",loudness)
    (OUT/"probe.json").write_text(json.dumps(result,indent=2),encoding="utf8")
    for pack in PACKS.values():
        shutil.copyfile(RAW / pack / "License.txt", OUT / f"{pack} - License.txt")
    with zipfile.ZipFile(OUT/"tablet-sounds.zip","w",zipfile.ZIP_DEFLATED) as z:
        for path in [*sorted((OUT/"audio").glob("*/*.wav")), *sorted(OUT.glob("* - License.txt")), OUT/"measurements.json", OUT/"probe.json"]:
            z.write(path,path.relative_to(OUT))
    chosen = DEFAULTS["preset"]
    with zipfile.ZipFile(OUT/"selected-sounds.zip","w",zipfile.ZIP_DEFLATED) as z:
        for key in CUES:
            z.write(OUT/"audio"/voice(chosen,key)/(key+".wav"),key+".wav")
        for path in [*sorted(OUT.glob("* - License.txt")), OUT/"measurements.json"]:
            z.write(path,path.name)
    return web


def build(web):
    original = (OUT.parent/"handdrawn/echo-tablet.html").read_text(encoding="utf8")
    assert "storage:'echo.handdrawn'" in original and "field_" in original
    tablet = original.replace("storage:'echo.handdrawn'", "storage:'echo.sound-demo'")
    tablet = tablet.replace("</body>", "<script>"+(HERE/"bridge.js").read_text(encoding="utf8")+"</script></body>")
    data = json.dumps(dict(sounds=web, demo=DEMO, quick=QUICK, comparison=COMPARE, zones=ZONES, profiles=PROFILES, defaults=DEFAULTS, tablet=tablet),
                      ensure_ascii=False,separators=(",",":")).replace("<","\\u003c")
    page = (HERE/"studio.html").read_text(encoding="utf8")
    page = page.replace("/*STYLE*/",(HERE/"studio.css").read_text(encoding="utf8"))
    page = page.replace("/*APP*/",(HERE/"studio.js").read_text(encoding="utf8")).replace("@PAYLOAD@",data)
    (OUT/"echo-sound.html").write_text(page,encoding="utf8")
    print("Offline listening page", len(page.encode("utf8")), "bytes")


if __name__ == "__main__":
    build(render())
