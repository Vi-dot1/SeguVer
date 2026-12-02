"""Compara FireDetectorV1 (estirado) y V2 (con barras) en la partición de prueba, con OpenCV DNN como la app."""
import collections, pathlib, sys, time
import cv2
import numpy as np

prueba = pathlib.Path(sys.argv[1]); v1 = cv2.dnn.readNetFromONNX(sys.argv[2]); v2 = cv2.dnn.readNetFromONNX(sys.argv[3])
L, CONF, NMS, IOU_OK = 512, 0.5, 0.45, 0.5
N = ["Luz", "BIE", "Pulsador"]

def inferir(red, lienzo):
    red.setInput(cv2.dnn.blobFromImage(lienzo, 1 / 255, (L, L), (0, 0, 0), False, False))
    s = red.forward()[0]
    cls = s[4:].argmax(0); conf = s[4:].max(0); idx = np.where(conf >= CONF)[0]
    cajas = [[float(s[0, i] - s[2, i] / 2), float(s[1, i] - s[3, i] / 2), float(s[2, i]), float(s[3, i])] for i in idx]
    keep = cv2.dnn.NMSBoxesBatched(cajas, conf[idx].tolist(), cls[idx].tolist(), CONF, NMS) if len(idx) else []
    return [(int(cls[idx[j]]), *cajas[j]) for j in np.array(keep).reshape(-1)]

def estirado(red, rgb):
    h, w = rgb.shape[:2]
    return [(c, x * w / L, y * h / L, (x + bw) * w / L, (y + bh) * h / L) for c, x, y, bw, bh in inferir(red, cv2.resize(rgb, (L, L)))]

def con_barras(red, rgb):
    h, w = rgb.shape[:2]; k = L / max(h, w); aw, ah = round(w * k), round(h * k); dx, dy = (L - aw) // 2, (L - ah) // 2
    lz = np.full((L, L, 3), 114, np.uint8); lz[dy:dy + ah, dx:dx + aw] = cv2.resize(rgb, (aw, ah))
    return [(c, (x - dx) / k, (y - dy) / k, (x + bw - dx) / k, (y + bh - dy) / k) for c, x, y, bw, bh in inferir(red, lz)]

def iou(a, b):
    ix = max(0, min(a[2], b[2]) - max(a[0], b[0])); iy = max(0, min(a[3], b[3]) - max(a[1], b[1]))
    i = ix * iy; u = (a[2] - a[0]) * (a[3] - a[1]) + (b[2] - b[0]) * (b[3] - b[1]) - i
    return i / u if u > 0 else 0

res = {m: collections.Counter() for m in ("V1 estirado", "V2 con barras")}
tiempos = collections.defaultdict(list)
for img_p in sorted((prueba / "images" / "test").glob("*.jpg")):
    rgb = cv2.cvtColor(cv2.imread(str(img_p)), cv2.COLOR_BGR2RGB); h, w = rgb.shape[:2]
    reales = []
    for l in (prueba / "labels" / "test" / (img_p.stem + ".txt")).read_text().splitlines():
        if l.strip():
            c, cx, cy, bw, bh = l.split(); c = int(c); cx, cy, bw, bh = float(cx) * w, float(cy) * h, float(bw) * w, float(bh) * h
            reales.append((c, cx - bw / 2, cy - bh / 2, cx + bw / 2, cy + bh / 2))
    for nombre, fn, red in (("V1 estirado", estirado, v1), ("V2 con barras", con_barras, v2)):
        t0 = time.perf_counter(); pred = fn(red, rgb); tiempos[nombre].append(time.perf_counter() - t0)
        usados = set()
        for r in reales:
            res[nombre][(N[r[0]], "reales")] += 1
            for j, p in enumerate(pred):
                if j not in usados and p[0] == r[0] and iou(p[1:], r[1:]) >= IOU_OK:
                    usados.add(j); res[nombre][(N[r[0]], "ok")] += 1; break
        res[nombre]["predichas"] += len(pred); res[nombre]["aciertos"] += len(usados)

for nombre, c in res.items():
    reales = sum(c[(n, "reales")] for n in N)
    por_clase = "  ".join(f"{n} {c[(n, 'ok')]}/{c[(n, 'reales')]}" for n in N)
    print(f"{nombre:14s} recall {c['aciertos']}/{reales} = {c['aciertos'] / reales:.2f}  "
          f"precisión {c['aciertos']}/{c['predichas']} = {c['aciertos'] / max(c['predichas'], 1):.2f}  | {por_clase}  "
          f"| {1000 * np.median(tiempos[nombre]):.0f} ms/foto (CPU)")
