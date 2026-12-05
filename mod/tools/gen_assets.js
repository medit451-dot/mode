#!/usr/bin/env node
/*
 * Generates every non-code resource of the mod: textures (procedural pixel art), block states, models, item models,
 * loot tables, recipes, tags, the world preset, loot chests and sounds.json.
 * Usage: node tools/gen_assets.js   (writes into src/main/resources)
 */
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const NS = 'wheelislands';
const ROOT = path.join(__dirname, '..', 'src', 'main', 'resources');
const A = (...p) => path.join(ROOT, 'assets', NS, ...p);
const D = (...p) => path.join(ROOT, 'data', NS, ...p);

function write(file, content) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, content);
}
const json = (file, obj) => write(file, JSON.stringify(obj, null, 2) + '\n');

// ------------------------------------------------------------------ PNG writer
const CRC = (() => {
  const t = new Uint32Array(256);
  for (let n = 0; n < 256; n++) {
    let c = n;
    for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
    t[n] = c >>> 0;
  }
  return t;
})();
function crc32(buf) {
  let c = 0xffffffff;
  for (const b of buf) c = CRC[(c ^ b) & 255] ^ (c >>> 8);
  return (c ^ 0xffffffff) >>> 0;
}
function chunk(type, data) {
  const len = Buffer.alloc(4);
  len.writeUInt32BE(data.length);
  const td = Buffer.concat([Buffer.from(type), data]);
  const crc = Buffer.alloc(4);
  crc.writeUInt32BE(crc32(td));
  return Buffer.concat([len, td, crc]);
}
function encodePng(t) {
  const raw = Buffer.alloc((t.w * 4 + 1) * t.h);
  for (let y = 0; y < t.h; y++) {
    raw[y * (t.w * 4 + 1)] = 0;
    Buffer.from(t.d.buffer, y * t.w * 4, t.w * 4).copy(raw, y * (t.w * 4 + 1) + 1);
  }
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(t.w, 0);
  ihdr.writeUInt32BE(t.h, 4);
  ihdr[8] = 8; ihdr[9] = 6; ihdr[10] = 0; ihdr[11] = 0; ihdr[12] = 0;
  return Buffer.concat([
    Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]),
    chunk('IHDR', ihdr), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0)),
  ]);
}

// ------------------------------------------------------------------ pixel helpers
function rng(seed) {
  let s = seed >>> 0;
  return () => (s = (Math.imul(s, 1664525) + 1013904223) >>> 0) / 4294967296;
}
const mk = (w = 16, h = 16) => ({ w, h, d: new Uint8Array(w * h * 4) });
const px = (t, x, y, c) => {
  if (x < 0 || y < 0 || x >= t.w || y >= t.h) return;
  const i = (y * t.w + x) * 4;
  t.d[i] = c[0]; t.d[i + 1] = c[1]; t.d[i + 2] = c[2]; t.d[i + 3] = c.length > 3 ? c[3] : 255;
};
const shade = (c, f) => [0, 1, 2].map((i) => Math.max(0, Math.min(255, Math.round(c[i] * f))));
const rect = (t, x, y, w, h, c) => { for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) px(t, x + i, y + j, c); };
const fillNoise = (t, base, seed, amt = 0.12) => {
  const r = rng(seed);
  for (let y = 0; y < t.h; y++) for (let x = 0; x < t.w; x++) px(t, x, y, shade(base, 1 - amt / 2 + r() * amt));
};
function planks(base, seed) {
  const t = mk();
  fillNoise(t, base, seed, 0.14);
  for (let y = 0; y < 16; y += 4) {
    for (let x = 0; x < 16; x++) px(t, x, y + 3, shade(base, 0.62));
    const off = (y / 4) % 2 ? 5 : 11;
    for (let k = 0; k < 3; k++) px(t, off, y + k, shade(base, 0.7));
  }
  return t;
}
function bricks(base, seed, mortar = [150, 150, 150]) {
  const t = mk();
  const r = rng(seed);
  for (let y = 0; y < 16; y++) {
    for (let x = 0; x < 16; x++) {
      const row = Math.floor(y / 4);
      const off = row % 2 ? 4 : 0;
      const isMortar = y % 4 === 3 || (x + off) % 8 === 7;
      px(t, x, y, isMortar ? shade(mortar, 0.9 + r() * 0.2) : shade(base, 0.9 + r() * 0.2));
    }
  }
  return t;
}
function metal(base, seed) {
  const t = mk();
  fillNoise(t, base, seed, 0.1);
  for (let i = 0; i < 16; i++) { px(t, i, 0, shade(base, 1.25)); px(t, 0, i, shade(base, 1.2)); px(t, i, 15, shade(base, 0.6)); px(t, 15, i, shade(base, 0.65)); }
  for (const [x, y] of [[2, 2], [13, 2], [2, 13], [13, 13]]) { px(t, x, y, shade(base, 1.4)); px(t, x + 1, y + 1, shade(base, 0.5)); }
  return t;
}
function glyph(t, rows, color, ox, oy) {
  rows.forEach((row, j) => [...row].forEach((ch, i) => { if (ch === '#') px(t, ox + i, oy + j, color); else if (ch === 'o') px(t, ox + i, oy + j, shade(color, 0.55)); }));
}
function gear(t, cx, cy, r, color, hole = 2) {
  for (let y = 0; y < t.h; y++) for (let x = 0; x < t.w; x++) {
    const dx = x - cx, dy = y - cy, d = Math.sqrt(dx * dx + dy * dy);
    const ang = Math.atan2(dy, dx);
    const tooth = Math.cos(ang * 8) > 0.2 ? 1.6 : 0;
    if (d <= r + tooth && d > hole) px(t, x, y, d > r - 1.2 ? shade(color, 1.15) : shade(color, 0.85 + 0.2 * Math.cos(ang)));
  }
}
const save = (rel, t) => write(A('textures', rel), encodePng(t));

