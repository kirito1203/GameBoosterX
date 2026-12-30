/* Física de corpo rígido: gravidade, quique, atrito e colisão entre dados.
   NÃO recebe o resultado sorteado: a trajetória depende só da semente visual. */
(function (root) {
  'use strict';
  const node = typeof module !== 'undefined';
  const GEO = node ? require('./geometry.js') : root.GEO;
  const RNG = node ? require('./rng.js') : root.RNG;
  const { V, Q } = GEO;

  const DT = 1 / 120, GRAVITY = -42, MAX_STEPS = 120 * 9, FLAT = 0.992;

  function tray(n) {
    const w = Math.max(3.6, Math.sqrt(n) * 1.55);
    return { w, d: w * 1.3 };
  }

  function spawn(sides, i, n, box, rand, power) {
    const s = GEO.solid(sides);
    const cols = Math.max(1, Math.ceil(Math.sqrt(n))), col = i % cols, row = Math.floor(i / cols);
    const gx = cols === 1 ? 0 : (col / (cols - 1) - 0.5) * (box.w * 1.3);
    const q = Q.norm([rand() - 0.5, rand() - 0.5, rand() - 0.5, rand() - 0.5]);
    return {
      s, q,
      p: [gx + (rand() - 0.5) * 0.5, 3 + (row % 4) * 2.4 + rand(), box.d * 0.62 - Math.floor(row / 4) * 2.4 - rand()],
      v: [(rand() - 0.5) * 6 * power, -rand() * 3, -(4 + rand() * 6) * power],
      w: [(rand() - 0.5) * 30 * power, (rand() - 0.5) * 30 * power, (rand() - 0.5) * 30 * power],
      iM: 1, iI: 1 / (0.4 * s.radius * s.radius * 0.7),
      still: 0, asleep: false, kicks: 0,
    };
  }

  function velAt(b, r) { return V.add(b.v, V.cross(b.w, r)); }
  function impulse(b, r, J) {
    b.v = V.add(b.v, V.mul(J, b.iM));
    b.w = V.add(b.w, V.mul(V.cross(r, J), b.iI));
  }

  /* Contato entre o corpo A e B (B = null: parede/chão). n aponta para A. */
  function resolve(A, B, ra, rb, n, onHit) {
    let rel = velAt(A, ra);
    if (B) rel = V.sub(rel, velAt(B, rb));
    const vn = V.dot(rel, n);
    if (vn >= 0) return;
    const k = dir => {
      let m = A.iM + A.iI * V.dot(V.cross(ra, dir), V.cross(ra, dir));
      if (B) m += B.iM + B.iI * V.dot(V.cross(rb, dir), V.cross(rb, dir));
      return m;
    };
    const e = vn < -2 ? 0.32 : 0;
    const jn = -(1 + e) * vn / k(n);
    let J = V.mul(n, jn);
    const tang = V.sub(rel, V.mul(n, vn)), tl = V.len(tang);
    if (tl > 1e-5) {
      const t = V.mul(tang, 1 / tl);
      J = V.sub(J, V.mul(t, Math.min(tl / k(t), jn * 0.45)));
    }
    impulse(A, ra, J);
    if (B) impulse(B, rb, V.mul(J, -1));
    if (onHit && vn < -3) onHit(-vn);
  }

  function worldVerts(b) { return b.s.verts.map(v => V.add(b.p, Q.rot(b.q, v))); }

  function walls(b, box, onHit) {
    const planes = [[[0, 1, 0], 0], [[1, 0, 0], -box.w], [[-1, 0, 0], -box.w], [[0, 0, 1], -box.d], [[0, 0, -1], -box.d]];
    const wv = worldVerts(b);
    for (const [n, off] of planes) {
      let deep = 0;
      const hits = [];
      for (const v of wv) {
        const d = V.dot(n, v) - off;
        if (d < 0) { hits.push(v); if (-d > deep) deep = -d; }
      }
      if (!hits.length) continue;
      for (let it = 0; it < 3; it++) for (const v of hits) resolve(b, null, V.sub(v, b.p), null, n, it ? null : onHit);
      b.p = V.add(b.p, V.mul(n, deep * 0.8));
    }
  }

  /* Vértices de A dentro de B. */
  function pierce(A, B, onHit) {
    const inv = Q.conj(B.q);
    let deep = 0, dn = null, point = null;
    for (const v of worldVerts(A)) {
      const l = Q.rot(inv, V.sub(v, B.p));
      let max = -1e9, face = null;
      for (const f of B.s.faces) {
        const d = V.dot(f.normal, l) - f.dist;
        if (d > max) { max = d; face = f; }
        if (d > 0) break;
      }
      if (max < 0 && -max > deep) { deep = -max; dn = Q.rot(B.q, face.normal); point = v; }
    }
    if (!dn) return false;
    A.asleep = B.asleep = false;
    resolve(A, B, V.sub(point, A.p), V.sub(point, B.p), dn, onHit);
    A.p = V.add(A.p, V.mul(dn, deep * 0.4));
    B.p = V.sub(B.p, V.mul(dn, deep * 0.4));
    return true;
  }

  function collide(A, B, onHit) {
    const d = V.sub(A.p, B.p), dist = V.len(d);
    if (dist > A.s.radius + B.s.radius) return;
    pierce(A, B, onHit); pierce(B, A, onHit);
    const min = (A.s.inradius + B.s.inradius) * 1.05;   // cobre aresta contra aresta
    if (dist < min) {
      const n = dist > 1e-5 ? V.mul(d, 1 / dist) : [0, 1, 0];
      resolve(A, B, V.mul(n, -A.s.inradius), V.mul(n, B.s.inradius), n, onHit);
      A.p = V.add(A.p, V.mul(n, (min - dist) * 0.25));
      B.p = V.sub(B.p, V.mul(n, (min - dist) * 0.25));
      A.asleep = B.asleep = false;
    }
  }

  /* Simula até todos pararem retos. Devolve os quadros (60/s) e os impactos. */
  function simulate(list, seed, power = 1) {
    const rand = RNG.visual(seed), box = tray(list.length);
    const bodies = list.map((sides, i) => spawn(sides, i, list.length, box, rand, power));
    const frames = [], hits = [];
    let step = 0, settled = false;
    const record = () => frames.push(bodies.map(b => [...b.p, ...b.q]));
    record();
    while (step < MAX_STEPS && !settled) {
      step++;
      const onHit = s => { if (hits.length < 400) hits.push({ t: step * DT, s }); };
      for (const b of bodies) {
        if (b.asleep) continue;
        b.v[1] += GRAVITY * DT;
        b.p = V.add(b.p, V.mul(b.v, DT));
        const dq = Q.mul([b.w[0], b.w[1], b.w[2], 0], b.q);
        b.q = Q.norm(b.q.map((c, i) => c + 0.5 * DT * dq[i]));
        walls(b, box, onHit);
      }
      for (let i = 0; i < bodies.length; i++) for (let j = i + 1; j < bodies.length; j++)
        if (!(bodies[i].asleep && bodies[j].asleep)) collide(bodies[i], bodies[j], onHit);

      for (const b of bodies) {
        if (b.asleep) continue;
        const slow = V.len(b.v) < 1.2 && V.len(b.w) < 1.6;
        if (slow) { b.v = V.mul(b.v, 0.96); b.w = V.mul(b.w, 0.96); }
        if (V.len(b.v) < 0.45 && V.len(b.w) < 0.6) b.still += DT; else b.still = 0;
        if (b.still > 0.25) {
          if (GEO.topOf(b.s, b.q).align >= FLAT && b.p[1] < b.s.radius * 1.05) { b.asleep = true; b.v = [0, 0, 0]; b.w = [0, 0, 0]; }
          else {   // dado torto ou apoiado em outro: empurrãozinho
            b.v = [(rand() - 0.5) * 6, 5 + rand() * 3, (rand() - 0.5) * 6];
            b.w = [(rand() - 0.5) * 9, (rand() - 0.5) * 9, (rand() - 0.5) * 9];
            b.still = 0; b.kicks++;
          }
        }
      }
      if (step % 2 === 0) record();
      settled = bodies.every(b => b.asleep);
    }
    record();
    return { frames, hits, box, settled, bodies: bodies.map(b => ({ sides: b.s.sides, p: b.p, q: b.q })) };
  }

  /* Disposição parada e reta: usada no modo sem animação e como último recurso. */
  function still(list) {
    const box = tray(list.length), cols = Math.max(1, Math.ceil(Math.sqrt(list.length))), rows = Math.ceil(list.length / cols);
    const bodies = list.map((sides, i) => {
      const s = GEO.solid(sides), up = s.axis[1];
      const down = sides === 4 ? up : s.faces[0].normal;
      const target = sides === 4 ? [0, 1, 0] : [0, -1, 0];
      const c = V.cross(down, target), d = V.dot(down, target);
      const q = d < -0.999 ? [1, 0, 0, 0] : Q.norm([c[0], c[1], c[2], 1 + d]);
      return { sides, q, p: [(i % cols - (cols - 1) / 2) * 2.4, s.inradius, (Math.floor(i / cols) - (rows - 1) / 2) * 2.4] };
    });
    return { frames: [bodies.map(b => [...b.p, ...b.q])], hits: [], box, settled: true, bodies };
  }

  /* Repete SÓ a animação (nova semente) até os dados pararem retos. */
  function animate(list, nextSeed, power, tries = 6) {
    for (let t = 0; t < tries; t++) {
      const sim = simulate(list, nextSeed(), power);
      if (sim.settled) { sim.attempts = t + 1; return sim; }
    }
    const sim = still(list); sim.attempts = tries + 1; return sim;
  }

  /* Liga a animação aos resultados já sorteados. */
  function present(sim, values) {
    return sim.bodies.map((b, i) => {
      const s = GEO.solid(b.sides), landed = GEO.topOf(s, b.q).value;
      const fix = GEO.relabel(s, values[i], landed);
      return { sides: b.sides, fix, shown: GEO.topOf(s, Q.mul(b.q, fix)) };
    });
  }

  const api = { simulate, still, animate, present, tray, FLAT };
  if (node) module.exports = api; else root.PHYS = api;
})(typeof globalThis !== 'undefined' ? globalThis : this);
