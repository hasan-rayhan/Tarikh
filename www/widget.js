/* Draws the three home-screen widgets on a canvas, for the in-app preview.
   WidgetRenderer.java draws the same layout on Android; keep the two in step. */
(function (root) {
  'use strict';
  var C = root.Cal;
  var CC = { en: '#3D8BFD', bn: '#1FA463', hj: '#D9932B' };
  var FRI = '#E5484D';
  var ORDER = ['en', 'bn', 'hj'];
  var FONT = "'BnDigits','Hind Siliguri','Amiri Cal',sans-serif";

  /* text for one calendar date, following the widget's language and Hijri script */
  function dateText(cal, c, ctx, opts) {
    var lang = ctx.lang;
    if (cal === 'hj' && ctx.st.hijriAr) lang = 'ar';
    return C.format(cal, c, lang, opts);
  }
  function num(v, ctx, cal) {
    if (cal === 'hj' && ctx.st.hijriAr) return C.digits(v, 'ar');
    return C.digits(v, ctx.lang === 'en' ? 'en' : 'bn');
  }
  function weekdayName(w, ctx, short) { return (short ? C.WEEK_S : C.WEEK)[ctx.lang === 'en' ? 'en' : 'bn'][w]; }
  function eraLine(cal, c, ctx) {
    var L = ctx.lang === 'en' ? 'en' : 'bn';
    var s = C.ERA[cal][L];
    if (cal === 'bn') s += ' · ' + C.SEASON[L][C.season(c.m)];
    return s;
  }

  function hexA(hex, a) {
    var h = hex.replace('#', '');
    if (h.length === 3) h = h.split('').map(function (x) { return x + x; }).join('');
    var r = parseInt(h.substr(0, 2), 16), g = parseInt(h.substr(2, 2), 16), b = parseInt(h.substr(4, 2), 16);
    return 'rgba(' + r + ',' + g + ',' + b + ',' + a + ')';
  }

  /* ---- tiny drawing kit (sizes in dp, scaled by k) ---- */
  function Kit(g, k) { this.g = g; this.k = k; }
  Kit.prototype.font = function (size, weight) { this.g.font = (weight || 400) + ' ' + (size * this.k) + 'px ' + FONT; };
  Kit.prototype.w = function (text, size, weight) { this.font(size, weight); return this.g.measureText(text).width / this.k; };
  Kit.prototype.text = function (text, x, y, size, color, weight, align) {
    this.font(size, weight);
    var w = this.g.measureText(text).width / this.k;
    var x0 = align === 'center' ? x - w / 2 : align === 'right' ? x - w : x;
    this.g.fillStyle = color; this.g.textAlign = 'left'; this.g.textBaseline = 'alphabetic';
    if (this.shadow) { this.g.shadowColor = 'rgba(0,0,0,.6)'; this.g.shadowBlur = Math.max(1.5, size * 0.18) * 2 * this.k; this.g.shadowOffsetY = 0.8 * this.k; }
    this.g.fillText(text, x0 * this.k, y * this.k);
    if (this.shadow) { this.g.shadowColor = 'transparent'; this.g.shadowBlur = 0; this.g.shadowOffsetY = 0; }
    return w;
  };
  /* largest size <= size at which text fits in maxW */
  Kit.prototype.fit = function (text, size, weight, maxW) {
    var w = this.w(text, size, weight);
    return w <= maxW ? size : Math.max(6, size * maxW / w);
  };
  Kit.prototype.ellipsize = function (text, size, weight, maxW) {
    if (this.w(text, size, weight) <= maxW) return text;
    var s = text;
    while (s.length > 1 && this.w(s + '…', size, weight) > maxW) s = s.slice(0, -1);
    return s + '…';
  };
  Kit.prototype.rrect = function (x, y, w, h, r, color) {
    var g = this.g, k = this.k; r = Math.min(r, w / 2, h / 2);
    g.beginPath();
    g.moveTo((x + r) * k, y * k);
    g.arcTo((x + w) * k, y * k, (x + w) * k, (y + h) * k, r * k);
    g.arcTo((x + w) * k, (y + h) * k, x * k, (y + h) * k, r * k);
    g.arcTo(x * k, (y + h) * k, x * k, y * k, r * k);
    g.arcTo(x * k, y * k, (x + w) * k, y * k, r * k);
    g.closePath(); g.fillStyle = color; g.fill();
  };
  Kit.prototype.dot = function (x, y, r, color) { var g = this.g; g.beginPath(); g.arc(x * this.k, y * this.k, r * this.k, 0, 7); g.fillStyle = color; g.fill(); };
  Kit.prototype.line = function (x1, y1, x2, y2, color, wd) { var g = this.g; g.beginPath(); g.moveTo(x1 * this.k, y1 * this.k); g.lineTo(x2 * this.k, y2 * this.k); g.strokeStyle = color; g.lineWidth = (wd || 1) * this.k; g.stroke(); };
  Kit.prototype.chevron = function (cx, cy, dir, color) {
    var g = this.g, k = this.k; g.beginPath();
    g.moveTo((cx - 2.5 * dir) * k, (cy - 5) * k); g.lineTo((cx + 2.5 * dir) * k, cy * k); g.lineTo((cx - 2.5 * dir) * k, (cy + 5) * k);
    g.strokeStyle = color; g.lineWidth = 2 * k; g.lineCap = 'round'; g.lineJoin = 'round'; g.stroke();
  };

  function background(kit, W, H, st) {
    if (st.opacity > 0) kit.rrect(0, 0, W, H, st.radius, hexA(st.bg, st.opacity / 100));
    kit.shadow = st.theme === 'clear';
  }
  function weekend(ctx, w) { return w === 5 || (ctx.satWeekend && w === 6); }
  function shown(st) {
    var list = [st.primary];
    ORDER.forEach(function (c) { if (c !== st.primary && st.show[c]) list.push(c); });
    return list;
  }

  /* ---------- Today widget ---------- */
  function drawToday(kit, W, H, ctx) {
    var st = ctx.st, n = ctx.today, w = C.fromDayNum(n).w, pad = 14;
    var cals = shown(st), P = cals[0], pc = C.toCal(P, n);
    var evs = st.events ? ctx.eventsOn(n) : [];
    var wk = weekdayName(w, ctx), wkColor = weekend(ctx, w) ? FRI : st.sub;
    var monthLine = C.monthName(P, pc.m, P === 'hj' && st.hijriAr ? 'ar' : ctx.lang) + ' ' + num(pc.y, ctx, P);
    var others = cals.slice(1).map(function (cal) { var c = C.toCal(cal, n); return { cal: cal, t: dateText(cal, c, ctx), e: eraLine(cal, c, ctx) }; });
    var horiz = W >= 1.7 * H && W >= 200 && others.length > 0;

    if (horiz) {
      var leftW = Math.min(W * 0.38, 140), colX = pad + leftW + 14, colW = W - colX - pad;
      // left block: weekday / big number / month
      var big = Math.min(64, leftW * 0.6, (H - 2 * pad) * 0.5);
      var blockH = 13 + 4 + big * 0.78 + 8 + 15, sc = Math.min(1, (H - 2 * pad) / blockH);
      var y = (H - blockH * sc) / 2;
      var s13 = kit.fit(wk, 13 * sc, 500, leftW);
      kit.text(wk, pad, y + 12 * sc, s13, wkColor, 500); y += (13 + 4) * sc;
      kit.text(num(pc.d, ctx, P), pad, y + big * 0.78 * sc, big * sc, st.accent, 700); y += (big * 0.78 + 8) * sc;
      kit.text(monthLine, pad, y + 13 * sc, kit.fit(monthLine, 15 * sc, 600, leftW), st.fg, 600);
      kit.line(pad + leftW + 6, pad + 4, pad + leftW + 6, H - pad - 4, hexA(st.sub, 0.35), 1);
      // right column
      var rows = [];
      others.forEach(function (o) { rows.push({ t: o.t, size: 15, color: st.fg, weight: 600, dot: CC[o.cal] }); rows.push({ t: o.e, size: 11, color: st.sub, gap: 8 }); });
      if (evs.length) rows.push({ t: evs[0].title + (evs.length > 1 ? ' +' + num(evs.length - 1, ctx) : ''), size: 12, color: evs[0].color || st.accent, weight: 500, dot: evs[0].color || st.accent, gap: 0 });
      else { var nh = nextHol(ctx); if (nh) rows.push({ t: nh, size: 12, color: st.sub, weight: 500, dot: FRI, gap: 0 }); }
      column(kit, rows, colX, colW, pad, H - pad);
    } else {
      var rowsV = [{ t: wk, size: 12, color: wkColor, weight: 500, gap: 2 },
        { t: num(pc.d, ctx, P), size: Math.min(52, W * 0.34), color: st.accent, weight: 700, gap: 4, tight: true },
        { t: monthLine, size: 14, color: st.fg, weight: 600, gap: 8 }];
      others.forEach(function (o) { rowsV.push({ t: o.t, size: 12, color: st.fg, weight: 500, dot: CC[o.cal], gap: 3 }); });
      if (evs.length) rowsV.push({ t: evs[0].title, size: 11, color: evs[0].color || st.accent, weight: 500, dot: evs[0].color || st.accent });
      else if (H >= 130) { var nh2 = nextHol(ctx); if (nh2) rowsV.push({ t: nh2, size: 11, color: st.sub, weight: 500, dot: FRI }); }
      column(kit, rowsV, pad, W - 2 * pad, pad, H - pad);
    }
  }
  /* "পরের ছুটি: বিজয় দিবস · আগামীকাল" (only when the widget shows events) */
  function nextHol(ctx) {
    if (!ctx.st.events || !ctx.nextHoliday) return null;
    var h = ctx.nextHoliday(ctx.today + 1);
    return h && h.days <= 60 ? shortName(h.title) + ' · ' + h.when : null;
  }
  /* "যিশু খ্রিষ্টের জন্মদিন (বড়দিন)" → "বড়দিন", "দুর্গাপূজা (বিজয়া দশমী)" → "দুর্গাপূজা" */
  function shortName(t) {
    var m = /^(.*?)\s*\(([^)]*)\)\s*$/.exec(t);
    if (!m) return t;
    return m[1].length > 14 && m[2].length <= 12 ? m[2] : m[1];
  }
  /* stack rows vertically, centred between top and bottom; shrink all if needed */
  function column(kit, rows, x, w, top, bottom) {
    var hOf = function (r) { return (r.tight ? r.size * 0.78 : r.size * 1.15); };
    var total = 0; rows.forEach(function (r, i) { total += hOf(r) + (i < rows.length - 1 ? (r.gap == null ? 4 : r.gap) : 0); });
    var sc = Math.min(1, (bottom - top) / total), y = top + ((bottom - top) - total * sc) / 2;
    rows.forEach(function (r, i) {
      var size = r.size * sc, tx = x, tw = w;
      if (r.dot) { kit.dot(x + 3.5 * sc, y + hOf(r) * sc * 0.55, 3.5 * sc, r.dot); tx = x + 12 * sc; tw = w - 12 * sc; }
      var t = r.weight && r.size <= 12 ? kit.ellipsize(r.t, size, r.weight, tw) : r.t;
      size = kit.fit(t, size, r.weight, tw);
      var base = y + (r.tight ? r.size * 0.78 : r.size * 0.88) * sc;
      kit.text(t, tx, base, size, r.color, r.weight);
      y += (hOf(r) + (i < rows.length - 1 ? (r.gap == null ? 4 : r.gap) : 0)) * sc;
    });
  }

  /* ---------- Month widget ---------- */
  function drawMonth(kit, W, H, ctx) {
    var st = ctx.st, P = st.primary, pad = 10;
    var anchor = ctx.monthAnchor != null ? ctx.monthAnchor : ctx.today;
    var span = C.monthSpan(P, anchor);
    var title = C.monthName(P, span.m, P === 'hj' && st.hijriAr ? 'ar' : ctx.lang) + ' ' + num(span.y, ctx, P);
    kit.text(title, pad + 4, 23, kit.fit(title, 15, 700, W - pad - 90), st.fg, 700);
    var sub = ORDER.filter(function (c) { return c !== P && st.show[c]; }).map(function (cal) {
      var a = C.toCal(cal, span.start), b = C.toCal(cal, span.start + span.len - 1);
      var L = cal === 'hj' && st.hijriAr ? 'ar' : ctx.lang;
      var s = C.monthName(cal, a.m, L);
      if (b.m !== a.m) s += '–' + C.monthName(cal, b.m, L);
      return s + ' ' + num(b.y, ctx, cal);
    }).join('  ·  ');
    if (sub) kit.text(sub, pad + 4, 37, kit.fit(sub, 9.5, 500, W - pad - 90), st.sub, 500);
    kit.chevron(W - 60, 20, -1, st.sub); kit.chevron(W - 20, 20, 1, st.sub);

    var top = 46, wsY = top + 10, gridTop = top + 18;
    var lead = (C.fromDayNum(span.start).w - ctx.weekStart + 7) % 7;
    var rows = Math.ceil((lead + span.len) / 7), cw = (W - 2 * pad) / 7, ch = (H - gridTop - pad) / rows;
    for (var i = 0; i < 7; i++) {
      var wd = (ctx.weekStart + i) % 7;
      kit.text(weekdayName(wd, ctx, true), pad + cw * i + cw / 2, wsY, Math.min(9.5, cw * 0.3), weekend(ctx, wd) ? FRI : st.sub, 600, 'center');
    }
    var secs = ORDER.filter(function (c) { return c !== P && st.show[c]; });
    var showSec = secs.length && ch >= 24 && cw >= 26;
    var mainSize = Math.min(15, ch * (showSec ? 0.4 : 0.5), cw * 0.42), secSize = Math.min(8.5, ch * 0.22, cw * 0.24);
    for (var d = 0; d < span.len; d++) {
      var idx = lead + d, r = Math.floor(idx / 7), col = idx % 7, n = span.start + d;
      var x = pad + col * cw, y = gridTop + r * ch, cx = x + cw / 2, wkd = C.fromDayNum(n).w;
      var isToday = n === ctx.today;
      if (isToday) kit.rrect(x + 1.5, y + 1.5, cw - 3, ch - 3, 7, st.accent);
      var mainY = showSec ? y + ch * 0.44 : y + ch * 0.62;
      var mc = isToday ? st.onAccent : (weekend(ctx, wkd) || (ctx.isHoliday && ctx.isHoliday(n)) ? FRI : st.fg);
      kit.text(num(d + 1, ctx, P), cx, mainY, mainSize, mc, isToday ? 700 : 600, 'center');
      if (showSec) {
        var parts = secs.map(function (cal) { return { t: num(C.toCal(cal, n).d, ctx, cal), c: isToday ? hexA(st.onAccent, 0.85) : CC[cal] }; });
        var gap = 4, tw = parts.reduce(function (a, p) { return a + kit.w(p.t, secSize, 500); }, 0) + gap * (parts.length - 1);
        var sx = cx - tw / 2, sy = mainY + secSize + 3;
        parts.forEach(function (p) { sx += kit.text(p.t, sx, sy, secSize, p.c, 500) + gap; });
      }
      if (st.events) {
        var ev = ctx.eventsOn(n);
        if (ev.length) kit.dot(cx, y + ch - 3.2, 1.8, isToday ? st.onAccent : (ev[0].color || st.accent));
      }
    }
  }

  /* ---------- One-line widget ---------- */
  function drawStrip(kit, W, H, ctx) {
    var st = ctx.st, n = ctx.today, pad = 14, cals = shown(st), P = cals[0];
    var g = C.fromDayNum(n), pc = C.toCal(P, n);
    kit.rrect(pad - 4, H * 0.22, 4, H * 0.56, 2, st.accent);
    var x = pad + 8, maxW = W - x - pad;
    var l1 = weekdayName(g.w, ctx) + ', ' + dateText(P, pc, ctx, { noYear: true });
    var segs = cals.slice(1).map(function (cal) { return { t: dateText(cal, C.toCal(cal, n), ctx), c: CC[cal] }; });
    var evs = st.events && H >= 74 ? ctx.eventsOn(n) : [];
    var s1 = 17, s2 = 12, s3 = 11;
    var total = s1 * 1.15 + (segs.length ? 5 + s2 * 1.15 : 0) + (evs.length ? 4 + s3 * 1.15 : 0);
    var sc = Math.min(1, (H - 12) / total), y = (H - total * sc) / 2;
    var f1 = kit.fit(l1, s1 * sc, 700, maxW);
    kit.text(l1, x, y + s1 * 0.9 * sc, f1, st.fg, 700); y += (s1 * 1.15 + 5) * sc;
    if (segs.length) {
      var sep = '  ·  ', full = segs.map(function (s) { return s.t; }).join(sep);
      var f2 = kit.fit(full, s2 * sc, 600, maxW), sx = x;
      segs.forEach(function (s, i) {
        if (i) sx += kit.text(sep, sx, y + s2 * 0.9 * sc, f2, st.sub, 600);
        sx += kit.text(s.t, sx, y + s2 * 0.9 * sc, f2, s.c, 600);
      });
      y += (s2 * 1.15 + 4) * sc;
    }
    if (evs.length) {
      var et = kit.ellipsize('● ' + evs[0].title, s3 * sc, 500, maxW);
      kit.text(et, x, y + s3 * 0.9 * sc, s3 * sc, evs[0].color || st.accent, 500);
    }
  }

  /* entry: canvas, type, size in dp, ctx {st, lang, weekStart, today, eventsOn(n), monthAnchor} */
  function draw(canvas, type, W, H, ctx, k) {
    k = k || 2;
    canvas.width = Math.round(W * k); canvas.height = Math.round(H * k);
    var g = canvas.getContext('2d'); g.clearRect(0, 0, canvas.width, canvas.height);
    var kit = new Kit(g, k);
    ctx.st.onAccent = ctx.st.onAccent || '#FFFFFF';
    background(kit, W, H, ctx.st);
    if (type === 'month') drawMonth(kit, W, H, ctx);
    else if (type === 'strip') drawStrip(kit, W, H, ctx);
    else drawToday(kit, W, H, ctx);
  }

  root.WidgetDraw = { draw: draw, CC: CC, hexA: hexA };
})(typeof window !== 'undefined' ? window : globalThis);
