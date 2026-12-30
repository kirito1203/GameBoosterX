const test = require('node:test');
const assert = require('node:assert');
const dir = '../app/src/main/assets/js/';
const RNG = require(dir + 'rng.js'), GEO = require(dir + 'geometry.js'), PHYS = require(dir + 'physics.js'), R = require(dir + 'rules.js');
const { V, Q } = GEO;
const seeds = (() => { const r = RNG.visual(12345); return () => Math.floor(r() * 2 ** 32); })();

test('rejeição: valores na sobra são descartados', () => {
  const feed = [0xFFFFFFFF, 0xFFFFFFFC, 7];          // 2^32 % 6 = 4
  let i = 0;
  assert.strictEqual(RNG.below(6, () => feed[i++]), 1);
  assert.strictEqual(i, 3);
});

test('o sorteio não usa Math.random', () => {
  const real = Math.random;
  Math.random = () => { throw new Error('usou Math.random'); };
  try { R.roll([{ sides: 20 }], 0); PHYS.animate([20, 6], seeds, 1); R.rollExpr('4d6kh3'); }
  finally { Math.random = real; }
});

for (const sides of [4, 6, 8, 10, 12, 20, 100]) {
  test(`d${sides}: distribuição uniforme em ${sides * 5000} rolagens`, () => {
    const counts = new Array(sides).fill(0);
    for (let i = 0; i < sides * 5000; i++) counts[RNG.die(sides) - 1]++;
    const a = R.analyze(counts);
    assert.ok(a.pValue > 1e-5, `p=${a.pValue}`);      // alarme falso: 1 em 100 mil
    assert.ok(a.maxDev < 0.08);
  });
}

test('o detector acusa um dado viciado', () => {
  const a = R.analyze([1000, 1000, 1000, 1000, 1000, 1200]);
  assert.strictEqual(a.verdict, 'suspeito');
  assert.ok(Math.abs(R.chiP(11.0705, 5) - 0.05) < 1e-3);   // valor de tabela
});

for (const sides of GEO.SIDES) {
  test(`d${sides}: geometria, numeração e simetrias`, () => {
    const s = GEO.solid(sides);
    assert.strictEqual(s.faces.length, sides);
    assert.deepStrictEqual([...s.value].sort((a, b) => a - b), Array.from({ length: sides }, (_, i) => i + 1));
    for (const f of s.faces) for (const i of f.idx) assert.ok(Math.abs(V.dot(f.normal, s.verts[i]) - f.dist) < 1e-6, 'face não plana');
    assert.strictEqual(s.sym.length >= sides, true);
    for (let a = 1; a <= sides; a++) for (let b = 1; b <= sides; b++) GEO.relabel(s, a, b);
  });

  test(`d${sides}: 60 arremessos param retos e a face de cima é o resultado`, () => {
    let forced = 0;
    for (let i = 0; i < 60; i++) {
      const sim = PHYS.animate([sides], seeds, 1);
      if (sim.attempts > 6) forced++;
      const want = 1 + (i % sides);
      const [p] = PHYS.present(sim, [want]);
      assert.strictEqual(p.shown.value, want);
      assert.ok(p.shown.align >= PHYS.FLAT, 'torto ' + p.shown.align);
    }
    assert.ok(forced === 0, forced + ' arremessos não assentaram');
  });
}

test('20 dados misturados: todos retos, dentro da bandeja e sem atravessar', () => {
  for (let k = 0; k < 5; k++) {
    const list = Array.from({ length: 20 }, (_, i) => GEO.SIDES[i % 6]);
    const sim = PHYS.animate(list, seeds, 1);
    assert.ok(sim.attempts <= 6, 'não assentou');
    const vals = list.map(s => RNG.die(s));
    PHYS.present(sim, vals).forEach((p, i) => assert.strictEqual(p.shown.value, vals[i]));
    sim.bodies.forEach((b, i) => {
      assert.ok(Math.abs(b.p[0]) < sim.box.w && Math.abs(b.p[2]) < sim.box.d && b.p[1] > 0);
      sim.bodies.slice(i + 1).forEach(c => assert.ok(V.len(V.sub(b.p, c.p)) > 0.6, 'dados sobrepostos'));
    });
  }
});

test('a animação não depende do resultado', () => {
  const a = PHYS.simulate([20, 6], 99), b = PHYS.simulate([20, 6], 99);
  PHYS.present(a, [1, 1]); PHYS.present(b, [20, 6]);
  assert.deepStrictEqual(a.frames, b.frames);
});

test('modo parado também mostra o resultado em cima', () => {
  for (const sides of GEO.SIDES) for (let v = 1; v <= sides; v++) {
    const [p] = PHYS.present(PHYS.still([sides]), [v]);
    assert.strictEqual(p.shown.value, v);
    assert.ok(p.shown.align > 0.999);
  }
});

test('expressões, modificadores e manter maiores', () => {
  const seq = v => () => v.shift();
  assert.strictEqual(R.rollExpr('4d6kh3+2', R.DEFAULT_CRIT, seq([1, 4, 5, 6])).total, 17);
  assert.strictEqual(R.rollExpr('2d20kl1-3', R.DEFAULT_CRIT, seq([15, 4])).total, 1);
  assert.strictEqual(R.rollExpr('d8-d4', R.DEFAULT_CRIT, seq([8, 3])).total, 5);
  for (const bad of ['', 'abc', '2d1', '41d6', '2d6+', '3d6kh4', '1d6++2']) assert.throws(() => R.parse(bad), bad);
});

test('vantagem, desvantagem e críticos configuráveis', () => {
  const seq = v => () => v.shift();
  assert.strictEqual(R.roll([{ sides: 20 }], 2, 'adv', R.DEFAULT_CRIT, seq([3, 18])).total, 20);
  assert.strictEqual(R.roll([{ sides: 20 }], 0, 'dis', R.DEFAULT_CRIT, seq([3, 18])).total, 3);
  assert.strictEqual(R.roll([{ sides: 6 }], 0, 'adv', R.DEFAULT_CRIT, seq([3])).dice.length, 1);
  assert.ok(R.roll([{ sides: 20 }], 0, 'normal', { crit: 19, fumble: 2 }, seq([19])).crit);
  assert.ok(R.roll([{ sides: 20 }], 0, 'normal', { crit: 19, fumble: 2 }, seq([2])).fumble);
  const c = R.roll([{ sides: 3, faces: ['sim', 'não', 'talvez'] }], 0, 'normal', R.DEFAULT_CRIT, seq([3]));
  assert.strictEqual(c.dice[0].label, 'talvez'); assert.strictEqual(c.numeric, false);
});

test('calculadora bate com a matemática', () => {
  const d = R.distribution('2d6');
  assert.ok(Math.abs(d.mean - 7) < 1e-9); assert.ok(Math.abs(d.atLeast(12) - 1 / 36) < 1e-9);
  assert.ok(Math.abs(R.distribution('2d20kh1').atLeast(20) - (1 - (19 / 20) ** 2)) < 1e-9);
  assert.ok(Math.abs(R.distribution('4d6kh3').mean - 12.2446) < 1e-3);
});