const BRONZE = [176, 118, 52], COPPER = [200, 110, 70], GOLD = [240, 200, 70], WOOD = [150, 112, 62], STONE = [128, 128, 128];
const DARK_STONE = [80, 82, 88], IRON = [190, 194, 200], RED = [190, 50, 50];

// ------------------------------------------------------------------ block textures
const GLYPHS = {
  town_hall: ['...##...', '..####..', '.######.', '########', '.#.##.#.', '.#.##.#.', '.######.'],
  barracks: ['#.....#.', '.#...#..', '..#.#...', '...#....', '..#.#...', '.#...#..', '#.....#.'],
  arsenal: ['..#..#..', '.######.', '#.####.#', '..####..', '..####..', '.#.##.#.', '#......#'],
  warehouse: ['########', '#......#', '#.####.#', '#.#..#.#', '#.####.#', '#......#', '########'],
  house: ['...##...', '..####..', '.######.', '########', '.#....#.', '.#.##.#.', '.#.##.#.'],
  sawmill: ['#.#.#.#.', '########', '........', '########', '.#.#.#.#', '########', '........'],
  foundry: ['..#.....', '.###....', '..#..##.', '...#####', '..######', '.#######', '########'],
  mechanical_farm: ['#..#..#.', '#..#..#.', '#..#..#.', '########', '.#.#.#.#', '#.#.#.#.', '########'],
  port: ['...#....', '..###...', '...#....', '#..#..#.', '#######.', '.#####..', '..###...'],
  signal_tower: ['...##...', '..#..#..', '.#.##.#.', '#.#..#.#', '..#..#..', '..#..#..', '..####..'],
  watchtower: ['#.#..#.#', '########', '.#....#.', '.#.##.#.', '.#.##.#.', '.#....#.', '.######.'],
};
function building(id, side, glyphColor, topBase, topKind) {
  const t = side();
  rect(t, 3, 3, 10, 10, shade(side === null ? STONE : [60, 50, 40], 1));
  const g = mk();
  for (let i = 0; i < t.d.length; i++) g.d[i] = t.d[i];
  rect(g, 3, 3, 10, 10, [40, 34, 30]);
  for (let i = 3; i < 13; i++) { px(g, i, 3, [200, 160, 80]); px(g, i, 12, [200, 160, 80]); px(g, 3, i, [200, 160, 80]); px(g, 12, i, [200, 160, 80]); }
  glyph(g, GLYPHS[id], glyphColor, 4, 4);
  save(`block/${id}_side.png`, g);
  save(`block/${id}_top.png`, topKind(topBase));
}
const blockSpecs = {
  town_hall: [() => planks([160, 120, 70], 11), [250, 220, 120], [150, 60, 50], (b) => planks(b, 21)],
  barracks: [() => bricks([140, 90, 80], 12), [235, 235, 235], [100, 100, 100], (b) => bricks(b, 22)],
  arsenal: [() => metal([120, 125, 135], 13), [255, 150, 60], [100, 105, 115], (b) => metal(b, 23)],
  warehouse: [() => planks([140, 105, 60], 14), [230, 200, 140], [130, 95, 55], (b) => planks(b, 24)],
  house: [() => planks([170, 130, 80], 15), [255, 240, 200], [175, 70, 55], (b) => planks(b, 25)],
  sawmill: [() => planks([150, 110, 60], 16), [220, 220, 225], [140, 100, 55], (b) => planks(b, 26)],
  foundry: [() => bricks([95, 90, 90], 17, [60, 58, 58]), [255, 140, 40], [80, 78, 78], (b) => bricks(b, 27, [60, 58, 58])],
  mechanical_farm: [() => planks([150, 120, 70], 18), [140, 220, 90], [110, 85, 50], (b) => planks(b, 28)],
  port: [() => planks([110, 85, 60], 19), [120, 190, 255], [105, 80, 55], (b) => planks(b, 29)],
  signal_tower: [() => bricks([135, 135, 140], 20), [255, 220, 90], [120, 120, 125], (b) => bricks(b, 30)],
  watchtower: [() => bricks([125, 125, 130], 31), [255, 255, 255], [115, 115, 120], (b) => bricks(b, 32)],
};
for (const [id, [side, gc, top, tk]] of Object.entries(blockSpecs)) building(id, side, gc, top, tk);

