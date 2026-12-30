/* Expressões, rolagem, vantagem, críticos, probabilidades e estatística. */
(function (root) {
  'use strict';
  const node = typeof module !== 'undefined';
  const RNG = node ? require('./rng.js') : root.RNG;
  const MAX_DICE = 40;

  /* "2d6+1d8-2", "4d6kh3", "2d20kl1", "d100+5" */
  function parse(text) {
    const src = String(text).toLowerCase().replace(/\s+/g, '');
    if (!src) throw new Error('Digite uma expressão, ex.: 2d6+3');
    if (!/^[+-]?[^+-]+([+-][^+-]+)*$/.test(src)) throw new Error('Expressão inválida');
    const terms = [];
    let count = 0, mod = 0;
    for (const part of src.match(/[+-]?[^+-]+/g)) {
      const sign = part[0] === '-' ? -1 : 1, body = part.replace(/^[+-]/, '');
      const m = body.match(/^(\d*)d(\d+|%)(?:(kh|kl)(\d+))?$/);
      if (m) {
        const n = m[1] === '' ? 1 : +m[1], sides = m[2] === '%' ? 100 : +m[2];
        const keep = m[3] ? +m[4] : null;
        if (n < 1 || sides < 2 || sides > 1000) throw new Error('Use de 2 a 1000 faces');
        if (keep !== null && (keep < 1 || keep > n)) throw new Error('kh/kl maior que a quantidade de dados');
        count += n;
        if (count > MAX_DICE) throw new Error('Máximo de ' + MAX_DICE + ' dados por rolagem');
        terms.push({ n, sides, sign, keep, low: m[3] === 'kl' });
      } else if (/^\d{1,6}$/.test(body)) mod += sign * +body;
      else throw new Error('Não entendi: "' + body + '"');
    }
    return { terms, mod };
  }

  const DEFAULT_CRIT = { crit: 20, fumble: 1, others: false };

  function judge(sides, value, cfg) {
    if (sides === 20) return value >= cfg.crit ? 'crit' : value <= cfg.fumble ? 'fumble' : '';
    if (!cfg.others) return '';
    return value === sides ? 'crit' : value === 1 ? 'fumble' : '';
  }

  /* pool: [{sides, sign, faces?: [rótulos], name?}], mode: 'normal'|'adv'|'dis' (só d20) */
  function roll(pool, mod = 0, mode = 'normal', cfg = DEFAULT_CRIT, die = RNG.die) {
    if (pool.length > MAX_DICE) throw new Error('Máximo de ' + MAX_DICE + ' dados por rolagem');
    const dice = [];
    pool.forEach((p, group) => {
      const twice = mode !== 'normal' && p.sides === 20 && !p.faces;
      const rolls = [die(p.sides)];
      if (twice) rolls.push(die(p.sides));
      let pick = 0;
      if (twice && (mode === 'adv' ? rolls[1] > rolls[0] : rolls[1] < rolls[0])) pick = 1;
      rolls.forEach((value, i) => {
        const d = { sides: p.sides, value, sign: p.sign || 1, kept: i === pick, group };
        if (p.faces) {
          d.label = String(p.faces[value - 1]);
          d.number = /^-?\d+$/.test(d.label) ? +d.label : null;
          d.name = p.name; d.custom = true; d.flag = '';
        } else {
          d.label = String(value); d.number = value;
          d.flag = judge(p.sides, value, cfg);
        }
        dice.push(d);
      });
    });
    return finish(dice, mod);
  }

  function finish(dice, mod) {
    const kept = dice.filter(d => d.kept);
    const sum = kept.reduce((a, d) => a + (d.number === null ? 0 : d.sign * d.number), 0);
    return {
      dice, mod, total: sum + mod,
      numeric: kept.some(d => d.number !== null) || !kept.length,
      crit: kept.some(d => d.flag === 'crit'), fumble: kept.some(d => d.flag === 'fumble'),
    };
  }

  function rollExpr(text, cfg = DEFAULT_CRIT, die = RNG.die) {
    const { terms, mod } = parse(text);
    const dice = [];
    terms.forEach((t, group) => {
      const g = [];
      for (let i = 0; i < t.n; i++) {
        const value = die(t.sides);
        g.push({ sides: t.sides, value, number: value, label: String(value), sign: t.sign, kept: true, group, flag: judge(t.sides, value, cfg) });
      }
      if (t.keep !== null) {
        const order = [...g].sort((a, b) => t.low ? a.value - b.value : b.value - a.value);
        order.slice(t.keep).forEach(d => { d.kept = false; });
      }
      dice.push(...g);
    });
    return finish(dice, mod);
  }

  /* ---------- calculadora: distribuição exata do total ---------- */
  function convolve(a, b) {
    const out = new Map();
    for (const [x, p] of a) for (const [y, q] of b) out.set(x + y, (out.get(x + y) || 0) + p * q);
    return out;
  }
  function keepDist(n, sides, keep, low) {
    // estados = valores mantidos, ordenados
    let states = new Map([['', 1]]);
    for (let i = 0; i < n; i++) {
      const next = new Map();
      for (const [key, p] of states) for (let v = 1; v <= sides; v++) {
        const arr = key ? key.split(',').map(Number) : [];
        arr.push(v); arr.sort((a, b) => low ? a - b : b - a);
        const k = arr.slice(0, keep).join(',');
        next.set(k, (next.get(k) || 0) + p / sides);
      }
      states = next;
      if (states.size * sides > 400000) throw new Error('Combinação grande demais para calcular');
    }
    const out = new Map();
    for (const [key, p] of states) { const s = key.split(',').reduce((a, v) => a + +v, 0); out.set(s, (out.get(s) || 0) + p); }
    return out;
  }
  function distribution(text) {
    const { terms, mod } = parse(text);
    let dist = new Map([[mod, 1]]);
    for (const t of terms) {
      let g;
      if (t.keep !== null && t.keep < t.n) g = keepDist(t.n, t.sides, t.keep, t.low);
      else {
        const one = new Map(Array.from({ length: t.sides }, (_, i) => [i + 1, 1 / t.sides]));
        g = one;
        for (let i = 1; i < t.n; i++) g = convolve(g, one);
      }
      if (t.sign < 0) g = new Map([...g].map(([x, p]) => [-x, p]));
      dist = convolve(dist, g);
    }
    const rows = [...dist].sort((a, b) => a[0] - b[0]);
    return {
      rows, min: rows[0][0], max: rows[rows.length - 1][0],
      mean: rows.reduce((a, [x, p]) => a + x * p, 0),
      atLeast: target => rows.reduce((a, [x, p]) => a + (x >= target ? p : 0), 0),
    };
  }

  /* ---------- estatística ---------- */
  function logGamma(z) {
    const c = [76.18009172947146, -86.50532032941677, 24.01409824083091, -1.231739572450155, 0.1208650973866179e-2, -0.5395239384953e-5];
    let x = z, y = z, t = x + 5.5; t -= (x + 0.5) * Math.log(t);
    let s = 1.000000000190015;
    for (const k of c) s += k / ++y;
    return -t + Math.log(2.5066282746310005 * s / x);
  }
  /* Probabilidade de um dado honesto dar um qui-quadrado >= x. */
  function chiP(x, df) {
    const a = df / 2, h = x / 2;
    if (h <= 0) return 1;
    if (h < a + 1) {
      let ap = a, sum = 1 / a, del = sum;
      for (let i = 0; i < 2000; i++) { del *= h / ++ap; sum += del; if (Math.abs(del) < Math.abs(sum) * 1e-12) break; }
      return Math.max(0, 1 - sum * Math.exp(-h + a * Math.log(h) - logGamma(a)));
    }
    let b = h + 1 - a, c = 1e300, d = 1 / b, f = d;
    for (let i = 1; i < 2000; i++) {
      const an = -i * (i - a); b += 2;
      d = an * d + b; if (Math.abs(d) < 1e-300) d = 1e-300;
      c = b + an / c; if (Math.abs(c) < 1e-300) c = 1e-300;
      d = 1 / d; const del = d * c; f *= del;
      if (Math.abs(del - 1) < 1e-12) break;
    }
    return Math.exp(-h + a * Math.log(h) - logGamma(a)) * f;
  }
  function analyze(counts) {
    const n = counts.reduce((a, b) => a + b, 0), k = counts.length, exp = n / k, p = 1 / k;
    const sd = Math.sqrt(n * p * (1 - p));
    const z = counts.map(c => (c - exp) / sd);
    const chi = counts.reduce((a, c) => a + (c - exp) ** 2 / exp, 0);
    const pValue = chiP(chi, k - 1);
    return {
      n, expected: exp, chi, df: k - 1, pValue, z,
      maxDev: Math.max(...counts.map(c => Math.abs(c - exp) / exp)),
      verdict: exp < 5 ? 'poucas' : pValue < 0.001 ? 'suspeito' : 'ok',
    };
  }

  const api = { parse, roll, rollExpr, distribution, analyze, chiP, judge, MAX_DICE, DEFAULT_CRIT };
  if (node) module.exports = api; else root.RULES = api;
})(typeof globalThis !== 'undefined' ? globalThis : this);
