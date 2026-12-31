/* Renderizador WebGL próprio: dados texturizados, sombras, mesa e câmera orbital. */
(function (root) {
  'use strict';
  const { V, Q, solid } = root.GEO;

  const VS = `attribute vec3 p; attribute vec3 n; attribute vec2 t;
    uniform mat4 vp; uniform vec3 pos; uniform vec4 q; uniform float sc;
    varying vec3 vn; varying vec2 vt; varying vec3 vw;
    vec3 r(vec3 v){ vec3 u=2.0*cross(q.xyz,v); return v+q.w*u+cross(q.xyz,u); }
    void main(){ vw=r(p*sc)+pos; vn=r(n); vt=t; gl_Position=vp*vec4(vw,1.0); }`;
  const FS = `precision mediump float;
    uniform sampler2D tex; uniform vec3 eye; uniform vec4 tint; uniform int kind; uniform float dim;
    varying vec3 vn; varying vec2 vt; varying vec3 vw;
    void main(){
      if(kind==1){ float a=1.0-smoothstep(0.25,1.0,length(vt)); gl_FragColor=vec4(0.0,0.0,0.0,a*tint.a); return; }
      if(kind==2){ float v=1.0-0.55*smoothstep(0.0,14.0,length(vw.xz)); gl_FragColor=vec4(tint.rgb*v,1.0); return; }
      vec3 N=normalize(vn), E=normalize(eye-vw), L=normalize(E*0.7+vec3(0.2,0.8,0.2));
      vec3 base=texture2D(tex,vt).rgb;
      base=mix(base,tint.rgb,tint.a*(1.0-smoothstep(0.55,0.9,base.g)));
      float diff=max(dot(N,L),0.0), spec=pow(max(dot(reflect(-L,N),E),0.0),28.0);
      gl_FragColor=vec4((base*(0.55+0.55*diff)+spec*0.3)*dim,1.0);
    }`;

  const THEMES = {
    rubi: { body: '#8f1420', edge: '#c9404c', ink: '#fff6ea', table: [0.10, 0.09, 0.11] },
    safira: { body: '#173a8c', edge: '#4d74d0', ink: '#ffffff', table: [0.07, 0.09, 0.13] },
    esmeralda: { body: '#0f6248', edge: '#35a57f', ink: '#fbfff8', table: [0.06, 0.11, 0.09] },
    obsidiana: { body: '#202027', edge: '#55555f', ink: '#ffd36b', table: [0.13, 0.11, 0.10] },
  };

  function create(canvas) {
    const gl = canvas.getContext('webgl', { antialias: true });
    if (!gl) return null;
    const sh = (type, src) => {
      const s = gl.createShader(type); gl.shaderSource(s, src); gl.compileShader(s);
      if (!gl.getShaderParameter(s, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(s));
      return s;
    };
    let prog, loc, meshes, textures, quad, floor;
    const cam = { yaw: 0, pitch: 1.15, zoom: 1 };
    let theme = 'rubi', scene = [], poses = [], box = { w: 4, d: 5 };
    let focus = { x: 0, z: 0, w: 4, d: 5 }, tween = 0, home = null;

    function buffer(data) {
      const b = gl.createBuffer(); gl.bindBuffer(gl.ARRAY_BUFFER, b);
      gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(data), gl.STATIC_DRAW);
      return { b, n: data.length / 8 };
    }

    /* Base 2D de cada face, usada tanto na malha quanto no desenho dos números. */
    function faceFrame(s, f) {
      let apex = f.idx[0];
      if (s.sides === 10) apex = f.idx.find(i => Math.abs(s.verts[i][0]) < 1e-6 && Math.abs(s.verts[i][2]) < 1e-6);
      const up = V.norm(V.sub(s.verts[apex], f.center)), right = V.cross(up, f.normal);
      const pts = f.idx.map(i => { const r = V.sub(s.verts[i], f.center); return [V.dot(r, right), V.dot(r, up), i]; });
      const ext = Math.max(...pts.map(p => Math.hypot(p[0], p[1])));
      return { pts, ext };
    }
    function layout(sides) {
      const cols = Math.ceil(Math.sqrt(sides)), rows = Math.ceil(sides / cols);
      return { cols, rows, cell: (i, x, y) => [(i % cols + 0.5 + x * 0.49) / cols, (Math.floor(i / cols) + 0.5 - y * 0.49) / rows] };
    }

    function mesh(sides) {
      if (meshes[sides]) return meshes[sides];
      const s = solid(sides), lay = layout(sides), data = [];
      s.faces.forEach((f, i) => {
        const fr = faceFrame(s, f);
        const vert = k => { const [x, y, vi] = fr.pts[k]; data.push(...s.verts[vi], ...f.normal, ...lay.cell(i, x / fr.ext, y / fr.ext)); };
        for (let k = 1; k < f.idx.length - 1; k++) { vert(0); vert(k); vert(k + 1); }
      });
      return (meshes[sides] = buffer(data));
    }

    function texture(sides, labels) {
      const key = theme + '|' + sides + '|' + labels.join('\u0001');
      if (textures[key]) return textures[key];
      const s = solid(sides), lay = layout(sides), T = THEMES[theme];
      const c = document.createElement('canvas'); c.width = c.height = 1024;
      const g = c.getContext('2d');
      g.fillStyle = T.body; g.fillRect(0, 0, 1024, 1024);
      s.faces.forEach((f, i) => {
        const fr = faceFrame(s, f), cw = 1024 / lay.cols, ch = 1024 / lay.rows;
        const P = (x, y) => [(i % lay.cols + 0.5 + x * 0.49) * cw, (Math.floor(i / lay.cols) + 0.5 - y * 0.49) * ch];
        g.save(); g.beginPath();
        fr.pts.forEach(([x, y], k) => { const p = P(x / fr.ext, y / fr.ext); k ? g.lineTo(...p) : g.moveTo(...p); });
        g.closePath(); g.clip();
        g.strokeStyle = T.edge; g.lineWidth = cw * 0.05; g.stroke();
        const write = (text, x, y, size, ang) => {
          g.save(); g.translate(...P(x, y)); g.scale(cw / ch < 1 ? 1 : ch / cw, cw / ch < 1 ? cw / ch : 1); g.rotate(ang);
          g.fillStyle = T.ink; g.textAlign = 'center'; g.textBaseline = 'middle';
          let px = size * Math.max(cw, ch) * 0.49;
          g.font = '800 ' + px + 'px sans-serif';
          const max = size * 2.1 * Math.max(cw, ch) * 0.49, w = g.measureText(text).width;
          if (w > max) { px *= max / w; g.font = '800 ' + px + 'px sans-serif'; }
          g.fillText(text, 0, 0);
          if (text === '6' || text === '9') g.fillRect(-px * 0.25, px * 0.42, px * 0.5, px * 0.09);
          g.restore();
        };
        if (sides === 4) {
          for (const [x, y, vi] of fr.pts) write(labels[vi], x / fr.ext * 0.52, y / fr.ext * 0.52, 0.3, Math.atan2(x, y));
        } else {
          const size = { 6: 0.72, 8: 0.45, 10: 0.36, 12: 0.5, 20: 0.36 }[sides];
          write(labels[s.value[i] - 1], 0, sides === 10 ? -0.08 : 0, size, 0);
        }
        g.restore();
      });
      const t = gl.createTexture(); gl.bindTexture(gl.TEXTURE_2D, t);
      gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, c);
      gl.generateMipmap(gl.TEXTURE_2D);
      gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.LINEAR_MIPMAP_LINEAR);
      return (textures[key] = t);
    }

    function init() {
      meshes = {}; textures = {};
      prog = gl.createProgram();
      gl.attachShader(prog, sh(gl.VERTEX_SHADER, VS)); gl.attachShader(prog, sh(gl.FRAGMENT_SHADER, FS));
      gl.linkProgram(prog); gl.useProgram(prog);
      loc = {};
      for (const a of ['p', 'n', 't']) loc[a] = gl.getAttribLocation(prog, a);
      for (const u of ['vp', 'pos', 'q', 'sc', 'tex', 'eye', 'tint', 'kind', 'dim']) loc[u] = gl.getUniformLocation(prog, u);
      const q = [];
      for (const [x, z] of [[-1, -1], [1, 1], [1, -1], [-1, -1], [-1, 1], [1, 1]]) q.push(x, 0, z, 0, 1, 0, x, z);
      quad = buffer(q); floor = quad;
    }

    function viewProj(aspect) {
      const fov = 0.7, t = Math.tan(fov / 2);
      // 0.74: reserva o alto da tela para o resultado
      const dist = Math.max((focus.w + 0.4) / (t * aspect), (focus.d * Math.max(Math.sin(cam.pitch), 0.6) + 0.4) / (t * 0.74)) * cam.zoom;
      const eye = [dist * Math.cos(cam.pitch) * Math.sin(cam.yaw), dist * Math.sin(cam.pitch), dist * Math.cos(cam.pitch) * Math.cos(cam.yaw)];
      const at = [focus.x, 0.5, focus.z];
      const z = V.norm(eye), x = V.norm(V.cross([0, 1, 0], z)), y = V.cross(z, x);
      const view = [x[0], y[0], z[0], 0, x[1], y[1], z[1], 0, x[2], y[2], z[2], 0, -V.dot(x, V.add(eye, at)), -V.dot(y, V.add(eye, at)), -V.dot(z, V.add(eye, at)), 1];
      const n = 1, f = dist * 4, p = [1 / (t * aspect), 0, 0, 0, 0, 1 / t, 0, 0, 0, 0.14, (f + n) / (n - f), -1, 0, 0, 2 * f * n / (n - f), 0];
      const m = new Array(16).fill(0);
      for (let c = 0; c < 4; c++) for (let r = 0; r < 4; r++) for (let k = 0; k < 4; k++) m[c * 4 + r] += p[k * 4 + r] * view[c * 4 + k];
      return { m, eye: V.add(eye, at) };
    }

    function bind(buf) {
      gl.bindBuffer(gl.ARRAY_BUFFER, buf.b);
      gl.enableVertexAttribArray(loc.p); gl.vertexAttribPointer(loc.p, 3, gl.FLOAT, false, 32, 0);
      gl.enableVertexAttribArray(loc.n); gl.vertexAttribPointer(loc.n, 3, gl.FLOAT, false, 32, 12);
      gl.enableVertexAttribArray(loc.t); gl.vertexAttribPointer(loc.t, 2, gl.FLOAT, false, 32, 24);
    }
    function item(buf, kind, pos, q, sc, tint) {
      bind(buf);
      gl.uniform1i(loc.kind, kind); gl.uniform3fv(loc.pos, pos); gl.uniform4fv(loc.q, q); gl.uniform1f(loc.sc, sc); gl.uniform4fv(loc.tint, tint);
      gl.drawArrays(gl.TRIANGLES, 0, buf.n);
    }

    function draw() {
      if (gl.isContextLost()) return;
      const dpr = Math.min(root.devicePixelRatio || 1, 2), w = Math.round(canvas.clientWidth * dpr), h = Math.round(canvas.clientHeight * dpr);
      if (!w || !h) return;
      if (canvas.width !== w || canvas.height !== h) { canvas.width = w; canvas.height = h; }
      gl.viewport(0, 0, w, h);
      const T = THEMES[theme], { m, eye } = viewProj(w / h);
      gl.clearColor(T.table[0] * 0.45, T.table[1] * 0.45, T.table[2] * 0.45, 1);
      gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
      gl.uniformMatrix4fv(loc.vp, false, m); gl.uniform3fv(loc.eye, eye); gl.uniform1i(loc.tex, 0); gl.uniform1f(loc.dim, 1);
      gl.enable(gl.DEPTH_TEST); gl.disable(gl.BLEND);
      item(floor, 2, [0, -0.01, 0], [0, 0, 0, 1], 30, [...T.table, 1]);
      gl.enable(gl.BLEND); gl.blendFunc(gl.SRC_ALPHA, gl.ONE_MINUS_SRC_ALPHA); gl.depthMask(false);
      poses.forEach((p, i) => {
        const s = solid(scene[i].sides), k = Math.max(0.15, 1 - p[1] / 12);
        item(quad, 1, [p[0] - 0.15 * p[1], 0.005, p[2] - 0.15 * p[1]], [0, 0, 0, 1], s.radius * 1.25, [0, 0, 0, 0.6 * k]);
      });
      gl.depthMask(true); gl.disable(gl.BLEND);
      poses.forEach((p, i) => {
        const d = scene[i];
        gl.bindTexture(gl.TEXTURE_2D, texture(d.sides, d.labels));
        gl.uniform1f(loc.dim, d.dim ? 0.42 : 1);
        const q = Q.mul([p[3], p[4], p[5], p[6]], d.fix);
        item(mesh(d.sides), 0, [p[0], p[1], p[2]], q, 1, d.tint || [0, 0, 0, 0]);
      });
    }

    init();
    canvas.addEventListener('webglcontextlost', e => e.preventDefault());
    canvas.addEventListener('webglcontextrestored', () => { init(); draw(); });
    return {
      cam, draw,
      setTheme(t) { theme = THEMES[t] ? t : 'rubi'; draw(); },
      setScene(items, b) {
        scene = items; box = b; tween++; focus = { x: 0, z: 0, w: b.w, d: b.d };
        if (home) { Object.assign(cam, home); home = null; }   // volta à câmera que a pessoa usava
      },
      resetHome() { home = null; },
      /* Enquadra os dados parados (todos, ou só os de `only`). `look` gira a câmera até o número. */
      frameDice(ms = 450, only = null, look = null, spin = []) {
        const list = only ? only.map(i => poses[i]) : poses;
        if (!list.length) return;
        const xs = list.map(p => p[0]), zs = list.map(p => p[2]), mid = a => (Math.min(...a) + Math.max(...a)) / 2;
        const close = !!look, pad = close ? 0.5 : 1.3;
        const to = {
          x: mid(xs), z: mid(zs),
          w: Math.max(close ? 1.5 : 2.4, (Math.max(...xs) - Math.min(...xs)) / 2 + pad + (close ? 0.6 : 0)),
          d: Math.max(close ? 1.6 : 2.6, (Math.max(...zs) - Math.min(...zs)) / 2 + pad + (close ? 0.6 : 0)),
        };
        if (look && !home) home = { ...cam };
        const from = { ...focus }, c0 = { ...cam }, id = ++tween;
        const spins = spin.map(([i, a]) => [i, Math.atan2(Math.sin(a), Math.cos(a)), [...poses[i]]]);
        poses = poses.map(p => [...p]);   // não mexe nos quadros gravados da animação
        const turn = look ? Math.atan2(Math.sin(look.yaw - c0.yaw), Math.cos(look.yaw - c0.yaw)) : 0;   // caminho curto
        let start = null;
        const step = now => {
          if (id !== tween) return;
          if (start === null) start = now;
          const k = ms ? Math.min(1, (now - start) / ms) : 1, e = k * k * (3 - 2 * k);
          for (const key in to) focus[key] = from[key] + (to[key] - from[key]) * e;
          if (look) { cam.yaw = c0.yaw + turn * e; cam.pitch = c0.pitch + (look.pitch - c0.pitch) * e; cam.zoom = c0.zoom + (1 - c0.zoom) * e; }
          for (const [i, a, p] of spins) {   // gira o dado parado em pé; a face de cima não muda
            const q = Q.mul([0, Math.sin(a * e / 2), 0, Math.cos(a * e / 2)], p.slice(3));
            poses[i].splice(3, 4, ...q);
          }
          draw();
          if (k < 1) requestAnimationFrame(step);
        };
        requestAnimationFrame(step);
      },
      /* De onde olhar para ler o resultado `value` do dado i em pé. */
      lookAt(i, value) {
        const d = scene[i], p = poses[i], s = solid(d.sides);
        const q = Q.mul([p[3], p[4], p[5], p[6]], d.fix);
        if (d.sides === 4) {   // no d4 o número fica na ponta: olha de frente para um lado
          const f = s.faces.find(f => f.idx.includes(value - 1) && Q.rot(q, f.normal)[1] > 0);
          const n = Q.rot(q, f.normal);
          return { yaw: Math.atan2(n[0], n[2]), pitch: 0.75 };
        }
        const f = s.faces[s.value.indexOf(value)];
        const fr = faceFrame(s, f);
        let apex = f.idx[0];
        if (d.sides === 10) apex = f.idx.find(v => Math.abs(s.verts[v][0]) < 1e-6 && Math.abs(s.verts[v][2]) < 1e-6);
        const up = Q.rot(q, V.norm(V.sub(s.verts[apex], f.center)));
        return { yaw: Math.atan2(-up[0], -up[2]), pitch: 1.5 };
      },
      /* Índice do dado tocado na tela, ou -1. */
      pick(x, y) {
        const w = canvas.clientWidth, h = canvas.clientHeight, { m } = viewProj(w / h);
        let best = -1, dist = 1e9;
        poses.forEach((p, i) => {
          const c = [0, 1, 2, 3].map(r => m[r] * p[0] + m[4 + r] * p[1] + m[8 + r] * p[2] + m[12 + r]);
          const sx = (c[0] / c[3] + 1) / 2 * w, sy = (1 - c[1] / c[3]) / 2 * h, d = Math.hypot(sx - x, sy - y);
          const reach = Math.max(24, solid(scene[i].sides).radius * h * 0.75 / c[3]);
          if (d < reach && d < dist) { dist = d; best = i; }
        });
        return best;
      },
      setFrame(f) { poses = f; draw(); },
    };
  }
  root.Renderer = { create, THEMES };
})(window);