save('block/bronze_block.png', (() => { const t = metal(BRONZE, 40); for (let i = 4; i < 12; i++) { px(t, i, 8, shade(BRONZE, 0.7)); px(t, 8, i, shade(BRONZE, 0.7)); } return t; })());
save('block/fortress_wall.png', bricks([120, 120, 125], 41, [90, 90, 95]));
save('block/fortress_gate.png', (() => { const t = metal([70, 72, 78], 42); for (let x = 2; x < 16; x += 4) rect(t, x, 0, 2, 16, [40, 40, 44]); for (let y = 3; y < 16; y += 6) rect(t, 0, y, 16, 2, [55, 56, 60]); return t; })());
save('block/kingdom_core.png', (() => { const t = metal(GOLD, 43); rect(t, 3, 3, 10, 10, [50, 30, 20]); glyph(t, ['#.#.#.#.', '########', '########', '.######.', '..####..', '..####..', '.######.'], GOLD, 4, 4); return t; })());
save('block/control_point.png', (() => { const t = mk(); fillNoise(t, [90, 62, 36], 44, 0.2); rect(t, 0, 0, 16, 3, GOLD); return t; })());
save('block/control_flag.png', (() => { const t = mk(); fillNoise(t, RED, 45, 0.08); for (let i = 0; i < 16; i++) { px(t, i, 0, GOLD); px(t, i, 15, GOLD); } glyph(t, ['...##...', '..####..', '.######.', '..####..', '...##...'], GOLD, 4, 5); return t; })());
save('block/wheel_core.png', (() => { const t = metal(BRONZE, 46); gear(t, 8, 8, 5, COPPER, 1); return t; })());
save('block/wheel_console_top.png', (() => { const t = metal([60, 62, 70], 47); for (let i = 0; i < 4; i++) rect(t, 2 + i * 3, 3, 2, 4, [230, 80 + i * 40, 50]); rect(t, 3, 10, 10, 3, [90, 200, 110]); return t; })());
save('block/wheel_console_side.png', metal(BRONZE, 48));
save('block/wheel_lamp_off.png', (() => { const t = metal([90, 70, 40], 49); rect(t, 3, 3, 10, 10, [70, 65, 55]); return t; })());
save('block/wheel_lamp_on.png', (() => { const t = metal([120, 90, 40], 50); rect(t, 3, 3, 10, 10, [255, 230, 120]); rect(t, 5, 5, 6, 6, [255, 255, 220]); return t; })());
save('block/cannon_side.png', (() => {
  const t = metal([80, 84, 92], 61);
  rect(t, 2, 6, 12, 4, [55, 58, 64]);                    // barrel
  rect(t, 2, 6, 12, 1, [120, 124, 132]);                 // barrel highlight
  rect(t, 11, 5, 3, 6, [45, 47, 52]);                    // muzzle
  rect(t, 3, 11, 9, 4, [110, 80, 50]);                   // carriage
  for (const [x, y] of [[4, 12], [10, 12]]) { px(t, x, y, [40, 40, 44]); px(t, x, y + 1, [40, 40, 44]); }
  return t;
})());
save('block/cannon_top.png', (() => {
  const t = metal([90, 94, 102], 62);
  rect(t, 5, 5, 6, 6, [50, 52, 58]);                     // bore
  rect(t, 6, 6, 4, 4, [30, 31, 34]);
  for (const [x, y] of [[2, 2], [13, 2], [2, 13], [13, 13]]) px(t, x, y, [140, 144, 150]);
  return t;
})());
save('item/cannonball.png', (() => {
  const t = mk();
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const d = Math.hypot(x - 7.5, y - 7.5);
    if (d <= 5.6) px(t, x, y, d > 4.6 ? [40, 42, 48] : shade([70, 72, 80], 0.85 + 0.3 * (1 - d / 5.6)));
  }
  px(t, 5, 5, [150, 155, 165]); px(t, 6, 4, [130, 135, 145]);
  return t;
})());
save('block/cogwheel_base.png', metal([110, 80, 50], 51));
save('block/windmill_generator.png', (() => { const t = planks([140, 100, 60], 52); rect(t, 6, 6, 4, 4, BRONZE); return t; })());
save('item/gear_icon.png', (() => { const t = mk(); gear(t, 8, 8, 6, BRONZE, 2); return t; })());
save('item/wheel_icon.png', (() => { const t = mk(); gear(t, 8, 8, 6.5, GOLD, 1.5); for (let i = 0; i < 8; i++) { const a = i * Math.PI / 4; px(t, Math.round(8 + Math.cos(a) * 4), Math.round(8 + Math.sin(a) * 4), [120, 70, 30]); } return t; })());

