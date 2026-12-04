"""Genera los QR de prueba de los puntos de la semilla, firmados igual que PuntoControl.aJson() en la app.

La app solo acepta QR con la firma correcta (HMAC-SHA256 con CLAVE_FIRMA de datos/PuntoControl.kt). Este script
calcula la misma firma, así que si cambia la clave o el texto firmado en la app hay que cambiarlo aquí también
(PuntoControlTest.laFirmaCoincideConLaDeLosQrDePrueba lo vigila).
Uso: python qr_prueba.py <puntos_control.json> <carpeta_salida>
Sale un PNG por punto (qr-<codigo>.png, con el código y el nombre debajo) y qr-seguver-prueba.pdf con 6 por página.
"""
import hashlib, hmac, json, pathlib, sys
import cv2
import numpy as np
from PIL import Image, ImageDraw, ImageFont

CLAVE_FIRMA = b"SeguVer-QR-2026-k7Qm2xLp9vRt"
BYTES_FIRMA = 8
UBICACION_POR_DEFECTO = "Campus"
LADO, MARGEN, PIE = 800, 4, 140


def firma(p):
    # Mismo texto que PuntoControl.contenidoFirmado(): codigo|nombre|ubicacion|CATEGORIA:cantidad:senal…
    partes = [p["codigo"], p["nombre"], p["ubicacion"]]
    partes += [f'{i["categoria"]}:{i["cantidad"]}:{str(i["senalizacion"]).lower()}' for i in p["items"]]
    return hmac.new(CLAVE_FIRMA, "|".join(partes).encode(), hashlib.sha256).digest()[:BYTES_FIRMA].hex()


def qr(texto):
    modulos = cv2.QRCodeEncoder.create().encode(texto)
    modulos = cv2.copyMakeBorder(modulos, MARGEN, MARGEN, MARGEN, MARGEN, cv2.BORDER_CONSTANT, value=255)
    return cv2.resize(modulos, (LADO, LADO), interpolation=cv2.INTER_NEAREST)


def fuente(tamano, negrita=False):
    nombre = "DejaVuSans-Bold.ttf" if negrita else "DejaVuSans.ttf"
    try:
        return ImageFont.truetype(nombre, tamano)
    except OSError:
        return ImageFont.load_default()


def hoja(imagen_qr, p):
    # Como reporte/HojaQr.kt: el QR y debajo el código y "nombre · ubicación".
    h = Image.new("L", (LADO, LADO + PIE), 255)
    h.paste(Image.fromarray(imagen_qr), (0, 0))
    d = ImageDraw.Draw(h)
    d.text((LADO / 2, LADO + 40), p["codigo"], fill=0, font=fuente(52, True), anchor="mm")
    d.text((LADO / 2, LADO + 100), f'{p["nombre"]} · {p["ubicacion"]}', fill=80, font=fuente(34), anchor="mm")
    return h


def main():
    semilla, salida = pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2])
    salida.mkdir(parents=True, exist_ok=True)
    lector = cv2.QRCodeDetectorAruco()
    hojas = []
    for p in json.loads(semilla.read_text(encoding="utf-8")):
        p = {
            "codigo": p["codigo"].strip(), "nombre": p["nombre"].strip(),
            "ubicacion": (p.get("ubicacion") or "").strip() or UBICACION_POR_DEFECTO,
            "items": [{"categoria": i["categoria"], "cantidad": i["cantidad"], "senalizacion": bool(i.get("senalizacion", False))}
                      for i in p["items"]],
        }
        p["firma"] = firma(p)
        texto = json.dumps(p, ensure_ascii=False, separators=(",", ":"))
        imagen = qr(texto)
        leido, _, _ = lector.detectAndDecode(cv2.cvtColor(imagen, cv2.COLOR_GRAY2BGR))
        assert leido == texto, f'{p["codigo"]}: el QR generado no se lee igual'
        h = hoja(imagen, p)
        h.save(salida / f'qr-{p["codigo"]}.png')
        hojas.append(h)
        print(p["codigo"], p["firma"])
    # Hoja A4 a 150 ppp (1240x1754) con 2 columnas y 3 filas.
    paginas = []
    for i in range(0, len(hojas), 6):
        pagina = Image.new("L", (1240, 1754), 255)
        for j, h in enumerate(hojas[i:i + 6]):
            chica = h.resize((520, int(520 * h.height / h.width)))
            pagina.paste(chica, (60 + (j % 2) * 600, 50 + (j // 2) * 570))
        paginas.append(pagina)
    paginas[0].save(salida / "qr-seguver-prueba.pdf", save_all=True, append_images=paginas[1:], resolution=150)


if __name__ == "__main__":
    main()
