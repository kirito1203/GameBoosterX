/* Vetores, quaternions e os sólidos dos dados. Eixo Y = para cima. */
(function (root) {
  'use strict';
  const V = {
    add: (a, b) => [a[0] + b[0], a[1] + b[1], a[2] + b[2]],
    sub: (a, b) => [a[0] - b[0], a[1] - b[1], a[2] - b[2]],
    mul: (a, s) => [a[0] * s, a[1] * s, a[2] * s],
    dot: (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2],
    cross: (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]],
    len: a => Math.hypot(a[0], a[1], a[2]),
    norm: a => { const l = Math.hypot(a[0], a[1], a[2]) || 1; return [a[0] / l, a[1] / l, a[2] / l]; },
  };
  const Q = {   // [x, y, z, w]
    mul: (a, b) => [
      a[3] * b[0] + a[0] * b[3] + a[1] * b[2] - a[2] * b[1],
      a[3] * b[1] - a[0] * b[2] + a[1] * b[3] + a[2] * b[0],
      a[3] * b[2] + a[0] * b[1] - a[1] * b[0] + a[2] * b[3],
      a[3] * b[3] - a[0] * b[0] - a[1] * b[1] - a[2] * b[2]],
    norm: q => { const l = Math.hypot(q[0], q[1], q[2], q[3]) || 1; return q.map(c => c / l); },
    rot: (q, v) => {
      const t = V.mul(V.cross(q, v), 2);
      return V.add(V.add(v, V.mul(t, q[3])), V.cross(q, t));
    },
    conj: q => [-q[0], -q[1], -q[2], q[3]],
    fromBasis: (x, y, z) => {   // matriz de colunas x,y,z -> quaternion
      const m00 = x[0], m10 = x[1], m20 = x[2], m01 = y[0], m11 = y[1], m21 = y[2], m02 = z[0], m12 = z[1], m22 = z[2];
      const tr = m00 + m11 + m22; let q;
      if (tr > 0) { const s = Math.sqrt(tr + 1) * 2; q = [(m21 - m12) / s, (m02 - m20) / s, (m10 - m01) / s, s / 4]; }
      else if (m00 > m11 && m00 > m22) { const s = Math.sqrt(1 + m00 - m11 - m22) * 2; q = [s / 4, (m01 + m10) / s, (m02 + m20) / s, (m21 - m12) / s]; }
      else if (m11 > m22) { const s = Math.sqrt(1 + m11 - m00 - m22) * 2; q = [(m01 + m10) / s, s / 4, (m12 + m21) / s, (m02 - m20) / s]; }
      else { const s = Math.sqrt(1 + m22 - m00 - m11) * 2; q = [(m02 + m20) / s, (m12 + m21) / s, s / 4, (m10 - m01) / s]; }
      return Q.norm(q);
    },
  };

  function rawVertices(sides) {
    const p = (1 + Math.sqrt(5)) / 2, out = [];
    const signs = [1, -1];
    if (sides === 4) return [[1, 1, 1], [1, -1, -1], [-1, 1, -1], [-1, -1, 1]];
    if (sides === 6) { for (const x of signs) for (const y of signs) for (const z of signs) out.push([x, y, z]); return out; }
    if (sides === 8) return [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]];
    if (sides === 12) {
      for (const x of signs) for (const y of signs) for (const z of signs) out.push([x, y, z]);
      for (const a of signs) for (const b of signs) out.push([0, a / p, b * p], [a / p, b * p, 0], [a * p, 0, b / p]);
      return out;
    }
    if (sides === 20) { for (const a of signs) for (const b of signs) out.push([0, a, b * p], [a, b * p, 0], [a * p, 0, b]); return out; }
    if (sides === 10) {   // trapezoedro pentagonal; h garante faces planas
      const c = Math.cos(Math.PI / 5), h = (1 - c) / (1 + c);
      out.push([0, 1, 0], [0, -1, 0]);
      for (let k = 0; k < 10; k++) {
        const a = k * Math.PI / 5;
        out.push([Math.cos(a), k % 2 ? -h : h, Math.sin(a)]);
      }
      return out;
    }
    throw new Error('sem sólido de ' + sides + ' faces');
  }

  /* Faces pelo fecho convexo (força bruta: no máximo 20 vértices). */
  function hull(verts) {
    const faces = [];
    const seen = new Set();
    const n = verts.length;
    for (let i = 0; i < n; i++) for (let j = i + 1; j < n; j++) for (let k = j + 1; k < n; k++) {
      let nrm = V.cross(V.sub(verts[j], verts[i]), V.sub(verts[k], verts[i]));
      if (V.len(nrm) < 1e-6) continue;
      nrm = V.norm(nrm);
      let d = V.dot(nrm, verts[i]);
      if (d < 0) { nrm = V.mul(nrm, -1); d = -d; }
      const on = [];
      let ok = true;
      for (let m = 0; m < n; m++) {
        const s = V.dot(nrm, verts[m]) - d;
        if (s > 1e-6) { ok = false; break; }
        if (s > -1e-6) on.push(m);
      }
      if (!ok) continue;
      const key = on.join();
      if (seen.has(key)) continue;
      seen.add(key);
      const c = V.mul(on.reduce((a, m) => V.add(a, verts[m]), [0, 0, 0]), 1 / on.length);
      const u = V.norm(V.sub(verts[on[0]], c)), w = V.cross(nrm, u);
      const ang = m => { const r = V.sub(verts[m], c); return Math.atan2(V.dot(r, w), V.dot(r, u)); };
      on.sort((a, b) => ang(a) - ang(b));   // anti-horário visto de fora
      faces.push({ idx: on, normal: nrm, center: c, dist: d });
    }
    return faces;
  }

  const SCALE = { 4: 1.25, 6: 0.82, 8: 1.15, 10: 1.12, 12: 1.05, 20: 1.12 };   // raio visual
  const cache = {};

  function solid(sides) {
    if (cache[sides]) return cache[sides];
    let verts = rawVertices(sides);
    const R = Math.max(...verts.map(V.len));
    verts = verts.map(v => V.mul(v, SCALE[sides] / R));
    const faces = hull(verts);
    if (faces.length !== sides) throw new Error('geometria errada no d' + sides + ': ' + faces.length);

    /* Numeração: faces opostas somam N+1 (d4 numera os vértices). */
    const value = new Array(faces.length).fill(0);
    if (sides === 4) faces.forEach((f, i) => { value[i] = i + 1; });
    else {
      let k = 1;
      faces.forEach((f, i) => {
        if (value[i]) return;
        const o = faces.findIndex(g => V.dot(g.normal, f.normal) < -0.999);
        value[i] = k; value[o] = sides + 1 - k; k++;
      });
    }

    /* "Resultado v" é lido nesta direção local: normal da face v, ou vértice v no d4. */
    const axis = [];
    if (sides === 4) verts.forEach((v, i) => { axis[i + 1] = V.norm(v); });
    else faces.forEach((f, i) => { axis[value[i]] = f.normal; });

    const s = { sides, verts, faces, value, axis, radius: SCALE[sides], inradius: faces[0].dist };
    s.sym = symmetries(s);
    return (cache[sides] = s);
  }

  /* Todas as rotações que levam o sólido nele mesmo. */
  function symmetries(s) {
    const frame = (f, j) => {
      const z = f.normal, x = V.norm(V.sub(s.verts[f.idx[j]], f.center));
      return Q.fromBasis(x, V.cross(z, x), z);
    };
    const base = frame(s.faces[0], 0), out = [];
    for (const f of s.faces) for (let j = 0; j < f.idx.length; j++) {
      const q = Q.mul(frame(f, j), Q.conj(base));
      const ok = s.verts.every(v => { const r = Q.rot(q, v); return s.verts.some(u => V.len(V.sub(u, r)) < 1e-5); });
      if (ok) out.push(q);
    }
    return out;
  }

  /* Rotação de simetria que leva o resultado `from` para a posição do resultado `to`.
     Aplicada ao desenho, não muda a física: só quem está em cada lugar. */
  function relabel(s, from, to) {
    const q = s.sym.find(q => V.dot(Q.rot(q, s.axis[from]), s.axis[to]) > 0.9999);
    if (!q) throw new Error('sem simetria ' + from + '->' + to);
    return q;
  }

  /* Qual resultado está para cima numa orientação, e quão reto o dado está. */
  function topOf(s, quat) {
    let best = 0, dot = -2;
    for (let v = 1; v <= s.sides; v++) {
      const y = Q.rot(quat, s.axis[v])[1];
      if (y > dot) { dot = y; best = v; }
    }
    return { value: best, align: dot };
  }

  const api = { V, Q, solid, relabel, topOf, SIDES: [4, 6, 8, 10, 12, 20] };
  if (typeof module !== 'undefined') module.exports = api; else root.GEO = api;
})(typeof globalThis !== 'undefined' ? globalThis : this);
