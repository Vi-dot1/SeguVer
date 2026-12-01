"""Une el dataset de Victor y el nuestro en uno solo de 7 clases y pre-etiqueta las clases nuevas con YOLO-World.

- Victor (SetEmergencias v1): se devuelve a 9:16 (estaba estirado a 512x512); sus etiquetas 0-2 están verificadas.
- Nuestro (dataset-seguver-etiquetar): etiquetas 0-2 son pre-etiquetas de FireDetectorV1, sin revisar.
- Clases 3-6: pre-etiquetas de YOLO-World (detección por texto), sin revisar. Frases elegidas con probar_frases.py.
Uso: python armar_completo.py <export_victor> <carpeta_nuestra> <salida>
"""
import pathlib, re, shutil, sys, collections
import cv2
import torch
from ultralytics import YOLOWorld

torch.set_num_threads(4)  # para no quitarle toda la CPU al entrenamiento que corre en paralelo

victor, nuestra, salida = (pathlib.Path(p) for p in sys.argv[1:4])
NOMBRES = ["Emergency Lights", "Manguera de Incendio", "Pulsador De Emerencia",
           "Extintor", "Letrero Salida", "Puerta Salida", "Obstaculo"]
# frase -> (clase, confianza mínima)
FRASES = {
    "fire extinguisher cabinet": (3, 0.25),
    "green exit sign": (4, 0.20), "emergency exit sign": (4, 0.20),
    "black metal door": (5, 0.30),
    "trash can": (6, 0.30), "chair": (6, 0.30), "bench": (6, 0.30), "potted plant": (6, 0.30),
    "backpack": (6, 0.30), "water cooler": (6, 0.30),
}
frases = list(FRASES)
modelo = YOLOWorld("yolov8s-worldv2.pt")
modelo.set_classes(frases)

def iou(a, b):
    ix = max(0, min(a[2], b[2]) - max(a[0], b[0])); iy = max(0, min(a[3], b[3]) - max(a[1], b[1]))
    i = ix * iy; u = (a[2] - a[0]) * (a[3] - a[1]) + (b[2] - b[0]) * (b[3] - b[1]) - i
    return i / u if u > 0 else 0

def leer(lineas):
    """Etiquetas YOLO -> lista de (clase, x1, y1, x2, y2) normalizadas."""
    out = []
    for l in lineas:
        if l.strip():
            c, cx, cy, w, h = l.split(); c, cx, cy, w, h = int(c), float(cx), float(cy), float(w), float(h)
            out.append((c, cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2))
    return out

def corregir_extintores(img, existentes, cand):
    """FireDetectorV1 etiqueta los gabinetes de extintor como pulsador o BIE. Solo en pre-etiquetas sin verificar:
    si YOLO-World ve un gabinete de extintor (conf >= 0.4), alto (>= 1.4 en píxeles) y encima, se reemplaza."""
    h, w = img.shape[:2]
    corregidas = []
    for e in existentes:
        c, x1, y1, x2, y2 = e
        alto_px = (y2 - y1) * h / max((x2 - x1) * w, 1e-6)
        es_extintor = c in (1, 2) and alto_px >= 1.4 and any(
            k == 3 and p >= 0.4 and iou(caja, e[1:]) > 0.5 for p, k, *caja in cand)
        corregidas.append((3, x1, y1, x2, y2) if es_extintor else e)
    return corregidas

def candidatos(img):
    h, w = img.shape[:2]
    r = modelo.predict(img, conf=0.15, imgsz=640, device="cpu", verbose=False)[0]
    cand = []
    for (x1, y1, x2, y2), c, p in zip(r.boxes.xyxy.tolist(), r.boxes.cls.tolist(), r.boxes.conf.tolist()):
        clase, minimo = FRASES[frases[int(c)]]
        if p >= minimo:
            cand.append((p, clase, x1 / w, y1 / h, x2 / w, y2 / h))
    return cand

def nuevas(cand, existentes):
    elegidas = []
    for p, clase, *caja in sorted(cand, reverse=True):
        # Si ya hay un equipo etiquetado ahí (o un BIE), no se agrega encima: gana la etiqueta existente.
        if any(iou(caja, e[1:]) > 0.5 for e in existentes):
            continue
        # Obstáculo encima de una clase nueva elegida (p. ej. el gabinete del extintor): se descarta.
        if clase == 6 and any(iou(caja, e[1:]) > 0.5 for e in elegidas if e[0] != 6):
            continue
        # Duplicado de la misma clase (dos frases sobre el mismo objeto): queda la de mayor confianza.
        if any(e[0] == clase and iou(caja, e[1:]) > 0.6 for e in elegidas):
            continue
        elegidas.append((clase, *caja))
    return elegidas

def escribir(nombre, img, etiquetas):
    cv2.imwrite(str(salida / "images" / f"{nombre}.jpg"), img, [cv2.IMWRITE_JPEG_QUALITY, 95])
    lineas = [f"{c} {(x1 + x2) / 2:.6f} {(y1 + y2) / 2:.6f} {x2 - x1:.6f} {y2 - y1:.6f}" for c, x1, y1, x2, y2 in etiquetas]
    (salida / "labels" / f"{nombre}.txt").write_text("\n".join(lineas) + ("\n" if lineas else ""))
    for c, *_ in etiquetas:
        conteo[NOMBRES[c]] += 1

(salida / "images").mkdir(parents=True); (salida / "labels").mkdir()
conteo = collections.Counter(); origenes = collections.Counter()

for img_p in sorted(victor.glob("*/images/*.jpg")):
    img = cv2.resize(cv2.imread(str(img_p)), (368, 656), interpolation=cv2.INTER_CUBIC)  # vuelve a 9:16
    existentes = leer((img_p.parent.parent / "labels" / (img_p.stem + ".txt")).read_text().splitlines())
    nombre = "victor_" + re.sub(r"_jpg\.rf\.[0-9a-f]+$", "", img_p.stem)
    escribir(nombre, img, existentes + nuevas(candidatos(img), existentes)); origenes["victor"] += 1

for img_p in sorted((nuestra / "images").glob("*.jpg")):
    img = cv2.imread(str(img_p))
    existentes = leer((nuestra / "labels" / (img_p.stem + ".txt")).read_text().splitlines())
    cand = candidatos(img)
    existentes = corregir_extintores(img, existentes, cand)
    escribir(img_p.stem, img, existentes + nuevas(cand, existentes)); origenes["nuestras"] += 1

(salida / "classes.txt").write_text("\n".join(NOMBRES) + "\n")
(salida / "data.yaml").write_text(f"nc: {len(NOMBRES)}\nnames:\n" + "".join(f"  {i}: {n}\n" for i, n in enumerate(NOMBRES)))
print("imágenes:", dict(origenes), "total", sum(origenes.values()))
print("etiquetas:", dict(conteo))
