"""Prepara el dataset de Victor (Roboflow SetEmergencias v1) para entrenar FireDetectorV2 base.

- Devuelve cada imagen a su proporción real 9:16 (Roboflow las estiró a 512x512). Las etiquetas YOLO
  están normalizadas (0..1), así que siguen valiendo sin cambios.
- Separa por bloques de tiempo dentro de cada video: 75 % entrenamiento, 12,5 % validación, 12,5 % prueba.
  No se separa por video entero porque cada video tiene casi una sola clase (todas las luces son de uno).
Uso: python preparar_v2base.py <carpeta_export_victor> <carpeta_salida>
"""
import pathlib, re, shutil, sys, collections
import cv2

origen, salida = pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2])
ANCHO, ALTO = 368, 656  # resolución real de los fotogramas (9:16)
NOMBRES = ["Emergency Lights", "Manguera de Incendio", "Pulsador De Emerencia"]
COPIA = {"VID-20261126-WA0215": "VID_20261126_115315", "VID-20261126-WA0220": "VID_20261126_112804",
         "VID-20261126-WA0224": "VID_20261126_113029", "VID-20261126-WA0225": "VID_20261126_112719",
         "VID-20261126-WA0227": "VID_20261126_114329", "VID-20261126-WA0228": "VID_20261126_112633",
         "VID-20261126-WA0231": "VID_20261126_112856"}

por_video = collections.defaultdict(list)
for img in origen.glob("*/images/*.jpg"):
    m = re.match(r"(VID[-_][\w-]+?)_(\d{4})_jpg\.rf\.", img.name)
    video, cuadro = COPIA.get(m.group(1), m.group(1)), int(m.group(2))
    por_video[video].append((cuadro, img))

for parte in ("train", "val", "test"):
    (salida / "images" / parte).mkdir(parents=True, exist_ok=True)
    (salida / "labels" / parte).mkdir(parents=True, exist_ok=True)

conteo = collections.Counter()
for video, cuadros in por_video.items():
    cuadros.sort()
    n = len(cuadros)
    for i, (_, img) in enumerate(cuadros):
        parte = "train" if i < 0.75 * n else ("val" if i < 0.875 * n else "test")
        destino = salida / "images" / parte / img.name
        cv2.imwrite(str(destino), cv2.resize(cv2.imread(str(img)), (ANCHO, ALTO), interpolation=cv2.INTER_CUBIC),
                    [cv2.IMWRITE_JPEG_QUALITY, 95])
        etiqueta = img.parent.parent / "labels" / (img.stem + ".txt")
        shutil.copy(etiqueta, salida / "labels" / parte / etiqueta.name)
        conteo[parte] += 1
        for l in etiqueta.read_text().splitlines():
            if l.strip():
                conteo[(parte, NOMBRES[int(l.split()[0])])] += 1

(salida / "data.yaml").write_text(
    f"path: {salida}\ntrain: images/train\nval: images/val\ntest: images/test\n"
    f"names:\n" + "".join(f"  {i}: {n}\n" for i, n in enumerate(NOMBRES)))
for parte in ("train", "val", "test"):
    print(parte, conteo[parte], "imágenes |", ", ".join(f"{n}={conteo[(parte, n)]}" for n in NOMBRES))