// ------------------------------------------------------------------ item textures
function diag(t, x0, y0, len, color, w = 1) { for (let i = 0; i < len; i++) for (let k = 0; k < w; k++) px(t, x0 + i, y0 - i + k, color); }
save('item/royal_charter.png', (() => { const t = mk(); rect(t, 3, 2, 10, 12, [235, 220, 175]); rect(t, 3, 2, 10, 1, [190, 160, 100]); rect(t, 3, 13, 10, 1, [190, 160, 100]); for (let y = 4; y < 10; y += 2) rect(t, 5, y, 6, 1, [110, 80, 50]); rect(t, 6, 11, 4, 2, RED); return t; })());
save('item/command_staff.png', (() => { const t = mk(); diag(t, 3, 13, 9, [120, 85, 45], 1); diag(t, 4, 13, 9, [90, 60, 30], 1); rect(t, 11, 1, 3, 3, [60, 220, 150]); px(t, 12, 2, [220, 255, 240]); return t; })());
save('item/spear.png', (() => { const t = mk(); diag(t, 2, 14, 10, [120, 85, 45], 1); diag(t, 11, 5, 3, IRON, 1); px(t, 13, 2, [235, 235, 240]); px(t, 14, 1, [235, 235, 240]); px(t, 12, 3, [215, 215, 225]); return t; })());
save('item/bronze_sword.png', (() => { const t = mk(); diag(t, 5, 11, 8, BRONZE, 2); diag(t, 3, 13, 3, [100, 70, 40], 1); px(t, 4, 9, [80, 55, 30]); px(t, 5, 10, [80, 55, 30]); return t; })());
function ship(sail, hull) {
  const t = mk();
  rect(t, 2, 10, 12, 3, hull); rect(t, 3, 13, 10, 1, shade(hull, 0.7)); rect(t, 1, 9, 2, 1, hull); rect(t, 13, 9, 2, 1, hull);
  rect(t, 8, 2, 1, 8, [90, 60, 30]);
  for (let y = 3; y < 9; y++) rect(t, 4, y, 4, 1, sail);
  for (let y = 4; y < 9; y++) rect(t, 9, y, 3, 1, shade(sail, 0.9));
  return t;
}
save('item/scout_ship.png', ship([240, 240, 240], [150, 105, 60]));
save('item/transport_ship.png', ship([200, 220, 245], [140, 100, 58]));
save('item/trade_ship.png', ship([245, 200, 70], [130, 92, 54]));
save('item/war_ship.png', ship([190, 50, 50], [90, 70, 52]));

// ------------------------------------------------------------------ entity textures (64x64 humanoid skins)
function skin(p) {
  const t = mk(64, 64);
  const skinC = p.skin || [225, 175, 140];
  rect(t, 0, 0, 32, 16, skinC);                       // head
  rect(t, 8, 0, 8, 8, p.hair);                        // top of head
  rect(t, 8, 8, 8, 2, p.hair); rect(t, 0, 8, 8, 4, p.hair); rect(t, 16, 8, 8, 4, p.hair); rect(t, 24, 8, 8, 16, p.hair);
  rect(t, 8, 10, 8, 6, skinC);
  px(t, 10, 12, [30, 30, 40]); px(t, 13, 12, [30, 30, 40]); rect(t, 11, 14, 2, 1, [150, 90, 80]);
  if (p.helmet) { rect(t, 8, 0, 8, 8, p.helmet); rect(t, 0, 8, 32, 3, p.helmet); rect(t, 8, 8, 8, 1, shade(p.helmet, 0.7)); }
  if (p.mask) rect(t, 8, 13, 8, 3, p.mask);
  rect(t, 16, 16, 24, 16, p.tunic);                   // body
  rect(t, 16, 29, 24, 2, p.belt);
  rect(t, 22, 22, 4, 4, p.accent);                    // chest emblem
  rect(t, 40, 16, 16, 16, p.tunic);                   // arms
  rect(t, 40, 26, 16, 6, skinC);
  rect(t, 0, 16, 16, 16, p.pants);                    // legs
  rect(t, 0, 28, 16, 4, p.boots);
  const r = rng(77);
  for (let y = 0; y < 32; y++) for (let x = 0; x < 56; x++) { const i = (y * 64 + x) * 4; if (t.d[i + 3]) { const f = 0.94 + r() * 0.12; t.d[i] = Math.min(255, t.d[i] * f); t.d[i + 1] = Math.min(255, t.d[i + 1] * f); t.d[i + 2] = Math.min(255, t.d[i + 2] * f); } }
  return t;
}
const SKINS = {
  swordsman: { hair: [90, 60, 35], tunic: [150, 150, 160], pants: [80, 80, 90], boots: [50, 40, 30], belt: [90, 60, 30], accent: [210, 190, 90] },
  archer: { hair: [60, 40, 25], tunic: [70, 110, 60], pants: [90, 75, 50], boots: [50, 40, 30], belt: [80, 55, 30], accent: [200, 220, 120], helmet: [60, 95, 55] },
  spearman: { hair: [120, 90, 50], tunic: [160, 120, 80], pants: [100, 80, 60], boots: [60, 45, 30], belt: [70, 50, 30], accent: [235, 235, 235] },
  heavy: { hair: [50, 50, 55], tunic: [120, 125, 135], pants: [100, 105, 115], boots: [60, 62, 70], belt: [60, 60, 66], accent: [255, 150, 60], helmet: [105, 108, 118] },
  knight: { hair: [40, 40, 45], tunic: [200, 205, 215], pants: [160, 165, 175], boots: [90, 92, 100], belt: [200, 170, 60], accent: [220, 40, 40], helmet: [185, 190, 200] },
  scout: { hair: [100, 70, 40], tunic: [95, 85, 60], pants: [75, 70, 50], boots: [55, 45, 35], belt: [60, 50, 35], accent: [150, 200, 150], helmet: [85, 75, 55] },
  engineer: { hair: [70, 50, 30], tunic: [170, 120, 60], pants: [90, 80, 70], boots: [60, 50, 40], belt: [120, 80, 40], accent: [255, 210, 70], mask: [60, 60, 70] },
  siege: { hair: [40, 30, 25], tunic: [95, 60, 45], pants: [70, 55, 45], boots: [40, 35, 30], belt: [70, 45, 30], accent: [255, 120, 40], skin: [190, 150, 120], helmet: [80, 70, 65] },
};
for (const [k, p] of Object.entries(SKINS)) save(`entity/soldier/${k}.png`, skin(p));

