/* Interface: monta o conjunto, sorteia, anima, guarda e testa. */
(function () {
  'use strict';
  const $ = s => document.querySelector(s), $$ = s => [...document.querySelectorAll(s)];
  const { RNG, GEO, PHYS, RULES, Renderer, Sound } = window;

  /* ---------- persistência local ---------- */
  const store = {
    get(k, d) { try { const v = JSON.parse(localStorage.getItem('rpg3d.' + k)); return v === null ? d : v; } catch (e) { return d; } },
    set(k, v) { try { localStorage.setItem('rpg3d.' + k, JSON.stringify(v)); } catch (e) { toast('Não consegui salvar neste aparelho'); } },
  };
  const cfg = Object.assign({ theme: 'rubi', anim: true, speed: 1.8, power: 1, sound: true, volume: 0.5, vibrate: true, crit: 20, fumble: 1, others: false }, store.get('cfg', {}));
  let pool = store.get('pool', [{ sides: 20 }]), mod = store.get('mod', 0), mode = 'normal';
  let history_ = store.get('hist', []), customs = store.get('custom', []);

  let toastTimer;
  function toast(msg) {
    $('#toast').textContent = msg; $('#toast').classList.add('on');
    clearTimeout(toastTimer); toastTimer = setTimeout(() => $('#toast').classList.remove('on'), 2200);
  }
  const el = (tag, text, cls) => { const e = document.createElement(tag); if (text !== undefined) e.textContent = text; if (cls) e.className = cls; return e; };
  const signed = n => (n >= 0 ? '+' : '−') + Math.abs(n);
  const dieName = p => p.name || 'd' + p.sides;

  let view = null;
  try { view = Renderer.create($('#gl')); } catch (e) { console.error(e); }
  if (view) view.setTheme(cfg.theme); else toast('3D indisponível neste aparelho; os resultados continuam funcionando');

  /* ---------- do resultado ao dado 3D ---------- */
  const SOLID_FOR = n => [n, 6, 10, 12, 20, 8, 4].find(s => GEO.SIDES.includes(s) && s % n === 0);
  const range = (n, f) => Array.from({ length: n }, (_, i) => f(i + 1));

  /* Cada dado sorteado vira 0, 1 ou 2 corpos (d100 = dezena + unidade). */
  function bodiesFor(dice) {
    const out = [];
    dice.forEach((d, group) => {
      const look = { group, dim: !d.kept, flag: d.kept ? d.flag : '' };
      if (d.custom) {
        const n = d.faceCount, solid = SOLID_FOR(n);
        if (!solid) return;
        const copy = RNG.below(solid / n);   // qual das faces repetidas: cosmético
        out.push({ sides: solid, value: d.value + n * copy, labels: range(solid, v => d.faces[(v - 1) % n]), ...look });
      } else if (d.sides === 100) {
        const tens = Math.floor(d.value % 100 / 10), units = d.value % 10;
        out.push({ sides: 10, value: tens || 10, labels: range(10, v => String(v % 10) + '0'), ...look });
        out.push({ sides: 10, value: units || 10, labels: range(10, v => String(v % 10)), ...look });
      } else if (GEO.SIDES.includes(d.sides)) out.push({ sides: d.sides, value: d.value, labels: range(d.sides, String), ...look });
    });
    return out;
  }

  /* ---------- animação ---------- */
  let playing = null, onTable = [];   // onTable: corpos parados que podem ser tocados

  /* Mostra na mesa os dados escolhidos, antes de rolar. */
  function preview() {
    if (!view) return;
    const dice = pool.map(p => p.faces
      ? { custom: true, value: 1, faces: p.faces, faceCount: p.faces.length, kept: true }
      : { sides: p.sides, value: p.sides === 100 ? 100 : p.sides, kept: true });
    const bodies = bodiesFor(dice);
    onTable = [];
    if (!bodies.length) { view.setScene([], PHYS.tray(1)); view.setFrame([]); return; }
    const sim = PHYS.still(bodies.map(b => b.sides)), placed = PHYS.present(sim, bodies.map(b => b.value));
    view.setScene(bodies.map((b, i) => ({ sides: b.sides, labels: b.labels, fix: placed[i].fix })), sim.box);
    view.setFrame(sim.frames[0]);
    view.frameDice(0);
  }

  /* Aproxima a câmera do número que caiu (no d100, dos dois dados). */
  function focusDie(i) {
    const hit = onTable[i];
    const group = onTable.map((b, k) => (b.group === hit.group ? k : -1)).filter(k => k >= 0);
    const look = view.lookAt(group[0], onTable[group[0]].value);
    // no d100, alinha o dado das unidades com o das dezenas
    const spin = group.slice(1).map(k => [k, look.yaw - view.lookAt(k, onTable[k].value).yaw]);
    view.frameDice(300, group, look, spin);
  }
  function show(result, title) {
    const bodies = view ? bodiesFor(result.dice) : [];
    onTable = [];
    if (!bodies.length) { if (view) { view.setScene([], PHYS.tray(1)); view.setFrame([]); } return finishRoll(result, title); }
    const list = bodies.map(b => b.sides);
    const sim = cfg.anim ? PHYS.animate(list, RNG.uint32, cfg.power) : PHYS.still(list);
    const placed = PHYS.present(sim, bodies.map(b => b.value));
    const items = bodies.map((b, i) => ({ sides: b.sides, labels: b.labels, dim: b.dim, fix: placed[i].fix }));
    view.setScene(items, sim.box);
    $('#total').textContent = ''; $('#detail').textContent = 'Rolando… (toque para pular)';
    const done = () => {
      playing = null;
      items.forEach((it, i) => {
        if (bodies[i].flag === 'crit') it.tint = [0.85, 0.6, 0.05, 0.85];
        if (bodies[i].flag === 'fumble') it.tint = [0.05, 0.05, 0.06, 0.85];
      });
      view.setFrame(sim.frames[sim.frames.length - 1]);
      onTable = bodies;
      const kept = [...new Set(bodies.filter(b => !b.dim).map(b => b.group))];
      if (kept.length === 1) focusDie(bodies.findIndex(b => b.group === kept[0]));   // um resultado: foca nele
      else view.frameDice(cfg.anim ? 300 : 0);
      /* conferência: a face de cima precisa ser o resultado sorteado */
      const ok = sim.bodies.every((b, i) => GEO.topOf(GEO.solid(b.sides), GEO.Q.mul(b.q, placed[i].fix)).value === bodies[i].value);
      finishRoll(result, title);
      if (!ok) toast('Erro visual: o resultado válido é o número escrito acima');
    };
    if (sim.frames.length < 2) return done();
    let start = null, hit = 0;
    const tick = now => {
      if (playing !== state) return;
      if (start === null) start = now;
      const t = (now - start) / 1000 * cfg.speed, i = Math.floor(t * 60);
      while (hit < sim.hits.length && sim.hits[hit].t <= t) {
        if (cfg.sound && (hit % (1 + (list.length > 6)) === 0)) Sound.click(sim.hits[hit].s, cfg.volume);
        hit++;
      }
      if (i >= sim.frames.length - 1) return done();
      view.setFrame(sim.frames[i]);
      requestAnimationFrame(tick);
    };
    const state = playing = { skip: () => { playing = null; done(); } };
    requestAnimationFrame(tick);
  }

  function describe(r) {
    const parts = r.dice.map(d => {
      const s = (d.sign < 0 ? '−' : '') + (d.custom ? d.name + ': ' + d.label : d.label + ' (d' + d.sides + ')');
      return d.kept ? s : '[' + s + ' descartado]';
    });
    if (r.mod) parts.push(signed(r.mod));
    return parts.join('  ');
  }
  function headline(r) {
    if (r.numeric) return String(r.total);
    return r.dice.filter(d => d.kept).map(d => d.label).join(', ');
  }
  function finishRoll(r, title) {
    $('#total').textContent = headline(r);
    $('#total').className = r.crit && !r.fumble ? 'crit' : r.fumble && !r.crit ? 'fumble' : '';
    const tag = [r.crit ? 'CRÍTICO!' : '', r.fumble ? 'FALHA CRÍTICA!' : ''].filter(Boolean).join(' ');
    const flat = r.dice.some(d => d.custom ? !SOLID_FOR(d.faceCount) : d.sides !== 100 && !GEO.SIDES.includes(d.sides));
    $('#detail').textContent = (tag ? tag + ' · ' : '') + describe(r) + (flat ? ' · (sem modelo 3D para alguns dados)' : '');
    if (cfg.vibrate && navigator.vibrate) navigator.vibrate(r.crit || r.fumble ? [30, 60, 90] : 25);
    renderHistory();
  }
  function record(r, title) {
    history_.unshift({ at: Date.now(), title, total: headline(r), detail: describe(r), crit: r.crit, fumble: r.fumble });
    history_ = history_.slice(0, 200);
    store.set('hist', history_);
  }

  function prepare(r) {   // anexa os rótulos dos dados personalizados
    r.dice.forEach(d => { if (d.custom) { const p = pool[d.group]; d.faces = p.faces; d.faceCount = p.faces.length; } });
    return r;
  }
  function doRoll() {
    if (playing) return playing.skip();
    if (!pool.length) return toast('Adicione pelo menos um dado');
    if (cfg.sound) Sound.ready();
    let r;
    try { r = prepare(RULES.roll(pool, mod, mode, cfg)); } catch (e) { return toast(e.message); }
    const title = poolText() + (mode === 'adv' ? ' (vantagem)' : mode === 'dis' ? ' (desvantagem)' : '');
    record(r, title);   // gravado antes da animação: sair no meio não apaga o resultado
    show(r, title);
  }
  function poolText() {
    const count = new Map();
    pool.forEach(p => count.set(dieName(p), (count.get(dieName(p)) || 0) + 1));
    return [...count].map(([k, n]) => n + '× ' + k).join(' + ') + (mod ? ' ' + signed(mod) : '');
  }

  /* ---------- conjunto ---------- */
  function renderPool() {
    const bar = $('#dicebar'); bar.textContent = '';
    [4, 6, 8, 10, 12, 20, 100].map(sides => ({ sides })).concat(customs).forEach(die => {
      const b = el('button', die.name ? die.name : 'd' + die.sides);
      b.onclick = () => {
        if (pool.length >= RULES.MAX_DICE) return toast('Máximo de ' + RULES.MAX_DICE + ' dados');
        pool.push({ ...die }); changed();
      };
      bar.appendChild(b);
    });
    const box = $('#pool'); box.textContent = '';
    const groups = new Map();
    pool.forEach(p => { const k = dieName(p); groups.set(k, (groups.get(k) || 0) + 1); });
    for (const [name, n] of groups) {
      const b = el('button', n + '× ' + name + '  ✕', 'chip');
      b.setAttribute('aria-label', 'remover um ' + name);
      b.onclick = () => { pool.splice(pool.map(dieName).lastIndexOf(name), 1); changed(); };
      box.appendChild(b);
    }
    if (!pool.length) box.appendChild(el('span', 'Toque num dado para adicionar', 'muted'));
    $('#count').textContent = pool.length + (pool.length === 1 ? ' dado' : ' dados') + ' de ' + RULES.MAX_DICE;
    const hasD20 = pool.some(p => p.sides === 20 && !p.faces);
    if (!hasD20) mode = 'normal';
    $$('#mode button').forEach(b => { b.disabled = !hasD20 && b.dataset.mode !== 'normal'; b.classList.toggle('on', b.dataset.mode === mode); });
    $('#mod').textContent = signed(mod);
    store.set('pool', pool); store.set('mod', mod);
  }
  function changed() {
    if (playing) playing.skip();
    renderPool();
    $('#total').textContent = ''; $('#detail').textContent = pool.length ? 'Toque em ROLAR' : 'Escolha os dados';
    preview();
  }
  $('#roll').onclick = doRoll;
  $('#clear').onclick = () => { pool = []; mod = 0; changed(); };
  $('#modMinus').onclick = () => { mod = Math.max(-999, mod - 1); renderPool(); };
  $('#modPlus').onclick = () => { mod = Math.min(999, mod + 1); renderPool(); };
  $$('#mode button').forEach(b => b.onclick = () => { mode = b.dataset.mode; renderPool(); });

  /* ---------- câmera ---------- */
  const PRESETS = { top: [0, 1.55], table: [0, 1.05], low: [0, 0.55] };
  $$('#views button').forEach(b => b.onclick = () => {
    if (!view) return;
    view.resetHome(); [view.cam.yaw, view.cam.pitch] = PRESETS[b.dataset.view]; view.cam.zoom = 1;
    view.frameDice(250);
  });
  const touches = new Map();
  let moved = 0;
  const cv = $('#gl');
  cv.addEventListener('pointerdown', e => { cv.setPointerCapture(e.pointerId); touches.set(e.pointerId, [e.clientX, e.clientY]); if (touches.size === 1) moved = 0; });
  cv.addEventListener('pointermove', e => {
    const old = touches.get(e.pointerId);
    if (!old || !view) return;
    const now = [e.clientX, e.clientY];
    if (touches.size === 1) {
      view.cam.yaw -= (now[0] - old[0]) * 0.008;
      view.cam.pitch = Math.min(1.55, Math.max(0.3, view.cam.pitch + (now[1] - old[1]) * 0.006));
    } else {
      const other = [...touches].find(t => t[0] !== e.pointerId)[1];
      const a = Math.hypot(old[0] - other[0], old[1] - other[1]), b = Math.hypot(now[0] - other[0], now[1] - other[1]);
      if (b > 10) view.cam.zoom = Math.min(2, Math.max(0.45, view.cam.zoom * a / b));
    }
    moved += Math.abs(now[0] - old[0]) + Math.abs(now[1] - old[1]);
    touches.set(e.pointerId, now);
    view.draw();
  });
  const lift = e => {
    if (e.type === 'pointerup' && touches.has(e.pointerId) && moved < 8 && view) {
      if (playing) playing.skip();
      else if (onTable.length) {   // tocar num dado foca nele; tocar fora volta a mostrar todos
        const r = cv.getBoundingClientRect(), i = view.pick(e.clientX - r.left, e.clientY - r.top);
        if (i >= 0) focusDie(i); else view.frameDice(400);
      }
    }
    touches.delete(e.pointerId);
  };
  cv.addEventListener('pointerup', lift); cv.addEventListener('pointercancel', lift);
  window.addEventListener('resize', () => view && view.draw());

  /* ---------- abas ---------- */
  function openTab(id) {
    $$('.tab').forEach(t => t.classList.toggle('on', t.id === id));
    $$('nav button').forEach(b => b.classList.toggle('on', b.dataset.tab === id));
    if (id === 'mesa' && view) view.draw();
  }
  $$('nav button').forEach(b => b.onclick = () => {
    if (b.dataset.tab !== 'mesa') history.pushState({ tab: b.dataset.tab }, '');
    openTab(b.dataset.tab);
  });
  window.addEventListener('popstate', e => openTab(e.state ? e.state.tab : 'mesa'));

  /* ---------- histórico ---------- */
  function renderHistory() {
    const ul = $('#histList'); ul.textContent = '';
    history_.forEach(h => {
      const li = el('li'), left = el('div');
      const when = new Date(h.at).toLocaleString('pt-BR', { day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit' });
      left.append(el('div', h.title), el('div', h.detail, 'muted'), el('div', when, 'muted'));
      li.append(left, el('b', h.total, h.crit ? 'crit' : h.fumble ? 'fumble' : ''));
      ul.appendChild(li);
    });
    $('#summary').textContent = history_.length
      ? history_.length + ' rolagens · ' + history_.filter(h => h.crit).length + ' com crítico · ' + history_.filter(h => h.fumble).length + ' com falha'
      : 'Nenhuma rolagem ainda.';
    $('#histClear').disabled = !history_.length;
  }
  let armed = 0;   // confirmação em dois toques (confirm() é bloqueado em alguns navegadores)
  $('#histClear').onclick = () => {
    if (Date.now() - armed > 3000) { armed = Date.now(); return toast('Toque de novo para apagar o histórico'); }
    armed = 0; history_ = []; store.set('hist', history_); renderHistory();
  };

  /* ---------- gráfico ---------- */
  function chart(canvas, values, expected, first, last) {
    canvas.classList.add('on');
    const dpr = window.devicePixelRatio || 1, w = canvas.clientWidth, h = canvas.clientHeight;
    canvas.width = w * dpr; canvas.height = h * dpr;
    const g = canvas.getContext('2d'); g.scale(dpr, dpr);
    const top = Math.max(...values, expected || 0) * 1.12, bw = w / values.length, base = h - 16;
    g.fillStyle = '#c9404c';
    values.forEach((v, i) => g.fillRect(i * bw, base - v / top * base, Math.max(1, bw - (bw > 4 ? 2 : 0)), v / top * base));
    if (expected) { g.fillStyle = '#ffd35a'; g.fillRect(0, base - expected / top * base, w, 1.5); }
    g.fillStyle = '#92929e'; g.font = '11px sans-serif';
    g.textAlign = 'left'; g.fillText(first, 0, h - 3); g.textAlign = 'right'; g.fillText(last, w, h - 3);
  }

  /* ---------- calculadora ---------- */
  const pct = p => (p * 100).toLocaleString('pt-BR', { maximumFractionDigits: p < 0.01 ? 3 : 1 }) + '%';
  $('#calcOdds').onclick = () => {
    try {
      const d = RULES.distribution($('#expr').value), t = Number($('#target').value) || 0;
      $('#calcOut').textContent = 'Mínimo ' + d.min + ' · Máximo ' + d.max + ' · Média ' + d.mean.toFixed(2) + ' · Chance de ' + t + ' ou mais: ' + pct(d.atLeast(t));
      chart($('#calcChart'), d.rows.map(r => r[1]), 0, String(d.min), String(d.max));
    } catch (e) { toast(e.message); }
  };
  $('#calcRoll').onclick = () => {
    if (playing) playing.skip();
    let r;
    try { r = RULES.rollExpr($('#expr').value, cfg); } catch (e) { return toast(e.message); }
    const title = $('#expr').value.trim();
    record(r, title); openTab('mesa'); show(r, title);
  };

  /* ---------- testes ---------- */
  const testDice = () => [4, 6, 8, 10, 12, 20, 100].map(sides => ({ sides })).concat(customs);
  function renderTestDice() {
    const s = $('#testDie'); s.textContent = '';
    testDice().forEach((d, i) => { const o = el('option', dieName(d)); o.value = i; s.appendChild(o); });
    s.value = 5;
  }
  const VERDICT = { ok: '✅ Sem sinal de desequilíbrio', suspeito: '⚠️ Desvio suspeito: repita o teste', poucas: 'Poucas rolagens para concluir' };
  function run(die, n, progress) {
    const sides = die.faces ? die.faces.length : die.sides, counts = new Array(sides).fill(0);
    let done = 0;
    return new Promise((ok, fail) => (function step() {
      try {
        const end = Math.min(n, done + 50000);
        for (; done < end; done++) counts[RNG.die(sides) - 1]++;
      } catch (e) { return fail(e); }
      progress(done / n);
      if (done < n) setTimeout(step, 0); else ok({ counts, a: RULES.analyze(counts), sides });
    })());
  }
  async function testing(job) {
    const buttons = [$('#testRun'), $('#testAll'), $('#test3d')];
    buttons.forEach(b => b.disabled = true);
    $('#testTable').textContent = ''; $('#testChart').classList.remove('on');
    try { await job(); } catch (e) { $('#testOut').textContent = e.message; }
    buttons.forEach(b => b.disabled = false);
  }
  function table(head, rows) {
    const t = el('table');
    [head].concat(rows).forEach((r, i) => { const tr = el('tr'); r.forEach(c => tr.appendChild(el(i ? 'td' : 'th', c))); t.appendChild(tr); });
    $('#testTable').textContent = ''; $('#testTable').appendChild(t);
  }
  $('#testRun').onclick = () => testing(async () => {
    const die = testDice()[$('#testDie').value], n = +$('#testN').value;
    const { counts, a, sides } = await run(die, n, p => $('#testOut').textContent = 'Rolando ' + Math.round(p * 100) + '%…');
    const lines = [VERDICT[a.verdict], dieName(die) + ' · ' + n.toLocaleString('pt-BR') + ' rolagens', 'Cada face: chance teórica ' + pct(1 / sides) + ' (' + a.expected.toFixed(1) + ' vezes)',
      'Maior desvio: ' + pct(a.maxDev), 'Qui-quadrado: ' + a.chi.toFixed(2) + ' (' + a.df + ' graus) · p = ' + a.pValue.toFixed(4)];
    $('#testOut').textContent = ''; lines.forEach(l => $('#testOut').appendChild(el('div', l)));
    const label = v => die.faces ? die.faces[v - 1] : String(v);
    chart($('#testChart'), counts, a.expected, label(1), label(sides));
    table(['Face', 'Vezes', 'Freq.', 'z'], counts.map((c, i) => [label(i + 1), c.toLocaleString('pt-BR'), pct(c / n), a.z[i].toFixed(2)]));
  });
  $('#testAll').onclick = () => testing(async () => {
    const n = +$('#testN').value, rows = [];
    for (const die of testDice()) {
      const { a } = await run(die, n, p => $('#testOut').textContent = 'Testando ' + dieName(die) + ' ' + Math.round(p * 100) + '%…');
      rows.push([dieName(die), pct(a.maxDev), a.pValue.toFixed(3), a.verdict === 'ok' ? '✅' : a.verdict === 'poucas' ? 'poucas' : '⚠️']);
    }
    $('#testOut').textContent = 'Concluído: ' + n.toLocaleString('pt-BR') + ' rolagens por dado.';
    table(['Dado', 'Maior desvio', 'p', 'Estado'], rows);
  });
  $('#test3d').onclick = () => testing(async () => {
    let good = 0, total = 0, repeats = 0;
    for (let i = 0; i < 120; i++) {
      const sides = GEO.SIDES[i % 6], value = RNG.die(sides), sim = PHYS.animate([sides], RNG.uint32, cfg.power);
      const [p] = PHYS.present(sim, [value]);
      if (p.shown.value === value && p.shown.align >= PHYS.FLAT) good++;
      total++; repeats += sim.attempts - 1;
      if (i % 6 === 5) { $('#testOut').textContent = 'Conferindo ' + total + '/120…'; await new Promise(r => setTimeout(r, 0)); }
    }
    $('#testOut').textContent = (good === total ? '✅ ' : '⚠️ ') + good + ' de ' + total + ' arremessos com a face de cima igual ao resultado. Animações repetidas: ' + repeats + '.';
  });

  /* ---------- ajustes e dados personalizados ---------- */
  function bindSettings() {
    for (const key of Object.keys(cfg)) {
      const input = document.getElementById(key);
      if (!input) continue;
      const write = () => { if (input.type === 'checkbox') input.checked = cfg[key]; else input.value = cfg[key]; };
      write();
      input.onchange = () => {
        if (input.type === 'checkbox') cfg[key] = input.checked;
        else if (key === 'theme') cfg[key] = input.value;
        else {
          let v = Number(input.value);
          if (input.type === 'number') v = Math.round(Math.min(+input.max, Math.max(+input.min, v || +input.min)));
          cfg[key] = v;
        }
        if (cfg.fumble >= cfg.crit) { cfg.fumble = cfg.crit - 1; document.getElementById('fumble').value = cfg.fumble; }
        write(); store.set('cfg', cfg);
        if (key === 'theme' && view) view.setTheme(cfg.theme);
      };
    }
  }
  function renderCustoms() {
    const ul = $('#cList'); ul.textContent = '';
    customs.forEach((c, i) => {
      const li = el('li'), left = el('div'), del = el('button', 'Apagar');
      left.append(el('div', c.name), el('div', c.faces.length + ' faces' + (SOLID_FOR(c.faces.length) ? ' · 3D' : ' · sem modelo 3D'), 'muted'));
      del.onclick = () => {
        customs.splice(i, 1); pool = pool.filter(p => p.name !== c.name);
        store.set('custom', customs); renderCustoms(); renderPool(); renderTestDice();
      };
      li.append(left, del); ul.appendChild(li);
    });
  }
  $('#cAdd').onclick = () => {
    const name = $('#cName').value.trim(), text = $('#cFaces').value.trim();
    const faces = /^\d+$/.test(text) ? (+text <= 1000 ? range(+text, String) : []) : text.split(',').map(s => s.trim().slice(0, 10)).filter(Boolean);
    const msg = !name ? 'Dê um nome ao dado' : /^d\d+$/i.test(name) || customs.some(c => c.name === name) ? 'Esse nome já existe' : faces.length < 2 || faces.length > 1000 ? 'Use de 2 a 1000 faces' : '';
    if (msg) { $('#cMsg').textContent = msg; return; }
    customs.push({ name, faces, sides: faces.length });
    store.set('custom', customs); $('#cName').value = $('#cFaces').value = ''; $('#cMsg').textContent = 'Criado. Ele aparece na Mesa, depois do d100.';
    renderCustoms(); renderPool(); renderTestDice();
  };

  bindSettings(); renderPool(); renderHistory(); renderCustoms(); renderTestDice();
  if (!RNG.secure) toast('Este aparelho não tem gerador seguro: não é possível rolar');
  preview();
})();
