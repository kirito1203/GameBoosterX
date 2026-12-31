"""Teste da interface num navegador de verdade, em tela de celular."""
import pathlib, sys
from playwright.sync_api import sync_playwright

root = pathlib.Path(__file__).resolve().parent.parent
url = (root / 'app/src/main/assets/index.html').as_uri()
shots = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else '/tmp/shots'); shots.mkdir(exist_ok=True)

with sync_playwright() as p:
    b = p.chromium.launch(args=['--use-gl=swiftshader', '--enable-unsafe-swiftshader', '--enable-webgl', '--ignore-gpu-blocklist'])
    ctx = b.new_context(viewport={'width': 360, 'height': 780}, device_scale_factor=2, has_touch=True)
    ctx.set_offline(True)
    pg = ctx.new_page()
    errors = []
    pg.on('pageerror', lambda e: errors.append(str(e)))
    pg.on('console', lambda m: m.type == 'error' and errors.append(m.text))
    pg.goto(url)
    def wait():
        pg.wait_for_function("!document.querySelector('#detail').textContent.startsWith('Rolando')", timeout=60000)
    def clean():
        pg.wait_for_timeout(700)
        assert 'Erro visual' not in pg.inner_text('#toast')
    pg.screenshot(path=shots / '1-inicio.png')

    for d in ['d4', 'd6', 'd8', 'd10', 'd12', 'd100']:
        pg.click(f'#dicebar >> text="{d}"')
    assert pg.inner_text('#count') == '7 dados de 40'   # 6 + o d20 inicial
    pg.click('#modPlus'); pg.click('#roll'); wait(); clean()
    assert pg.inner_text('#total').isdigit()
    pg.screenshot(path=shots / '2-sete-dados.png')
    pg.click('[data-view=top]'); pg.screenshot(path=shots / '3-cima.png')

    pg.click('#clear'); pg.click('#dicebar >> text="d6"'); pg.wait_for_timeout(300)
    pg.screenshot(path=shots / 'a-previa-1.png')
    for d in ['d20', 'd100', 'd4']:
        pg.click(f'#dicebar >> text="{d}"')
    pg.wait_for_timeout(300); pg.screenshot(path=shots / 'b-previa-4.png')
    for n, d in enumerate(['d4', 'd6', 'd8', 'd10', 'd12', 'd20', 'd100']):
        pg.click('#clear'); pg.click(f'#dicebar >> text="{d}"'); pg.click('#roll'); wait(); clean()
        pg.screenshot(path=shots / f'foco-{d}.png')
    # tocar num dado, com vários na mesa, aproxima a câmera dele
    # (sem animação os dados param em posição fixa, então o toque é previsível)
    pg.click('nav >> text=Ajustes'); pg.uncheck('#anim'); pg.click('nav >> text=Mesa')
    pg.click('#clear'); pg.click('#dicebar >> text="d6"'); pg.click('#dicebar >> text="d6"'); pg.click('#roll'); wait(); clean()
    box = pg.locator('#gl').bounding_box()
    before = pg.locator('#gl').screenshot()
    pg.screenshot(path=shots / 'c-dois.png')
    hit = False
    for fx in (0.3, 0.25, 0.35, 0.2, 0.4):
        for fy in (0.55, 0.5, 0.6, 0.45, 0.65):
            if not hit:
                pg.mouse.click(box['x'] + box['width'] * fx, box['y'] + box['height'] * fy)
                pg.wait_for_timeout(600)
                hit = pg.locator('#gl').screenshot() != before
    assert hit, 'toque no dado não focou'
    pg.screenshot(path=shots / 'd-tocado.png')
    pg.click('nav >> text=Ajustes'); pg.check('#anim'); pg.click('nav >> text=Mesa')
    pg.click('#clear'); pg.click('#dicebar >> text="d20"'); pg.click('[data-mode=adv]'); pg.click('#roll'); wait(); clean()
    assert 'descartado' in pg.inner_text('#detail')
    pg.screenshot(path=shots / '4-vantagem.png')

    pg.click('#clear'); assert pg.is_disabled('[data-mode=adv]')
    pg.click('#roll'); assert 'Adicione' in pg.inner_text('#toast')

    pg.click('nav >> text=Ajustes')
    pg.fill('#cName', 'Sorte'); pg.fill('#cFaces', 'Sim,Não,Talvez'); pg.click('#cAdd')
    pg.fill('#cName', 'Trinta'); pg.fill('#cFaces', '30'); pg.click('#cAdd')
    pg.select_option('#theme', 'obsidiana'); pg.uncheck('#anim')
    pg.screenshot(path=shots / '5-ajustes.png')
    pg.click('nav >> text=Mesa'); pg.click('#dicebar >> text="Sorte"'); pg.click('#dicebar >> text="Trinta"'); pg.click('#roll'); wait(); clean()
    assert 'Sorte:' in pg.inner_text('#detail') and 'sem modelo 3D' in pg.inner_text('#detail')
    pg.screenshot(path=shots / '6-personalizado.png')

    pg.click('nav >> text=Calcular'); pg.fill('#expr', '4d6kh3'); pg.click('#calcOdds')
    assert '12.24' in pg.inner_text('#calcOut')
    pg.screenshot(path=shots / '7-calc.png')
    pg.fill('#expr', '2d6+3'); pg.click('#calcRoll'); wait(); assert 5 <= int(pg.inner_text('#total')) <= 15

    pg.click('nav >> text=Testes'); pg.click('#testRun')
    pg.wait_for_function("!document.querySelector('#testRun').disabled", timeout=90000)
    assert 'Qui-quadrado' in pg.inner_text('#testOut')
    pg.screenshot(path=shots / '8-teste.png')
    pg.click('#testAll'); pg.wait_for_function("!document.querySelector('#testRun').disabled", timeout=180000)
    assert 'Concluído' in pg.inner_text('#testOut')
    pg.click('#test3d'); pg.wait_for_function("!document.querySelector('#testRun').disabled", timeout=90000)
    assert '120 de 120' in pg.inner_text('#testOut'), pg.inner_text('#testOut')

    pg.reload(); pg.click('nav >> text=Histórico')
    assert pg.locator('#histList li').count() == 12, 'histórico não persistiu'
    pg.screenshot(path=shots / '9-historico.png')
    pg.click('nav >> text=Mesa'); assert pg.locator('#dicebar >> text="Sorte"').count() == 1
    pg.click('#clear')
    for _ in range(30): pg.click('#dicebar >> text="d6"')
    pg.click('nav >> text=Ajustes'); pg.check('#anim'); pg.click('nav >> text=Mesa'); pg.click('#roll'); wait(); clean()
    pg.screenshot(path=shots / '10-trinta.png')
    assert not errors, errors
    b.close()
print('INTERFACE: tudo aprovado')