save('misc/white.png', (() => { const t = mk(); rect(t, 0, 0, 16, 16, [255, 255, 255]); return t; })());

// mod icon
save('icon.png', (() => {
  const t = mk(128, 128);
  const cx = 64, cy = 64;
  for (let y = 0; y < 128; y++) for (let x = 0; x < 128; x++) {
    const dx = x - cx, dy = y - cy, d = Math.hypot(dx, dy);
    if (d > 60) { px(t, x, y, [30, 60, 110]); continue; }
    if (d > 52) { px(t, x, y, shade(BRONZE, 1.1 + 0.2 * Math.sin(Math.atan2(dy, dx) * 8))); continue; }
    const sector = Math.floor(((Math.atan2(dy, dx) + Math.PI) / (Math.PI * 2)) * 16);
    const col = [[232, 195, 46], [123, 192, 67], [79, 109, 143], [217, 162, 91]][sector % 4];
    px(t, x, y, d < 10 ? shade(COPPER, 1.1) : shade(col, 0.85 + 0.15 * ((sector % 2) ? 1 : 0.8)));
  }
  return t;
})());

// ------------------------------------------------------------------ models / blockstates / items
const modelBlock = (name, obj) => json(A('models', 'block', name + '.json'), obj);
const state = (name, variants) => json(A('blockstates', name + '.json'), { variants });
const blockItem = (name) => json(A('models', 'item', name + '.json'), { parent: `${NS}:block/${name}` });
const flatItem = (name, parent = 'minecraft:item/generated') => json(A('models', 'item', name + '.json'), { parent, textures: { layer0: `${NS}:item/${name}` } });

const BUILDINGS = Object.keys(blockSpecs);
for (const id of BUILDINGS) {
  const name = id;
  modelBlock(name, { parent: 'minecraft:block/cube_column', textures: { end: `${NS}:block/${id}_top`, side: `${NS}:block/${id}_side` } });
  state(name, { '': { model: `${NS}:block/${name}` } });
  blockItem(name);
}
const cubeAll = (name, tex) => {
  modelBlock(name, { parent: 'minecraft:block/cube_all', textures: { all: `${NS}:block/${tex}` } });
  state(name, { '': { model: `${NS}:block/${name}` } });
  blockItem(name);
};
cubeAll('bronze_block', 'bronze_block');
cubeAll('fortress_wall', 'fortress_wall');
cubeAll('kingdom_core', 'kingdom_core');
cubeAll('wheel_core', 'wheel_core');
modelBlock('cannon', { parent: 'minecraft:block/cube_bottom_top', textures: { top: `${NS}:block/cannon_top`, side: `${NS}:block/cannon_side`, bottom: `${NS}:block/cannon_side` } });
// one variant for every ammo value: the barrel does not change shape when it is loaded
state('cannon', { '': { model: `${NS}:block/cannon` } });
blockItem('cannon');
modelBlock('wheel_console', { parent: 'minecraft:block/cube_bottom_top', textures: { top: `${NS}:block/wheel_console_top`, side: `${NS}:block/wheel_console_side`, bottom: `${NS}:block/wheel_console_side` } });
state('wheel_console', { '': { model: `${NS}:block/wheel_console` } });
blockItem('wheel_console');
modelBlock('wheel_lamp_off', { parent: 'minecraft:block/cube_all', textures: { all: `${NS}:block/wheel_lamp_off` } });
modelBlock('wheel_lamp_on', { parent: 'minecraft:block/cube_all', textures: { all: `${NS}:block/wheel_lamp_on` } });
state('wheel_lamp', { 'lit=false': { model: `${NS}:block/wheel_lamp_off` }, 'lit=true': { model: `${NS}:block/wheel_lamp_on` } });
json(A('models', 'item', 'wheel_lamp.json'), { parent: `${NS}:block/wheel_lamp_off` });

// control point: a pole with a flag
modelBlock('control_point', {
  textures: { pole: `${NS}:block/control_point`, flag: `${NS}:block/control_flag`, particle: `${NS}:block/control_point` },
  elements: [
    { from: [7, 0, 7], to: [9, 16, 9], faces: { north: { uv: [0, 0, 2, 16], texture: '#pole' }, south: { uv: [0, 0, 2, 16], texture: '#pole' }, east: { uv: [0, 0, 2, 16], texture: '#pole' }, west: { uv: [0, 0, 2, 16], texture: '#pole' }, up: { uv: [0, 0, 2, 2], texture: '#pole' }, down: { uv: [0, 0, 2, 2], texture: '#pole' } } },
    { from: [9, 7, 7.5], to: [16, 15, 8.5], faces: { north: { uv: [0, 0, 16, 16], texture: '#flag' }, south: { uv: [0, 0, 16, 16], texture: '#flag' }, up: { uv: [0, 0, 16, 1], texture: '#flag' }, down: { uv: [0, 0, 16, 1], texture: '#flag' } } },
    { from: [4, 0, 4], to: [12, 2, 12], faces: { north: { uv: [0, 0, 8, 2], texture: '#pole' }, south: { uv: [0, 0, 8, 2], texture: '#pole' }, east: { uv: [0, 0, 8, 2], texture: '#pole' }, west: { uv: [0, 0, 8, 2], texture: '#pole' }, up: { uv: [0, 0, 8, 8], texture: '#pole' }, down: { uv: [0, 0, 8, 8], texture: '#pole' } } },
  ],
});
state('control_point', { '': { model: `${NS}:block/control_point` } });
blockItem('control_point');

