"""Muestra en GitHub qué prueba del emulador falló y por qué."""
import glob
import xml.etree.ElementTree as ET

for f in glob.glob("app/build/outputs/androidTest-results/**/*.xml", recursive=True):
    for caso in ET.parse(f).iter("testcase"):
        for falla in caso.findall("failure"):
            texto = (falla.text or "")[:2500].replace("%", "%25").replace("\n", "%0A")
            print(f"::error title={caso.get('name')}::{texto}")
