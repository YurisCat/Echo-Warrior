// node scripts/asset-tools/generate-hammer-arc.mjs <patch-gg/pixelfx checkout>
import { mkdirSync, writeFileSync } from "node:fs";
import { join, resolve } from "node:path";
import { fileURLToPath, pathToFileURL } from "node:url";

const lib = resolve(process.argv[2]);
const { createFrame, painterFor, composite, rng, hex } = await import(pathToFileURL(join(lib, "src/core/index.js")));
const { bowed, zigzag, stroke, trace } = await import(pathToFileURL(join(lib, "src/fx/lightning/_lib.js")));
const { encodePNG } = await import(pathToFileURL(join(lib, "tools/lib/png.mjs")));
const root = fileURLToPath(new URL("../../common/src/mainline/resources/assets/echo_warrior/", import.meta.url));
const dir = join(root, "textures/particle/viking_hammer_arc");
mkdirSync(dir, { recursive: true });
mkdirSync(join(root, "particles"), { recursive: true });
const palette = ["#131c40", "#21325a", "#35538d", "#537cce", "#8cbcff", "#c2ddff", "#eaf5ff", "#f8fdff"].map(hex);
const textures = [];

// Both anchors sit at the middle of the left/right edges. The client spans the quad between the mobs.
const size = 96, center = size / 2;
for (let shape = 0; shape < 4; shape++) {
  const random = rng(821, shape);
  const bolt = bowed(random, 0, center, size - 1, center, -8 - (shape % 2) * 4, .17, 0);
  const trunk = bolt.paths[0].pts;
  for (const [fraction, dx, dy] of [[.30, 17, -19], [.63, 27, 14]]) {
    const [x, y] = trunk[Math.floor(trunk.length * fraction)];
    bolt.paths.push({ pts: zigzag(random, x, y, x + dx, y + dy, .12, 0).paths[0].pts, w: .49 });
  }
  for (let age = 0; age < 3; age++) {
    const frame = createFrame(size, size);
    const p = painterFor(frame);
    if (age < 2) stroke(p, bolt, age === 0 ? 1 : .62, palette, 1.12, { a: age === 0 ? 1 : .76, light: .085 });
    else trace(p, trunk, hex("#7395d2"), .48, Math.floor(trunk.length * .4));
    const name = `${shape}_${age}`;
    const rgba = composite(frame, new Uint8ClampedArray(size * size * 4), null);
    writeFileSync(join(dir, `${name}.png`), encodePNG(size, size, rgba));
    textures.push(`echo_warrior:viking_hammer_arc/${name}`);
  }
}
writeFileSync(join(root, "particles/viking_hammer_arc.json"), JSON.stringify({ textures }, null, 2) + "\n");