// cogwheel: base plate + axle (the spinning gear is drawn by the block entity renderer)
const cubeFaces = (tex) => Object.fromEntries(['north', 'south', 'east', 'west', 'up', 'down'].map((f) => [f, { texture: tex }]));
modelBlock('cogwheel', {
  textures: { base: `${NS}:block/cogwheel_base`, particle: `${NS}:block/cogwheel_base` },
  elements: [
    { from: [0, 0, 0], to: [16, 2, 16], faces: cubeFaces('#base') },
    { from: [7, 2, 7], to: [9, 8, 9], faces: cubeFaces('#base') },
  ],
});
state('cogwheel', { 'powered=false': { model: `${NS}:block/cogwheel` }, 'powered=true': { model: `${NS}:block/cogwheel` } });
json(A('models', 'item', 'cogwheel.json'), { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:item/gear_icon` } });
modelBlock('windmill_generator', {
  textures: { wood: `${NS}:block/windmill_generator`, particle: `${NS}:block/windmill_generator` },
  elements: [
    { from: [2, 0, 2], to: [14, 10, 14], faces: cubeFaces('#wood') },
    { from: [6, 10, 6], to: [10, 14, 10], faces: cubeFaces('#wood') },
  ],
});
state('windmill_generator', { '': { model: `${NS}:block/windmill_generator` } });
blockItem('windmill_generator');

// fortress gate = fence gate with custom texture
const gateModels = { closed: 'template_fence_gate', open: 'template_fence_gate_open', wall: 'template_fence_gate_wall', wall_open: 'template_fence_gate_wall_open' };
for (const [k, parent] of Object.entries(gateModels)) modelBlock('fortress_gate' + (k === 'closed' ? '' : '_' + k), { parent: 'minecraft:block/' + parent, textures: { texture: `${NS}:block/fortress_gate` } });
{
  const variants = {};
  const rot = { south: 0, west: 90, north: 180, east: 270 };
  for (const facing of Object.keys(rot)) for (const open of [false, true]) for (const wall of [false, true]) {
    const model = 'fortress_gate' + (wall ? (open ? '_wall_open' : '_wall') : open ? '_open' : '');
    variants[`facing=${facing},in_wall=${wall},open=${open},powered=false`] = { model: `${NS}:block/${model}`, y: rot[facing], uvlock: true };
    variants[`facing=${facing},in_wall=${wall},open=${open},powered=true`] = { model: `${NS}:block/${model}`, y: rot[facing], uvlock: true };
  }
  state('fortress_gate', variants);
}
blockItem('fortress_gate');
json(A('models', 'item', 'gear_icon.json'), { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:item/gear_icon` } });
json(A('models', 'item', 'wheel_icon.json'), { parent: 'minecraft:item/generated', textures: { layer0: `${NS}:item/wheel_icon` } });
for (const n of ['royal_charter', 'scout_ship', 'transport_ship', 'trade_ship', 'war_ship', 'cannonball']) flatItem(n);
for (const n of ['command_staff', 'spear', 'bronze_sword']) flatItem(n, 'minecraft:item/handheld');

// ------------------------------------------------------------------ loot tables for blocks
const NO_DROP = new Set(['kingdom_core', 'control_point', 'wheel_core', 'wheel_console', 'wheel_lamp']);
const ALL_BLOCKS = [...BUILDINGS, 'bronze_block', 'fortress_wall', 'fortress_gate', 'kingdom_core', 'control_point', 'wheel_core', 'wheel_console', 'wheel_lamp', 'cogwheel', 'windmill_generator', 'cannon'];
for (const id of ALL_BLOCKS) {
  if (NO_DROP.has(id)) continue;
  json(D('loot_tables', 'blocks', id + '.json'), {
    type: 'minecraft:block',
    pools: [{ rolls: 1, entries: [{ type: 'minecraft:item', name: `${NS}:${id}` }], conditions: [{ condition: 'minecraft:survives_explosion' }] }],
  });
}
// chests of the islands
const entry = (name, weight, min, max) => ({ type: 'minecraft:item', name, weight, functions: [{ function: 'minecraft:set_count', count: { min, max } }] });
json(D('loot_tables', 'chests', 'island_treasure.json'), {
  type: 'minecraft:chest',
  pools: [
    { rolls: { min: 3, max: 6 }, entries: [entry('minecraft:gold_ingot', 12, 2, 8), entry('minecraft:iron_ingot', 14, 3, 10), entry('minecraft:copper_ingot', 12, 3, 12), entry('minecraft:emerald', 6, 1, 4), entry('minecraft:coal', 10, 4, 12), entry('minecraft:bread', 10, 3, 9), entry('minecraft:oak_log', 8, 6, 16), entry('minecraft:diamond', 2, 1, 2), entry('minecraft:golden_apple', 2, 1, 1), entry('minecraft:arrow', 8, 8, 24)] },
    { rolls: { min: 0, max: 1 }, entries: [entry(`${NS}:bronze_sword`, 5, 1, 1), entry(`${NS}:spear`, 5, 1, 1), entry(`${NS}:cogwheel`, 4, 1, 3), entry(`${NS}:royal_charter`, 1, 1, 1)] },
  ],
});
json(D('loot_tables', 'chests', 'island_rare.json'), {
  type: 'minecraft:chest',
  pools: [
    { rolls: { min: 4, max: 7 }, entries: [entry('minecraft:diamond', 8, 2, 5), entry('minecraft:emerald', 10, 4, 10), entry('minecraft:gold_block', 5, 1, 3), entry('minecraft:iron_block', 5, 1, 3), entry('minecraft:enchanted_golden_apple', 1, 1, 1), entry('minecraft:name_tag', 4, 1, 1), entry('minecraft:ancient_debris', 2, 1, 2), entry('minecraft:netherite_scrap', 2, 1, 2)] },
    { rolls: 1, entries: [entry(`${NS}:command_staff`, 5, 1, 1), entry(`${NS}:scout_ship`, 4, 1, 1), entry(`${NS}:windmill_generator`, 5, 1, 1), entry(`${NS}:bronze_block`, 6, 4, 12), entry(`${NS}:cannon`, 3, 1, 1), entry(`${NS}:cannonball`, 6, 4, 12)] },
  ],
});

