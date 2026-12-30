// Prüft Zeiten und Klingelfenster aus index.html.  Aufruf: node test/logik.mjs
import fs from 'node:fs';
import assert from 'node:assert/strict';
const html = fs.readFileSync(new URL('../app/assets/index.html', import.meta.url), 'utf8');
const js = [...html.matchAll(/<script>([\s\S]*?)<\/script>/g)].map(m => m[1]);
new Function(js[1]);
const L = new Function(js[0] + ';return {PHASEN,tagesplan,fenster,tagHeute,uhr}')();
const P = {start: '2027-01-02', first: 570, last: 1320};
const z = (tag, g = [], j = null) => L.tagesplan(tag, P, g, j).filter(s => !s.weg).map(s => L.uhr(s.t)).join(' ');
assert.equal(z(1), '9:30 11:30 13:30 15:30 17:30 19:30');
assert.equal(z(4), '9:30 12:00 14:30 17:00 19:30');
assert.equal(z(13), '9:30 12:30 15:30 18:30');
assert.equal(z(17), '9:30 14:30 19:30');
assert.equal(z(21), '9:30 19:30');
assert.equal(z(1, [575], 600), '9:35 11:35 13:35 15:35 17:35 19:35');
for (let tag = 1; tag <= 25; tag++) for (let j = 0; j < 1440; j += 7) {
  const p = L.PHASEN.find(x => tag <= x.bis), s = L.tagesplan(tag, P, [570], j);
  assert.equal(s.length, p.max);
  for (let i = 1; i < s.length; i++) assert.ok(s[i].t - s[i - 1].t >= p.abstand);
}
const f = (tage, ...d) => L.fenster(P, tage, new Date(...d));
assert.equal(f({}, 2026, 11, 30).length, 25);
assert.deepEqual(f({}, 2027, 0, 2, 9)[0], {von: '2027-01-02T09:30', bis: '2027-01-02T22:00', titel: 'Tablette 1 von 6'});
assert.deepEqual(f({1: [575]}, 2027, 0, 2, 9, 35)[0], {von: '2027-01-02T11:35', bis: '2027-01-02T22:00', titel: 'Tablette 2 von 6'});
// Tageshöchstmenge erreicht: heute klingelt nichts mehr, morgen geht es weiter
assert.equal(f({1: [570, 690, 810, 930, 1050, 1170]}, 2027, 0, 2, 20)[0].von, '2027-01-03T09:30');
// optionale zweite Tablette klingelt nur einmal
const o = f({21: [570]}, 2027, 0, 22, 10)[0]; assert.equal(o.von, '2027-01-22T19:30'); assert.equal(o.bis, o.von);
assert.equal(f({}, 2027, 0, 27).length, 0);
console.log('Logik in Ordnung');
