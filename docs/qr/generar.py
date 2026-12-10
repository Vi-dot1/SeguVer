"""Genera los QR de los puntos de control a partir de la semilla del catálogo.

- Formato del QR (el que lee PuntoControl.idDeQr): «id : nombre», una línea en blanco y una línea
  «CATEGORIA cantidad» por equipo.
- Salen claros sobre negro, como los que se imprimen en el campus: sin invertir, los lectores de OpenCV
  no los encuentran.
- Sin argumentos: lee app/src/main/assets/seed/puntos_control.json y escribe docs/qr/<id>-<codigo>.png.
  Necesita qrencode y Pillow (pip install pillow).

Uso: python docs/qr/generar.py
"""
import json, pathlib, shutil, subprocess, tempfile
from PIL import Image, ImageOps

RAIZ = pathlib.Path(__file__).resolve().parents[2]
SEMILLA = RAIZ / "app/src/main/assets/seed/puntos_control.json"
SALIDA = RAIZ / "docs/qr"

if shutil.which("qrencode") is None:
    raise SystemExit("Falta qrencode: pacman -S qrencode (Arch) o apt install qrencode (Debian)")

SALIDA.mkdir(exist_ok=True)
puntos = json.loads(SEMILLA.read_text(encoding="utf-8"))

with tempfile.TemporaryDirectory() as temporal:
    texto_txt = pathlib.Path(temporal) / "qr.txt"
    texto_png = pathlib.Path(temporal) / "qr.png"
    for punto in puntos:
        lineas = [f"{punto['id']} : {punto['nombre']}", ""]
        lineas += [f"{item['categoria']} {item['cantidad']}" for item in punto["items"]]
        texto_txt.write_text("\n".join(lineas), encoding="utf-8")

        # -l H: la etiqueta se raya con el uso; -s 10: 10 px por módulo; -m 4: el margen que exige la norma.
        subprocess.run(
            ["qrencode", "-l", "H", "-s", "10", "-m", "4", "-o", str(texto_png), "-r", str(texto_txt)],
            check=True,
        )
        ruta = SALIDA / f"{punto['id']:02d}-{punto['codigo']}.png"
        # RGBA primero: qrencode guarda una paleta con transparencia y Pillow avisa si se pasa directo a L.
        ImageOps.invert(Image.open(texto_png).convert("RGBA").convert("L")).save(ruta)
        print(ruta.relative_to(RAIZ))