// ------------------------------------------------------------------ recipes
const ing = (s) => (s.startsWith('#') ? { tag: s.slice(1) } : { item: s });
const recipes = [
  ['bronze_block', 'shapeless', null, null, ['minecraft:copper_ingot', 'minecraft:copper_ingot', 'minecraft:copper_ingot', 'minecraft:copper_ingot', 'minecraft:iron_ingot'], 2],
  ['cogwheel', 'shaped', [' C ', 'CIC', ' C '], { C: 'minecraft:copper_ingot', I: 'minecraft:iron_ingot' }, null, 2],
  ['windmill_generator', 'shaped', ['PPP', 'PGP', 'BBB'], { P: '#minecraft:planks', G: `${NS}:cogwheel`, B: 'minecraft:iron_ingot' }, null, 1],
  ['town_hall', 'shaped', ['LLL', 'SGS', 'SSS'], { L: '#minecraft:logs', S: 'minecraft:stone_bricks', G: 'minecraft:gold_ingot' }, null, 1],
  ['barracks', 'shaped', ['PPP', 'SIS', 'LLL'], { P: '#minecraft:planks', S: 'minecraft:stone_bricks', I: 'minecraft:iron_ingot', L: '#minecraft:logs' }, null, 1],
  ['arsenal', 'shaped', ['III', 'BSB', 'SSS'], { I: 'minecraft:iron_ingot', B: `${NS}:bronze_block`, S: 'minecraft:stone_bricks' }, null, 1],
  ['warehouse', 'shaped', ['PPP', 'PCP', 'PPP'], { P: '#minecraft:planks', C: 'minecraft:chest' }, null, 1],
  ['house', 'shaped', ['PPP', 'PDP', 'LLL'], { P: '#minecraft:planks', D: 'minecraft:oak_door', L: '#minecraft:logs' }, null, 1],
  ['sawmill', 'shaped', ['III', 'GAG', 'PPP'], { I: 'minecraft:iron_ingot', G: `${NS}:cogwheel`, A: 'minecraft:iron_axe', P: '#minecraft:planks' }, null, 1],
  ['foundry', 'shaped', ['SSS', 'GFG', 'SSS'], { S: 'minecraft:stone_bricks', G: `${NS}:cogwheel`, F: 'minecraft:furnace' }, null, 1],
  ['mechanical_farm', 'shaped', ['PPP', 'GHG', 'DDD'], { P: '#minecraft:planks', G: `${NS}:cogwheel`, H: 'minecraft:iron_hoe', D: 'minecraft:dirt' }, null, 1],
  ['port', 'shaped', ['LLL', 'PBP', 'LLL'], { L: '#minecraft:logs', P: '#minecraft:planks', B: 'minecraft:oak_boat' }, null, 1],
  ['signal_tower', 'shaped', [' B ', ' L ', 'SSS'], { B: 'minecraft:bell', L: '#minecraft:logs', S: 'minecraft:stone_bricks' }, null, 1],
  ['watchtower', 'shaped', ['SCS', 'SLS', 'SSS'], { S: 'minecraft:stone_bricks', C: 'minecraft:crossbow', L: 'minecraft:ladder' }, null, 1],
  ['fortress_wall', 'shaped', ['SIS', 'SSS'], { S: 'minecraft:stone_bricks', I: 'minecraft:iron_nugget' }, null, 4],
  ['fortress_gate', 'shaped', ['IPI', 'IPI'], { I: 'minecraft:iron_ingot', P: '#minecraft:planks' }, null, 1],
  ['cannon', 'shaped', ['III', 'BGB', 'SSS'], { I: 'minecraft:iron_ingot', B: `${NS}:bronze_block`, G: 'minecraft:gunpowder', S: 'minecraft:stone_bricks' }, null, 1],
  ['cannonball', 'shapeless', null, null, ['minecraft:iron_nugget', 'minecraft:iron_nugget', 'minecraft:gunpowder'], 4],
  ['royal_charter', 'shapeless', null, null, ['minecraft:paper', 'minecraft:paper', 'minecraft:gold_ingot', 'minecraft:feather'], 1],
  ['command_staff', 'shaped', [' E ', ' S ', ' S '], { E: 'minecraft:emerald', S: 'minecraft:stick' }, null, 1],
  ['spear', 'shaped', ['  C', ' S ', 'S  '], { C: 'minecraft:copper_ingot', S: 'minecraft:stick' }, null, 1],
  ['bronze_sword', 'shaped', ['C', 'C', 'S'], { C: 'minecraft:copper_ingot', S: 'minecraft:stick' }, null, 1],
  ['scout_ship', 'shaped', [' W ', 'PPP', 'P P'], { W: '#minecraft:wool', P: '#minecraft:planks' }, null, 1],
  ['transport_ship', 'shapeless', null, null, [`${NS}:scout_ship`, '#minecraft:planks', '#minecraft:planks', '#minecraft:planks', '#minecraft:planks'], 1],
  ['trade_ship', 'shapeless', null, null, [`${NS}:transport_ship`, 'minecraft:chest', 'minecraft:chest', 'minecraft:gold_ingot', 'minecraft:gold_ingot'], 1],
  ['war_ship', 'shapeless', null, null, [`${NS}:transport_ship`, 'minecraft:iron_ingot', 'minecraft:iron_ingot', 'minecraft:iron_ingot', 'minecraft:iron_ingot', 'minecraft:gunpowder', 'minecraft:gunpowder'], 1],
];
for (const [id, type, pattern, key, ingredients, count] of recipes) {
  const r = type === 'shaped'
    ? { type: 'minecraft:crafting_shaped', category: 'misc', pattern, key: Object.fromEntries(Object.entries(key).map(([k, v]) => [k, ing(v)])), result: { item: `${NS}:${id}`, count } }
    : { type: 'minecraft:crafting_shapeless', category: 'misc', ingredients: ingredients.map(ing), result: { item: `${NS}:${id}`, count } };
  json(D('recipes', id + '.json'), r);
}

