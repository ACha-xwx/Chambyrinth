// Bake upright PixelFX fire-ring tongues. The game places their roots on its circular hit area.
import { writeFileSync } from 'node:fs';
import { createFrame, painterFor, composite, hex } from '../../work/pixelfx-main/src/core/index.js';
import { meta } from '../../work/pixelfx-main/src/fx/fire/fire-ring.js';
import { flameTongue, hotFirst, LAYERS, BACK_LAYERS } from '../../work/pixelfx-main/src/fx/fire/_lib.js';
import { encodePNG } from '../../work/pixelfx-main/tools/lib/png.mjs';

const colors = hotFirst(meta.options.palette.map(hex));
const width = 20, height = 26, frames = 12, variants = 4;
const sheetWidth = width * frames;
const sheet = new Uint8Array(sheetWidth * height * variants * 4);
for (let row = 0; row < variants; row++) {
    for (let i = 0; i < frames; i++) {
        const frame = createFrame(width, height);
        const p = painterFor(frame);
        const phase = 2 * Math.PI * i / frames;
        const ripple = (rate, seed, offset = 0) =>
            .65 * Math.sin(phase + seed + offset) + .35 * Math.sin(2 * phase + rate + offset);
        const tall = 14 + row + 3 * Math.sin(phase + row);
        p.glow(10, 17, 8, colors[5], .18);
        flameTongue(p, 6, 22, 6 + Math.sin(phase), 2.3, -2, ripple, 4, colors, BACK_LAYERS);
        flameTongue(p, 11, 22, tall, 3.8, 2.8 * Math.sin(phase + row), ripple, row, colors, LAYERS);
        flameTongue(p, 15, 21, 6 + 3 * Math.cos(phase), 1.8, 1, ripple, 7, colors, BACK_LAYERS);
        const pixels = composite(frame, new Uint8ClampedArray(width * height * 4));
        for (let y = 0; y < height; y++) {
            sheet.set(pixels.subarray(y * width * 4, (y + 1) * width * 4),
                ((row * height + y) * sheetWidth + i * width) * 4);
        }
    }
}
writeFileSync(new URL('../src/main/resources/art/pixelfx/fire/slime-ring-flames.png', import.meta.url),
    encodePNG(sheetWidth, height * variants, sheet));
