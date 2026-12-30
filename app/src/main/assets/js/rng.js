/* Sorteio: crypto.getRandomValues com amostragem por rejeição (sem viés de módulo). */
(function (root) {
  'use strict';
  const cryptoObj = root.crypto && root.crypto.getRandomValues ? root.crypto : null;
  const buf = new Uint32Array(4096);
  let pos = buf.length;

  function uint32() {
    if (!cryptoObj) throw new Error('Gerador seguro indisponível neste aparelho');
    if (pos >= buf.length) { cryptoObj.getRandomValues(buf); pos = 0; }
    return buf[pos++];
  }

  /* Inteiro uniforme em [0, n). `source` só é trocado nos testes. */
  function below(n, source = uint32) {
    if (!Number.isInteger(n) || n < 1 || n > 0x100000000) throw new RangeError('n inválido: ' + n);
    const limit = 0x100000000 - (0x100000000 % n);   // maior múltiplo de n
    let x;
    do { x = source(); } while (x >= limit);          // descarta a sobra
    return x % n;
  }

  const die = sides => 1 + below(sides);

  /* Gerador com semente, SÓ para a parte visual (posição e giro do arremesso). */
  function visual(seed) {
    let a = seed >>> 0;
    return function () {
      a = (a + 0x6D2B79F5) >>> 0;
      let t = a;
      t = Math.imul(t ^ (t >>> 15), t | 1);
      t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
      return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
    };
  }

  const api = { uint32, below, die, visual, secure: !!cryptoObj };
  if (typeof module !== 'undefined') module.exports = api; else root.RNG = api;
})(typeof globalThis !== 'undefined' ? globalThis : this);