// ------------------------------------------------------------------ tags
const pick = ['bronze_block', 'cannon', 'arsenal', 'foundry', 'signal_tower', 'watchtower', 'fortress_wall', 'fortress_gate', 'cogwheel', 'wheel_console', 'wheel_lamp'];
const axe = ['town_hall', 'barracks', 'warehouse', 'house', 'sawmill', 'mechanical_farm', 'port', 'windmill_generator'];
write(path.join(ROOT, 'data', 'minecraft', 'tags', 'blocks', 'mineable', 'pickaxe.json'), JSON.stringify({ replace: false, values: pick.map((n) => `${NS}:${n}`) }, null, 2));
write(path.join(ROOT, 'data', 'minecraft', 'tags', 'blocks', 'mineable', 'axe.json'), JSON.stringify({ replace: false, values: axe.map((n) => `${NS}:${n}`) }, null, 2));

// ------------------------------------------------------------------ world preset "Create: Wheel Islands"
json(D('worldgen', 'world_preset', 'wheel_islands.json'), {
  dimensions: {
    'minecraft:overworld': { type: 'minecraft:overworld', generator: { type: `${NS}:wheel_islands`, biome_source: { type: `${NS}:wheel_islands` } } },
    'minecraft:the_nether': { type: 'minecraft:the_nether', generator: { type: 'minecraft:noise', settings: 'minecraft:nether', biome_source: { type: 'minecraft:multi_noise', preset: 'minecraft:nether' } } },
    'minecraft:the_end': { type: 'minecraft:the_end', generator: { type: 'minecraft:noise', settings: 'minecraft:end', biome_source: { type: 'minecraft:the_end' } } },
  },
});
write(path.join(ROOT, 'data', 'minecraft', 'tags', 'worldgen', 'world_preset', 'normal.json'), JSON.stringify({ replace: false, values: [`${NS}:wheel_islands`] }, null, 2));
write(path.join(ROOT, 'data', 'minecraft', 'tags', 'worldgen', 'world_preset', 'extended.json'), JSON.stringify({ replace: false, values: [`${NS}:wheel_islands`] }, null, 2));

// ------------------------------------------------------------------ sounds (mapped onto vanilla sound events - no audio files needed)
const ev = (name) => ({ sounds: [{ name, type: 'event' }], subtitle: 'subtitles.wheelislands.generic' });
json(A('sounds.json'), {
  'wheel.spin': ev('minecraft:block.piston.extend'),
  'wheel.stop': ev('minecraft:block.anvil.land'),
  mechanism: ev('minecraft:block.chain.hit'),
  'event.good': ev('minecraft:ui.toast.challenge_complete'),
  'event.bad': ev('minecraft:entity.wither.spawn'),
  'event.sea': ev('minecraft:block.conduit.activate'),
  'event.special': ev('minecraft:ui.toast.challenge_complete'),
  'war.declare': ev('minecraft:event.raid.horn'),
  alarm: ev('minecraft:block.bell.use'),
  recruit: ev('minecraft:entity.villager.work_armorer'),
  capture: ev('minecraft:ui.toast.challenge_complete'),
  'cannon.fire': ev('minecraft:entity.generic.explode'),
  'cannon.load': ev('minecraft:block.iron_trapdoor.close'),
});
console.log('assets generated in', ROOT);
