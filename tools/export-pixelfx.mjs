import { mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { fileURLToPath, pathToFileURL } from 'node:url';
import { dirname } from 'node:path';
import { loadEffect, renderFrames } from '../../work/pixelfx-main/tools/lib/fxlib.mjs';
import { encodePNG } from '../../work/pixelfx-main/tools/lib/png.mjs';

const ids = [
    'critters/butterfly', 'fire/flame-pillar', 'ice/frost-nova',
    'impacts/bullet-impact', 'impacts/crit-hit', 'impacts/hit-spark', 'impacts/parry',
    'lightning/zap-hit', 'melee/sword-slash', 'nature/acid-splash', 'nature/earth-spike',
    'nature/spore-burst', 'nature/vine-whip', 'pickups/chest-open', 'pickups/coin-spin', 'pickups/collect-burst',
    'projectiles/bullet-tracer', 'projectiles/muzzle-pistol', 'projectiles/muzzle-shotgun',
    'projectiles/muzzle-pistol-residue', 'projectiles/muzzle-shotgun-residue',
    'spawn/coin-drop', 'spawn/summon-rise', 'status/poisoned', 'status/slowed',
    'ui/coin-collect', 'ui/combo-counter', 'ui/crit-number', 'ui/heart-lost',
];
const root = new URL('../src/main/resources/art/pixelfx/',import.meta.url);

// Game sprites supply the chest, wallet and combo text. Keep the surrounding
// animation, including dust emitted by the dissolving preview chest.
const omittedPasses = {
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
    if (id.startsWith('status/')) return {...mod, draw() {}};
    const muzzle = id.startsWith('projectiles/muzzle-');
    if (!muzzle && !(id in omittedPasses) && id !== 'ui/combo-counter' && id !== 'ui/coin-collect') return mod;
    let source = readFileSync(effect.file, 'utf8').replaceAll('\r\n', '\n');
    if (muzzle) {
        source = muzzleLayers(source, id);
    } else if (id in omittedPasses) {
        for (const pass of omittedPasses[id]) {
            if (source.split(pass).length !== 2) throw new Error('Unexpected drawing pass in ' + id + ': ' + pass);
            source = source.replace(pass, '{}');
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

const index = [];
for (const id of ids) {
    const effect = await loadEffect(id.replace(/-residue$/, ''));
    const mod = await gameplayModule(effect);
    // The game's own actor appears when the source animation breaks the ground.
    let meta = id === 'spawn/summon-rise' ? {...effect.meta, duration:1.03} : effect.meta;
    const options = id === 'ui/crit-number' ? {text:''} : {};
    if (effect.id.startsWith('projectiles/muzzle-')) {
        options.residue = id.endsWith('-residue');
        if (!options.residue) meta = {...meta, duration:.24};
    }
    const {w,h,frames: rendered,fps} = renderFrames({...effect,mod,meta},{actor:false,bg:'none',options});
    // The in-game lid is already open on E. Start with visible coins at the mouth.
    const frames = id === 'pickups/chest-open' ? rendered.slice(28) : rendered;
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
index.push('nature/garden-mist=76,76,6,30,38,38,20');
writeFileSync(new URL('atlas.properties',root),index.join('\n')+'\n');
