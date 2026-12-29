import { existsSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { fileURLToPath, pathToFileURL } from 'node:url';
import { dirname } from 'node:path';
import { loadEffect, renderFrames } from '../../work/pixelfx-main/tools/lib/fxlib.mjs';
import { encodePNG } from '../../work/pixelfx-main/tools/lib/png.mjs';

import { PAL } from '../../work/pixelfx-main/src/core/color.js';

// Only layout dimensions are available to status orbits. Any lingering attempt
// to use a preview sprite's mask or pixels fails during export.
const geometry = new Proxy({w:24, y:-38}, {
    get(target, key) {
        if (!(key in target)) throw new Error('Unexpected actor access: ' + String(key));
        return target[key];
    }
});
const cues = {
    'impacts/heavy-landing': {options:{palette:PAL.dust, stone:'#6e5a40'}, frameSlice:[0,38]},
    'water/splash': {options:{palette:PAL.water, stone:false}, frameSlice:[5,55]},
    'water/ripples': {options:{palette:PAL.water}},
    'arcane/time-stop': {options:{palette:PAL.gold}, frameSlice:[0,84]},
    'holy/divine-shield': {options:{palette:PAL.cyber}},
    'fire/fire-ring': {options:{palette:PAL.fire}, frameSlice:[9,54]},
    'impacts/blunt-hit': {options:{palette:PAL.dust, warm:'#ffc764', dust:'#b89f78', clod:'#6e5a40'}, frameSlice:[0,23]},
    'melee/spin-slash': {options:{palette:PAL.gold, sparks:PAL.ember}, frameSlice:[0,21]},
    'melee/heavy-cleave': {options:{palette:PAL.gold, stone:'#6e5a40'}, frameSlice:[6,28]},
    'lightning/lightning-strike': {options:{palette:PAL.volt}, frameSlice:[22,56]},
    'lightning/thunderclap': {options:{palette:PAL.cyber, reach:84}, frameSlice:[3,34]},
    'nature/root-snare': {options:{palette:PAL.wood, glow:PAL.leaf}, frameSlice:[0,64]},
    'explosions/implosion': {options:{palette:PAL.gold}, frameSlice:[0,46]},
    'explosions/plasma-explosion': {options:{palette:PAL.cyber, accent:PAL.gold}, frameSlice:[0,33]},
    'status/stunned': {options:{palette:PAL.gold, actor:geometry}},
    'holy/blessing': {options:{palette:PAL.gold}},
    'ui/confetti': {options:{palette:['#f0b424','#7cc048','#ffe066','#36a2e0','#f2701f','#fff6c4','#b47c40']},
        frameSlice:[4,68]},
};

const ids = [
    'critters/butterfly', 'fire/flame-pillar', 'ice/frost-nova',
    'impacts/bullet-impact', 'impacts/crit-hit', 'impacts/hit-spark', 'impacts/parry',
    'lightning/zap-hit', 'melee/sword-slash', 'nature/acid-splash', 'nature/earth-spike',
    'nature/spore-burst', 'nature/vine-whip', 'pickups/chest-open', 'pickups/coin-spin', 'pickups/collect-burst',
    'projectiles/bullet-tracer', 'projectiles/muzzle-pistol', 'projectiles/muzzle-shotgun',
    'projectiles/muzzle-pistol-residue', 'projectiles/muzzle-shotgun-residue',
    'spawn/coin-drop', 'spawn/summon-rise', 'status/poisoned', 'status/slowed',
    'ui/coin-collect', 'ui/combo-counter', 'ui/crit-number', 'ui/heart-lost',
    ...Object.keys(cues),
];
const root = new URL('../src/main/resources/art/pixelfx/',import.meta.url);

// Game sprites supply the chest, wallet and combo text. Keep the surrounding
// animation, including dust emitted by the dissolving preview chest.
const omittedPasses = {
    'water/ripples': ['surface(p, C, t);'],
    'status/slowed': ['if (lag > 0.05) p.outline(a.mask, a.x - 1 - Math.round(2 * lag), a.y, C[5], 0.55 * lag);'],
    'holy/divine-shield': ['if (A) for (const [x, y] of shapeOf(A).out) p.light(x, y, C[5], 0.3);'],
    'fire/fire-ring': ['scorch(p);'],
    'lightning/lightning-strike': [
        [/const dark = 0\.5 \* smooth[\s\S]*?(?=sigil\(p, t, C, charge\(\), false\);)/g, ''],
        'scorch(p, 0, 0, 12, T0, fade);',
    ],
    'lightning/thunderclap': [
        'for (const b of bolts) if (b.down && t >= b.t0) scorch(p, b.x1, 0, 9, Math.pow(clamp(1 - (t - b.t0) / 1.1), 1.3), 1 - smooth(1.4, 1.85, t));',
        'if (a >= 0 && a < 0.07) p.mask(A.mask, A.x, A.y, a < 0.035 ? WHITE : C[6]);',
    ],
    'status/stunned': [['if (it.near === far)', 'if (it.bird || it.near === far)']],
    'holy/blessing': [
        ['A = o.actor, S = A ? shapeOf(A) : null', 'S = {x:0, y:0}'],
        ['S.at(x, y)', 'false'],
        [/\/\/ light catching the top of the head[\s\S]*?(?=\/\/ the floor catches it)/g, ''],
    ],
    'ui/confetti': ['popper(p, pp.x, pp.y, pp.a, k, C, 1 - seg(t, 2.5, 2.9));'],
    'pickups/chest-open': [
        'L.draw(p, sh.dx, -sh.hop);',
        'for (const b of bits) if (!b.done) p.px(b.x, b.y, b.td - t < 0.04 ? (b.c === W[0] ? C[3] : C[6]) : b.c);',
        'blobShadow(p, 0, 15, 1 - smooth(T_POOF, T_POOF + 0.2, t));',
    ],
};

// The flash and spill follow the barrel. Smoke, ejecta and pellet streaks
// share the firing point and angle sampled once, before recoil kicks in.
function muzzleLayers(source, id) {
    function guard(start, end, condition) {
        const first = source.indexOf(start);
        const last = source.indexOf(end, first + start.length);
        if (first < 0 || last < 0) throw new Error('Missing muzzle passes in ' + id);
        source = source.slice(0, first) + 'if (' + condition + ') {\n'
            + source.slice(first, last) + '}\n' + source.slice(last);
    }
    guard('cloud(p, list,', '// the flash:', 'o.residue');
    guard('// the flash:', id.endsWith('shotgun') ? '// the pellets:' : 'ps.draw(p);', '!o.residue');
    guard(id.endsWith('shotgun') ? '// the pellets:' : 'ps.draw(p);', '// light:', 'o.residue');
    guard('// light:', '\n    },', '!o.residue');
    if (!source.includes('smoke.update(dt);')) throw new Error('Missing smoke clock in ' + id);
    return source.replace('smoke.update(dt);', 'smoke.update(dt * 2.5);');
}

async function gameplayModule(effect) {
    const {id, mod} = effect;
    const muzzle = id.startsWith('projectiles/muzzle-');
    if (!muzzle && !(id in omittedPasses) && id !== 'ui/combo-counter' && id !== 'ui/coin-collect') return mod;
    let source = readFileSync(effect.file, 'utf8').replaceAll('\r\n', '\n');
    if (muzzle) {
        source = muzzleLayers(source, id);
    } else if (id in omittedPasses) {
        for (const entry of omittedPasses[id]) {
            const [pass, replacement] = Array.isArray(entry) ? entry : [entry, '{}'];
            if (source.split(pass).length !== 2) throw new Error('Unexpected drawing pass in ' + id + ': ' + pass);
            source = source.replace(pass, replacement);
        }
    } else {
        const drawPass = id === 'ui/combo-counter' ? 'drawWord(p,' : 'if (open > 0.04)';
        if (!source.includes(drawPass)) throw new Error('Missing HUD drawing pass: ' + id);
        source = source.replaceAll(drawPass, id === 'ui/combo-counter' ? 'skipPreviewWord(p,' : 'if (false)');
    }
    const adapted = source
        .replace(/from "(\.\.?\/[^"]+)"/g, (_, path) => 'from "' + new URL(path,pathToFileURL(effect.file)).href + '"');
    return import('data:text/javascript;base64,' + Buffer.from(adapted + '\nfunction skipPreviewWord() {}').toString('base64'));
}

