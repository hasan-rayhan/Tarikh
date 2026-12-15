/* Bangladesh government holidays.
   Official lists come from data/holidays-bd.json. Holidays tied to the Hijri calendar (hj / rule)
   move with Bangladesh's moon sighting once the app knows it. For a year with no official list yet,
   an estimated list is built from the usual rules (fixed national days + Islamic days).
   HolidayStore.java does the same on Android; keep the two in step. */
(function (root) {
  'use strict';
  var C = root.Cal;
  var data = { years: {} }, cache = {};

  /* Bangla name for an English holiday name (Google's calendar gives English names) */
  var BN_RULES = [[['fitr','holiday'],'ঈদুল ফিতরের ছুটি'],[['fitr'],'ঈদুল ফিতর'],[['adha','holiday'],'ঈদুল আজহার ছুটি'],[['azha','holiday'],'ঈদুল আজহার ছুটি'],[['adha'],'ঈদুল আজহা'],[['azha'],'ঈদুল আজহা'],[['milad'],'ঈদে মিলাদুন্নবী (সা.)'],[['prophet'],'ঈদে মিলাদুন্নবী (সা.)'],[['barat'],'শবে বরাত'],[['qadr'],'শবে কদর'],[['meraj'],'শবে মেরাজ'],[['miraj'],'শবে মেরাজ'],[['ashura'],'আশুরা'],[['jumatul'],'জুমাতুল বিদা'],[['jamatul'],'জুমাতুল বিদা'],[['bidah'],'জুমাতুল বিদা'],[['mother language'],'শহীদ দিবস ও আন্তর্জাতিক মাতৃভাষা দিবস'],[['martyr'],'শহীদ দিবস ও আন্তর্জাতিক মাতৃভাষা দিবস'],[['shaheed'],'শহীদ দিবস ও আন্তর্জাতিক মাতৃভাষা দিবস'],[['independence'],'স্বাধীনতা ও জাতীয় দিবস'],[['bengali','new year'],'বাংলা নববর্ষ'],[['bangla','new year'],'বাংলা নববর্ষ'],[['boishakh'],'বাংলা নববর্ষ'],[['new year'],'ইংরেজি নববর্ষ'],[['may day'],'মে দিবস'],[['labour'],'মে দিবস'],[['buddha'],'বুদ্ধপূর্ণিমা'],[['janmashtami'],'জন্মাষ্টমী'],[['dashami'],'দুর্গাপূজা (বিজয়া দশমী)'],[['navami'],'দুর্গাপূজা (মহানবমী)'],[['durga'],'দুর্গাপূজা'],[['victory'],'বিজয় দিবস'],[['christmas'],'যিশু খ্রিষ্টের জন্মদিন (বড়দিন)'],[['uprising'],'জুলাই গণঅভ্যুত্থান দিবস'],[['july'],'জুলাই গণঅভ্যুত্থান দিবস'],[['revolution'],'জাতীয় বিপ্লব ও সংহতি দিবস'],[['solidarity'],'জাতীয় বিপ্লব ও সংহতি দিবস'],[['chaitra'],'চৈত্র সংক্রান্তি'],[['bank holiday'],'ব্যাংক হলিডে']];
  function bnName(en) {
    var l = String(en || '').toLowerCase();
    for (var i = 0; i < BN_RULES.length; i++) if (BN_RULES[i][0].every(function (k) { return l.indexOf(k) >= 0; })) return BN_RULES[i][1];
    return null;
  }
  var LATIN = /^[\x00-\x7F]*$/;
  function load(json) {
    try {
      var o = typeof json === 'string' ? JSON.parse(json) : json;
      if (o && o.years) {
        Object.keys(o.years).forEach(function (y) { (o.years[y] || []).forEach(function (e) { if (!e.n || LATIN.test(e.n)) e.n = bnName(e.en || e.n) || e.n || e.en; }); });
        data = o; cache = {}; return true;
      }
    } catch (e) {}
    return false;
  }
  function parseDay(s) { var p = String(s).split('-'); return C.dayNum(+p[0], +p[1], +p[2]); }

  /* nearest day near `near` whose Hijri date is (m, d) */
  function findHijri(m, d, near, range) {
    for (var k = 0; k <= range; k++) {
      var c = [near - k, near + k];
      for (var i = 0; i < 2; i++) { var h = C.toHijri(c[i]); if (h.m === m && h.d === d) return c[i]; }
    }
    return null;
  }
  /* last given weekday (0 Sun..6 Sat) of Hijri month m, for the month nearest `near` */
  function lastWeekdayOf(m, w, near) {
    for (var k = 0; k <= 20; k++) {
      var c = [near - k, near + k];
      for (var i = 0; i < 2; i++) {
        if (C.toHijri(c[i]).m !== m) continue;
        var sp = C.monthSpan('hj', c[i]);
        for (var n = sp.start + sp.len - 1; n >= sp.start; n--) if (C.fromDayNum(n).w === w) return n;
      }
    }
    return null;
  }
  var RULES = { lastFriRamadan: [9, 5], lastWedSafar: [2, 3] };

  /* the actual day of an entry: Hijri-based days follow the moon sighting when the app knows it */
  function dayOf(e) {
    var listed = e.d ? parseDay(e.d) : e.n0;
    if (!C.usingBd() && e.d) return listed;
    if (e.hj) { var b = findHijri(e.hj[0], e.hj[1], listed - (e.off || 0), 4); return b == null ? listed : b + (e.off || 0); }
    if (e.rule && RULES[e.rule]) { var r = lastWeekdayOf(RULES[e.rule][0], RULES[e.rule][1], listed); return r == null ? listed : r; }
    return listed;
  }

  /* estimated list for a year without an official one */
  function estimate(Y) {
    var out = [], start = C.dayNum(Y, 1, 1), end = C.dayNum(Y + 1, 1, 1);
    function add(n, name, en, t, extra) { if (n != null && n >= start && n < end) out.push(Object.assign({ n0: n, n: name, en: en, t: t, est: true }, extra || {})); }
    [['02-21', 'শহীদ দিবস ও আন্তর্জাতিক মাতৃভাষা দিবস', "Language Martyrs' Day", 'g'], ['03-26', 'স্বাধীনতা ও জাতীয় দিবস', 'Independence Day', 'g'],
     ['04-14', 'বাংলা নববর্ষ', 'Bangla New Year', 'e'], ['05-01', 'মে দিবস', 'May Day', 'g'], ['08-05', 'জুলাই গণঅভ্যুত্থান দিবস', 'July Mass Uprising Day', 'g'],
     ['11-07', 'জাতীয় বিপ্লব ও সংহতি দিবস', 'National Revolution and Solidarity Day', 'g'], ['12-16', 'বিজয় দিবস', 'Victory Day', 'g'],
     ['12-25', 'যিশু খ্রিষ্টের জন্মদিন (বড়দিন)', 'Christmas Day', 'g']].forEach(function (f) {
      var p = f[0].split('-'); add(C.dayNum(Y, +p[0], +p[1]), f[1], f[2], f[3]);
    });
    var HJ = [[10, 1, 'ঈদুল ফিতর', 'Eid-ul-Fitr', 'g', [-2, -1, 1, 2], 'ঈদুল ফিতরের ছুটি', 'Eid-ul-Fitr holiday'],
      [12, 10, 'ঈদুল আজহা', 'Eid-ul-Azha', 'g', [-2, -1, 1, 2, 3], 'ঈদুল আজহার ছুটি', 'Eid-ul-Azha holiday'],
      [3, 12, 'ঈদে মিলাদুন্নবী (সা.)', 'Eid-e-Miladunnabi', 'g'], [8, 15, 'শবে বরাত', 'Shab-e-Barat', 'e'],
      [9, 27, 'শবে কদর', 'Shab-e-Qadr', 'e'], [1, 10, 'আশুরা', 'Ashura', 'e']];
    for (var n = start - 40; n < end + 40; n++) {
      var h = C.toHijri(n);
      HJ.forEach(function (x) {
        if (h.m !== x[0] || h.d !== x[1]) return;
        add(n, x[2], x[3], x[4], { hj: [x[0], x[1]] });
        (x[5] || []).forEach(function (off) { add(n + off, x[6], x[7], 'e', { hj: [x[0], x[1]], off: off }); });
      });
      if (h.m === 9 && h.d === 1) add(lastWeekdayOf(9, 5, n + 15), 'জুমাতুল বিদা', 'Jumatul Bida', 'g', { rule: 'lastFriRamadan' });
    }
    return out;
  }

  /* all entries of year Y with their day numbers, sorted */
  function list(Y) {
    var key = Y + ':' + C.usingBd() + ':' + (C.bdLast() ? C.bdLast().start : '') + ':' + C.getHijriAdj();
    if (cache[key]) return cache[key];
    var src = data.years[String(Y)], est = !src;
    var rows = (src || estimate(Y)).map(function (e) { return Object.assign({}, e, { day: dayOf(e), est: est }); });
    rows.sort(function (a, b) { return a.day - b.day || (a.t > b.t ? 1 : -1); });
    if (Object.keys(cache).length > 8) cache = {};
    cache[key] = rows;
    return rows;
  }
  function official(Y) { return !!data.years[String(Y)] && !(data.partial && data.partial[String(Y)]); }
  function source(Y) { return data.years[String(Y)] ? ((data.sources && data.sources[String(Y)]) || 'gov') : 'est'; }
  function on(n) { var Y = C.fromDayNum(n).y; return list(Y).filter(function (e) { return e.day === n; }); }
  function isPublic(e) { return e.t === 'g' || e.t === 'e' || e.t === 'p'; }

  root.Holidays = { load: load, list: list, on: on, official: official, source: source, isPublic: isPublic, years: function () { return Object.keys(data.years); }, updated: function () { return data.updated || ''; } };
})(typeof window !== 'undefined' ? window : globalThis);
