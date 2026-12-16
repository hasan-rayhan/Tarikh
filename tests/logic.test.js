// Run: node tests/logic.test.js  — checks the calendar maths and holiday rules
const path = require('path');
const C = require(path.join(__dirname, '../www/cal.js'));
globalThis.Cal = C;
require(path.join(__dirname, '../www/holidays.js'));
const H = globalThis.Holidays;
C.setBdMonths(require(path.join(__dirname, '../www/data/hijri-bd.json')).months);
H.load(require(path.join(__dirname, '../www/data/holidays-bd.json')));
let fails = 0, passes = 0;
const eq = (name, got, want) => { const ok = JSON.stringify(got) === JSON.stringify(want); ok ? passes++ : (fails++, console.log('FAIL', name, 'got', JSON.stringify(got), 'want', JSON.stringify(want))); };
const d = (y, m, dd) => C.dayNum(y, m, dd);
const b = (y, m, dd) => { const x = C.toBangla(d(y, m, dd)); return [x.y, x.m, x.d]; };
const h = (y, m, dd) => { const x = C.toHijri(d(y, m, dd)); return [x.y, x.m, x.d]; };

// Bangla: Bangladesh revised calendar
eq('1 Boishakh 1433', b(2026, 4, 14), [1433, 1, 1]);
eq('day before = 30 Choitro 1432', b(2026, 4, 13), [1432, 12, 30]);
eq('21 Feb = 8 Falgun', b(2026, 2, 21), [1432, 11, 8]);
eq('26 Mar = 12 Choitro', b(2026, 3, 26), [1432, 12, 12]);
eq('16 Dec = 1 Poush', b(2026, 12, 16), [1433, 9, 1]);
eq('leap year: 14 Mar 2024 = 30 Falgun', b(2024, 3, 14), [1430, 11, 30]);
eq('leap year: 15 Mar 2024 = 1 Choitro', b(2024, 3, 15), [1430, 12, 1]);
eq('non-leap: 14 Mar 2025 = 29 Falgun', b(2025, 3, 14), [1431, 11, 29]);
eq('15 Mar 2025 = 1 Choitro', b(2025, 3, 15), [1431, 12, 1]);
// Hijri, Bangladesh
eq('5 Rajab 1448', h(2026, 12, 15), [1448, 7, 5]);
eq('1 Rajab 1448', h(2026, 12, 11), [1448, 7, 1]);
eq('27 Rajab (Shab-e-Meraj)', h(2027, 1, 6), [1448, 7, 27]);
eq('Eid-ul-Fitr 2025 in Bangladesh', h(2025, 3, 31), [1446, 10, 1]);
eq('Eid-ul-Adha 2025 in Bangladesh', h(2025, 6, 7), [1446, 12, 10]);
// round trips
let rt = 0;
for (let n = d(1950, 1, 1); n < d(2100, 1, 1); n++) for (const c of ['bn', 'hj']) { const x = C.toCal(c, n); if (C.fromCal(c, x.y, x.m, x.d) !== n) rt++; }
eq('round trips 1950-2100', rt, 0);
// month spans add up
let bad = 0;
for (let n = d(2000, 1, 1); n < d(2060, 1, 1); ) { const s = C.monthSpan('hj', n); if (s.len < 29 || s.len > 30) bad++; n = s.start + s.len; }
eq('every Hijri month has 29 or 30 days', bad, 0);
bad = 0;
for (let y = 1400; y < 1500; y++) { const L = C.banglaLengths(y); if (L.reduce((a, x) => a + x, 0) !== (C.isLeap(y + 594) ? 366 : 365)) bad++; }
eq('every Bangla year has 365/366 days', bad, 0);
eq('invalid Hijri date', C.fromHijri(1448, 7, 31), null);
// holidays
const pub = H.list(2027).filter(H.isPublic);
eq('2027 government holidays', pub.length, 29);
eq('2027 on Fri/Sat', pub.filter(e => [5, 6].includes(C.fromDayNum(e.day).w)).length, 7);
eq('2027 official dates unchanged', H.list(2027).filter(e => { const g = C.fromDayNum(e.day); return e.d !== `${g.y}-${String(g.m).padStart(2, '0')}-${String(g.d).padStart(2, '0')}`; }).length, 0);
for (const y of [2028, 2035, 2050]) {
  const l = H.list(y);
  eq(y + ' estimate has Victory Day', !!l.find(e => e.en === 'Victory Day'), true);
  eq(y + ' estimate has Eid-ul-Fitr', !!l.find(e => e.en === 'Eid-ul-Fitr'), true);
}
console.log(`${passes} passed, ${fails} failed`);
process.exit(fails ? 1 : 0);
