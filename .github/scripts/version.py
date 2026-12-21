"""Escribe version.json, lo que la app consulta para saber si hay una versión nueva.

Uso: version.py espectro.apk [código]   (el código solo se da en las pruebas)
"""
import hashlib
import json
import re
import sys

gradle = open("app/build.gradle.kts", encoding="utf-8").read()
apk = open(sys.argv[1], "rb").read()
print(json.dumps({
    "codigo": int(sys.argv[2] if len(sys.argv) > 2 else re.search(r"versionCode = .*\?: (\d+)", gradle)[1]),
    "nombre": re.search(r'versionName = "([^"]+)"', gradle)[1],
    "tamano": len(apk),
    "sha256": hashlib.sha256(apk).hexdigest(),
    "notas": open("novedades.txt", encoding="utf-8").read().strip(),
}, ensure_ascii=False))
