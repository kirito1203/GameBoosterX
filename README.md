# RPG Dice 3D

App Android offline de dados de RPG (d4, d6, d8, d10, d12, d20, d100). Link creator.

## Código (`app/src/main/assets/js`)
- `rng.js` sorteio com `crypto.getRandomValues` e amostragem por rejeição
- `geometry.js` sólidos, numeração e simetrias
- `physics.js` física própria; não recebe o resultado
- `rules.js` rolagem, expressões, probabilidades, estatística
- `render.js` WebGL · `audio.js` sons · `app.js` interface

## Como a face de cima bate com o resultado
O resultado é sorteado antes. A física roda sem conhecê-lo. No desenho, o dado recebe
uma rotação de simetria do próprio sólido, que leva a face sorteada para o lugar da face
que parou em cima. A trajetória não muda.

## Limites
- d100 são dois d10 (dezena e unidade).
- Dado personalizado com quantidade de faces que não cabe num sólido aparece sem 3D.

## Testes
    node --test tests/*.test.js
    python3 tests/ui.py
