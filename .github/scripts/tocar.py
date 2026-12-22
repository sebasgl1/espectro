"""Toca en el emulador el primer elemento cuyo texto cumpla la expresión, cuando deja de moverse. Uso: tocar.py EXPRESIÓN [segundos]"""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET


def adb(*a):
    return subprocess.run(["adb", "shell", *a], capture_output=True, text=True).stdout


busca, fin, vistos, antes = re.compile(sys.argv[1]), time.time() + int(sys.argv[2] if len(sys.argv) > 2 else 60), [], None
while time.time() < fin:
    adb("uiautomator", "dump", "/sdcard/v.xml")
    try:
        nodos = list(ET.fromstring(adb("cat", "/sdcard/v.xml")).iter("node"))
    except ET.ParseError:
        nodos = []
    vistos = [n.get("text") or n.get("content-desc") for n in nodos if n.get("text") or n.get("content-desc")]
    lugar = None
    for n in nodos:
        x0, y0, x1, y1 = map(int, re.findall(r"-?\d+", n.get("bounds")))
        if busca.fullmatch(n.get("text") or n.get("content-desc") or "") and x1 > x0 and y1 > y0:
            lugar = (x0, y0, x1, y1)
            if lugar != antes:
                break
            adb("input", "tap", str((x0 + x1) // 2), str((y0 + y1) // 2))
            print("Tocado:", n.get("text") or n.get("content-desc"))
            sys.exit()
    antes = lugar
    time.sleep(1)
print(f"::error title=tocar::No apareció {sys.argv[1]}. En pantalla: {' | '.join(vistos)[:1500]}")
sys.exit(1)
