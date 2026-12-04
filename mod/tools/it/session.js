/*
 * Session tests against an already created world.
 *   node session.js wheel    - Alice spins the wheel (rights, range, double activation, cost, animation end, event)
 *   node session.js persist  - after a server restart: kingdoms, territories, wheel history and active event are still there
 */
const mineflayer = require('mineflayer');
const nbt = require('prismarine-nbt');
const net = require('net');
const mode = process.argv[2] || 'wheel';

function rcon(cmds) {
  return new Promise((resolve) => {
    const s = net.createConnection(25575, '127.0.0.1');
    let step = 0; const out = [];
    const pkt = (id, type, body) => { const b = Buffer.from(body); const p = Buffer.alloc(14 + b.length); p.writeInt32LE(10 + b.length, 0); p.writeInt32LE(id, 4); p.writeInt32LE(type, 8); b.copy(p, 12); s.write(p); };
    s.on('connect', () => pkt(1, 3, 'wi'));
    s.on('data', (d) => { if (step > 0) out.push(d.slice(12, d.length - 2).toString()); if (step < cmds.length) pkt(2, 2, cmds[step++]); else { s.end(); resolve(out); } });
  });
}
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
function mkBot(name) {
  const bot = mineflayer.createBot({ host: '127.0.0.1', port: 25565, username: name, version: '1.20.1', auth: 'offline' });
  bot.snap = null;
  bot._client.on('custom_payload', (p) => {
    if (p.channel === 'wheelislands:snapshot') nbt.parse(Buffer.from(p.data)).then((r) => { bot.snap = nbt.simplify(r.parsed); }).catch(() => {});
  });
  bot.act = (obj) => {
    const t = nbt.comp(Object.fromEntries(Object.entries(obj).map(([k, v]) => [k, typeof v === 'string' ? nbt.string(v) : typeof v === 'boolean' ? nbt.byte(v ? 1 : 0) : nbt.int(v)])));
    bot._client.write('custom_payload', { channel: 'wheelislands:action', data: nbt.writeUncompressed(t, 'big') });
  };
  return bot;
}
let failures = 0;
const check = (name, cond, extra = '') => { console.log((cond ? 'PASS ' : 'FAIL ') + name + (extra ? ' - ' + extra : '')); if (!cond) failures++; };

(async () => {
  const a = mkBot('Alice'), b = mkBot('Bob');
  await Promise.all([new Promise((r) => a.once('spawn', r)), new Promise((r) => b.once('spawn', r))]);
  await sleep(1500);
  await rcon(['effect give Alice minecraft:slow_falling 3000 1 true']);
  if (mode === 'wheel') {
    await rcon(['tp Alice 0 80 12']);
    await sleep(2500);
    a.act({ a: 'request' }); await sleep(600);
    const goldBefore = Number(a.snap.k.res[0]);
    a.act({ a: 'spin' }); await sleep(1200);
    a.act({ a: 'spin' }); await sleep(800); // second activation while spinning must be ignored
    a.act({ a: 'request' }); await sleep(600);
    check('Wheel is spinning (server state)', a.snap.wheel.spinning === 1);
    check('Cost charged exactly once', goldBefore - Number(a.snap.k.res[0]) === 32, `${goldBefore} -> ${a.snap.k.res[0]}`);
    check('Result chosen by server', a.snap.wheel.result >= 0 && a.snap.wheel.result < 16, String(a.snap.wheel.result));
    const result = a.snap.wheel.result;
    await sleep(23000);
    a.act({ a: 'request' }); await sleep(800);
    check('Spin finished', a.snap.wheel.spinning === 0);
    check('Selected event is active', a.snap.wheel.active.length === 1 && a.snap.wheel.active[0].event === result, JSON.stringify(a.snap.wheel.active));
    check('History stored', a.snap.wheel.history.length === 1);
    a.act({ a: 'spin' }); await sleep(800);
    a.act({ a: 'request' }); await sleep(600);
    check('Cooldown prevents a new spin', a.snap.wheel.spinning === 0 && a.snap.wheel.history.length === 1);
    console.log('event result index:', result);
  } else {
    a.act({ a: 'request' }); b.act({ a: 'request' }); await sleep(1200);
    check('Alice kingdom restored', a.snap && a.snap.has === 1 && a.snap.k.name === 'Northmark');
    check('Alice territories restored (6 after capital capture)', a.snap.k.territories.length === 6, String(a.snap.k.territories.length));
    check('Bob kingdom still exists (fallen, 0 territories)', b.snap && b.snap.has === 1 && b.snap.k.name === 'Southreach' && b.snap.k.territories.length === 0);
    check('Roles restored', a.snap.k.role === 0 && a.snap.k.members.length === 1);
    check('Wheel history restored', a.snap.wheel.history.length === 1);
    check('Active world event restored', a.snap.wheel.active.length === 1, JSON.stringify(a.snap.wheel.active));
    check('Cooldown restored', Number(a.snap.wheel.cooldownEnd) > Number(a.snap.now));
    const logKeys = (a.snap.log || []).map((l) => l.key).join(',');
    check('Event log restored', logKeys.includes('war_declared') && logKeys.includes('wheel_event'), logKeys);
    const rel = a.snap.k.relations.find((r) => r.name === 'Southreach');
    check('Diplomatic relation restored', !!rel);
    console.log('treasury', JSON.stringify(a.snap.k.res));
  }
  console.log(failures === 0 ? '\nALL CHECKS PASSED' : `\n${failures} CHECK(S) FAILED`);
  a.end(); b.end();
  process.exit(failures === 0 ? 0 : 1);
})().catch((e) => { console.error(e); process.exit(2); });
