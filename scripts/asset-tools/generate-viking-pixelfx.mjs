// Usage: node scripts/asset-tools/generate-viking-pixelfx.mjs <patch-gg/pixelfx checkout>
import { mkdirSync, writeFileSync } from "node:fs";
import { join, resolve } from "node:path";
import { fileURLToPath, pathToFileURL } from "node:url";

if (!process.argv[2]) throw new Error("Supply the PixelFX checkout directory.");
const lib = resolve(process.argv[2]);
const { renderFrames, contactSheet } = await import(pathToFileURL(join(lib, "tools/lib/fxlib.mjs")));
const { encodePNG } = await import(pathToFileURL(join(lib, "tools/lib/png.mjs")));
const { hex, ease, TAU } = await import(pathToFileURL(join(lib, "src/core/index.js")));
const project = fileURLToPath(new URL("../../", import.meta.url));
const assets = join(project, "common/src/main/resources/assets/echo_warrior");
const preview = join(project, "build/viking-pixelfx/previews");
mkdirSync(preview, { recursive: true });

// Draw a top-down ring. The game places this sprite horizontally at the caster's waist.
function rageWave(p, t) {
  const u = Math.min(1, t / 0.50);
  if (u >= 1) return;
  // At 0.0375 blocks per texel the rim reaches the gameplay radius of 3.25 blocks.
  const radius = 5 + (3.25 / 0.0375 - 5) * ease.outCubic(u);
  const fade = Math.min(1, (1 - u) * 2.6);
  const red = hex("#c32432"), ember = hex("#ff6545"), hot = hex("#ffd29c");
  p.glowRing(0, 0, radius - 2, 6 - 3 * u, red, 0.45 * fade);
  for (let i = 0; i < 13; i++) {
    const a = TAU * i / 13 + (i % 3) * 0.012;
    const span = TAU / 13 * (1 - 0.78 * u * u);
    p.arc(0, 0, radius, 4.4 - 2.2 * u, a, a + span, ember, fade);
    p.arc(0, 0, radius - 2, 2, a + 0.015, a + span * 0.72, hot, fade * (1 - u));
    const ray = radius - 2 - (i % 4) * 1.4;
    const x = Math.cos(a), y = Math.sin(a);
    if (i % 3 !== 1 && u > 0.05) {
      const tail = 4.5 + 1.5 * (i % 5) * (1 - u);
      p.beam(x * ray - y * tail, y * ray + x * tail, x * (ray + tail), y * (ray + tail), 2.5, ember, fade);
      p.arc(0, 0, radius * (0.60 + 0.17 * u), 2, a - 0.18, a + span * 0.60, red, fade * (1 - u));
    }
  }
  if (u < 0.24) p.glow(0, 0, 20 * (1 - u / 0.24), hot, 0.6);
}

// Two opposing iron barbs bite in. The client draws the return path to the axe in world space.
function hookBite(p, t) {
  const u = Math.min(1, t / 0.35);
  if (u >= 1) return;
  const spacing = 2 + 5 * (1 - ease.outCubic(Math.min(1, u * 2)));
  const fade = Math.min(1, (1 - u) * 2.5);
  for (const side of [-1, 1]) {
    const x = side * spacing, y = side * 1.5;
    p.beam(x + side * 5, y - 6, x, y + 3, 3.2, hex("#4b3542"), fade);
    p.beam(x + side * 5, y - 6, x, y + 3, 1.7, hex("#fff0c9"), fade);
    p.tri(x, y + 4, x - side * 5, y - 3, x - side * 1.4, y, hex("#efa65e"), fade);
    p.line(x + side * 2, y - 2, x + side * 4, y - 5, hex("#d4edff"), fade);
    p.line(x + side * 5, y - 6, x + side * 6, y - 8, hex("#ac714c"), fade * 0.75);
  }
  const flash = Math.max(0, 1 - Math.abs(u - 0.34) * 4);
  p.glow(0, 0, 8, hex("#ff9752"), 0.54 * flash);
  if (flash > 0) p.beam(-4 * flash, 1, 4 * flash, -1, 1.5, hex("#fff6cb"), flash);
}

// Four inward-curving, separated strokes like the cartoon anger mark. One flat ink per sprite.
function angerVeins(p, ink) {
  p.sprite([
    "..r.r..", ".rr.rr.", "rr...rr", ".......",
    "rr...rr", ".rr.rr.", "..r.r..",
  ], {r: ink}, -3, -3);
}

for (const [name, size, ticks, draw] of [
  ["viking_rage_wave", 200, 10, rageWave],
  ["viking_hook_bite", 28, 7, hookBite],
  ["viking_rage_mote", 8, 1, p => angerVeins(p, "#a82131")],
]) {
  const meta = { name, fps: 20, duration: ticks / 20, size: [size, size], origin: [size / 2, size / 2],
    loop: false, tags: [], options: {}, bg: "dark" };
  const effect = { id: `viking/${name}`, meta, mod: { meta, draw } };
  const frames = renderFrames(effect, { actor: false });
  writeFileSync(join(preview, `${name}.png`), contactSheet(effect, frames, { max: ticks + 1, zoom: 2 }));
  const dir = join(assets, "textures/particle", name);
  mkdirSync(dir, { recursive: true });
  const textures = [];
  for (let i = 0; i < ticks; i++) {
    const frame = String(i).padStart(2, "0");
    writeFileSync(join(dir, `${frame}.png`), encodePNG(frames.w, frames.h, frames.frames[i].clear));
    textures.push(`echo_warrior:${name}/${frame}`);
  }
  mkdirSync(join(assets, "particles"), { recursive: true });
  writeFileSync(join(assets, "particles", `${name}.json`), JSON.stringify({ textures }, null, 2) + "\n");
}
