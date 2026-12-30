/* Sons sintetizados (nenhum arquivo): um estalo para cada impacto da física. */
(function (root) {
  'use strict';
  let ctx = null, noise = null;
  function ready() {
    const AC = root.AudioContext || root.webkitAudioContext;
    if (!AC) return false;
    if (!ctx) {
      ctx = new AC();
      noise = ctx.createBuffer(1, ctx.sampleRate * 0.06, ctx.sampleRate);
      const d = noise.getChannelData(0);
      for (let i = 0; i < d.length; i++) d[i] = (Math.random() * 2 - 1) * Math.pow(1 - i / d.length, 6);   // só timbre
    }
    if (ctx.state === 'suspended') ctx.resume();
    return true;
  }
  function click(strength, volume) {
    if (!ready() || volume <= 0) return;
    const src = ctx.createBufferSource(), f = ctx.createBiquadFilter(), g = ctx.createGain();
    src.buffer = noise; src.playbackRate.value = 0.8 + Math.random() * 0.5;
    f.type = 'bandpass'; f.frequency.value = 2200; f.Q.value = 0.8;
    g.gain.value = Math.min(1, strength / 18) * volume * 1.6;
    src.connect(f).connect(g).connect(ctx.destination);
    src.start();
  }
  root.Sound = { click, ready };
})(window);