// Legacy strips have timed transparent lead-ins and tails. Preserve their
// frame numbers and fade the boundary art through those slots on rebuild.
function fadeLegacyEdges(frames) {
    const visible = ({clear}) => clear.some((v,i) => i%4 === 3 && v);
    const first = frames.findIndex(visible), last = frames.findLastIndex(visible);
    if (first < 0) return;
    for (let i=0; i<frames.length; i++) {
        if (i >= first && i <= last) continue;
        const edge = i < first ? first : last;
        const pixels = frames[edge].clear;
        const alpha = 0.5 ** Math.abs(i-edge);
        const faded = frames[i].clear;
        faded.set(pixels);
        for (let j=3; j<faded.length; j+=4) faded[j] = Math.ceil(pixels[j]*alpha);
    }
}

const index = [];
for (const id of ids) {
    const effect = await loadEffect(id.replace(/-residue$/, ''));
    // Disable resolveOptions' stockActor fallback, independent of the preview flag.
    const mod = {...await gameplayModule(effect), meta:{...effect.meta, actor:false}};
    if (id.startsWith('status/') && id !== 'status/stunned') mod.draw = () => {};
    const cue = cues[id];
    // The game's own actor appears when the source animation breaks the ground.
    let meta = id === 'spawn/summon-rise' ? {...effect.meta, duration:1.03} : effect.meta;
    const options = {actor:id === 'status/slowed' ? geometry : false, ...cue?.options};
    if (id === 'ui/crit-number') options.text = '';
    if (effect.id.startsWith('projectiles/muzzle-')) {
        options.residue = id.endsWith('-residue');
        if (!options.residue) meta = {...meta, duration:.24};
    }
    const {w,h,frames: rendered,fps} = renderFrames({...effect,mod,meta},{actor:false,bg:'none',options});
    // The in-game lid is already open on E. Start with visible coins at the mouth.
    const frames = rendered.slice(...(cue?.frameSlice ?? (id === 'pickups/chest-open' ? [28] : [])));
    if (!cue && id !== 'status/slowed') fadeLegacyEdges(frames);
    if (!frames.length || frames.some(({clear}) => !clear.some((v,i) => i%4 === 3 && v))
            || frames.some(({clear}) => !clear.some((v,i) => i%4 === 3 && !v)))
        throw new Error('Empty or opaque strip: ' + id);
    const cols = Math.ceil(Math.sqrt(frames.length*h/w));
    const width = cols*w, height = Math.ceil(frames.length/cols)*h;
    const atlas = new Uint8Array(width*height*4);
    frames.forEach(({clear},i) => {
        const x = (i%cols)*w, y = Math.floor(i/cols)*h;
        for (let row=0; row<h; row++) {
            atlas.set(clear.subarray(row*w*4,(row+1)*w*4), ((y+row)*width+x)*4);
        }
    });
    const path = fileURLToPath(new URL(id+'.png',root));
    mkdirSync(dirname(path),{recursive:true});
    // Keep the shipped legacy art byte-for-byte unless explicitly rebuilding it.
    if (cue || id === 'status/slowed' || !existsSync(path) || process.argv.includes('--rebuild-legacy'))
        writeFileSync(path,encodePNG(width,height,atlas));
    index.push(id+'='+[w,h,cols,frames.length,...meta.origin,fps].join(','));
    console.log(id,w+'x'+h,frames.length+' frames');
}
// These crate effects are hand-authored for the game.
index.splice(1, 0, 'fire/crate-burst=128,96,6,27,64,48,30');
index.splice(index.findIndex(entry => entry.startsWith('impacts/parry='))+1, 0,
    'impacts/wood-crate-break=56,52,4,12,28,26,25');
index.splice(index.findIndex(entry => entry.startsWith('nature/acid-splash='))+1, 0,
    'nature/crate-acid-pool=88,88,8,65,44,44,20');
index.splice(index.findIndex(entry => entry.startsWith('nature/earth-spike=')), 0, 'nature/garden-mist=76,76,6,30,38,38,20');
writeFileSync(new URL('atlas.properties',root),index.join('\n')+'\n');
