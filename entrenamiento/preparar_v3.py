"""Prepara el export de Roboflow (v3, 9 clases) para entrenar FireDetectorV3.

- Prueba: lugares completos que el modelo no ve al entrenar ("Piso Ing" y "Planta baja"); juntos tienen las 9 clases.
- Validación: el último 15 % (por orden de nombre = orden temporal en los videos) de cada uno de los demás grupos.
- Los polígonos (líneas con más de 5 valores) se convierten en el rectángulo que los encierra.
Uso: python preparar_v3.py <export_roboflow> <salida>
"""
import collections, pathlib, re, shutil, sys

origen, salida = pathlib.Path(sys.argv[1]).resolve(), pathlib.Path(sys.argv[2]).resolve()
GRUPOS_PRUEBA = {"lugar:piso_ing", "lugar:planta_baja"}
# Biblioteca entera a validación: los tramos finales de los videos no tienen extintores.
GRUPOS_VALIDACION = {"lugar:bibliotetca"}
COPIA = {"wa0215": "115315", "wa0220": "112804", "wa0224": "113029", "wa0225": "112719", "wa0227": "114329",
         "wa0228": "112633", "wa0231": "112856"}

def grupo(nombre):
    base = re.sub(r"_jpg\.rf\..*", "", nombre).lower()
    m = re.search(r"vid[-_]20261126[-_](wa\d{4}|\d{6})", base)
    if m:
        return ("victor:" if base.startswith("victor_") else "video:") + COPIA.get(m.group(1), m.group(1))
    return "lugar:" + re.sub(r"_img.*", "", base)

def a_rectangulo(linea):
    v = linea.split()
    if len(v) == 5:
        return linea.strip()
    xs, ys = [float(x) for x in v[1::2]], [float(y) for y in v[2::2]]
    x1, x2, y1, y2 = min(xs), max(xs), min(ys), max(ys)
    return f"{v[0]} {(x1 + x2) / 2:.6f} {(y1 + y2) / 2:.6f} {x2 - x1:.6f} {y2 - y1:.6f}"

por_grupo = collections.defaultdict(list)
for img in origen.glob("*/images/*.jpg"):
    por_grupo[grupo(img.stem)].append(img)

for parte in ("train", "val", "test"):
    (salida / "images" / parte).mkdir(parents=True, exist_ok=True)
    (salida / "labels" / parte).mkdir(parents=True, exist_ok=True)

conteo, convertidos = collections.Counter(), 0
for g, imgs in por_grupo.items():
    imgs.sort(key=lambda p: p.name)
    n = len(imgs)
    for i, img in enumerate(imgs):
        parte = "test" if g in GRUPOS_PRUEBA else ("val" if g in GRUPOS_VALIDACION or i >= round(0.85 * n) else "train")
        shutil.copy(img, salida / "images" / parte / img.name)
        lineas = [l for l in (img.parent.parent / "labels" / (img.stem + ".txt")).read_text().splitlines() if l.strip()]
        convertidos += sum(len(l.split()) != 5 for l in lineas)
        (salida / "labels" / parte / (img.stem + ".txt")).write_text("\n".join(a_rectangulo(l) for l in lineas) + ("\n" if lineas else ""))
        conteo[parte] += 1

nombres = re.search(r"names: \[(.*)\]", (origen / "data.yaml").read_text()).group(1)
nombres = [n.strip().strip("'\"") for n in nombres.split(",")]
(salida / "data.yaml").write_text(f"path: {salida}\ntrain: images/train\nval: images/val\ntest: images/test\nnames:\n"
                                  + "".join(f"  {i}: {n}\n" for i, n in enumerate(nombres)))
print(dict(conteo), "| polígonos convertidos:", convertidos)
