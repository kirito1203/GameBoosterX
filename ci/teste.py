"""Instala o APK no emulador, toca nos botões e confere o que aparece na tela."""
import base64, re, subprocess, sys, time
import xml.etree.ElementTree as E

def adb(*a):
    return subprocess.run(["adb", *a], check=True, capture_output=True).stdout

def nodes():
    adb("shell", "uiautomator", "dump", "/sdcard/u.xml")
    root = E.fromstring(adb("exec-out", "cat", "/sdcard/u.xml"))
    return [((n.get("text") or n.get("content-desc") or ""), n.get("bounds")) for n in root.iter("node")]

def texts():
    return " | ".join(t for t, _ in nodes() if t)

def tap(label):
    for t, b in nodes():
        if t.strip() == label:
            x1, y1, x2, y2 = map(int, re.findall(r"\d+", b))
            adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
            time.sleep(1)
            return
    sys.exit(f"FALHA botão não encontrado: {label} em: {texts()}")

def check(ok, what):
    print(("OK    " if ok else "FALHA ") + what, flush=True)
    if not ok:
        print(texts())
        print(*[l for l in adb("logcat", "-d").decode(errors="replace").splitlines() if "DadosJS" in l][-10:], sep="\n")
        shot("falha")
        sys.exit(1)

def until(cond, secs=40):
    """A animação é lenta no emulador: espera o resultado aparecer."""
    end = time.time() + secs
    while not cond(texts()):
        if time.time() > end:
            return False
        time.sleep(3)
    return True

def shot(name):
    png = adb("exec-out", "screencap", "-p")
    b = base64.b64encode(png).decode()
    print(f"--- INICIO {name}")
    for i in range(0, len(b), 200):
        print(b[i:i + 200])
    print(f"--- FIM {name}")

adb("install", "-r", "out/DadosDeRPG.apk")
adb("logcat", "-c")
adb("shell", "am", "start", "-W", "-n", "com.linkcreator.dadosderpg/.MainActivity")
time.sleep(12)
# A primeira leitura de um WebView pode vir incompleta: tenta por até 30 s.
for _ in range(10):
    seen = texts()
    if "DADOS DE RPG" in seen and "Link creator" in seen:
        break
    time.sleep(3)
check("DADOS DE RPG" in seen and "Link creator" in seen, "app abre com título e créditos")
shot("inicio")
tap("ROLAR")
check(until(lambda t: re.search(r"1d20: \d+", t)), "rola o d20")
tap("d6")
check(until(lambda t: re.search(r"1d6: [1-6]\b", t)), "rola o d6")
tap("Tirar crítico"); tap("ROLAR")
check(until(lambda t: "1d6: 6" in t and "CRÍTICO" in t), "botão de crítico tira o máximo")
shot("critico")
tap("Tirar falha"); tap("ROLAR")
check(until(lambda t: "1d6: 1" in t and "escolhida" in t), "botão de falha tira 1")
log = adb("logcat", "-d").decode(errors="replace")
errors = [l for l in log.splitlines() if "DadosJS" in l and "ERROR" in l]
check(not errors, "sem erros de JavaScript " + " ".join(errors))
check("FATAL EXCEPTION" not in adb("logcat", "-d", "-b", "crash").decode(errors="replace"), "sem travamentos")
