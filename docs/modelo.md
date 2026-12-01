# Modelo de detección

La app usa `app/src/main/assets/modelo/FireDetectorV3.onnx` con el módulo DNN de OpenCV (`deteccion/DetectorYolo.kt`). Las clases, en orden, están en `assets/modelo/etiquetas.txt` y en el enum `ClaseDeteccion`.

## FireDetectorV3 (actual)

| | |
|---|---|
| Arquitectura | YOLOv8s (11,1 millones de parámetros), preentrenado en COCO |
| Clases (9) | `Detector de humo`, `Emergency Lights`, `Extintor`, `Letrero Salida`, `Letrero de equipamiento`, `Manguera de Incendio`, `Obstaculo`, `Puerta Salida`, `Pulsador De Emerencia` (orden alfabético de Roboflow) |
| Datos | 796 imágenes de la versión `v3-9clases-revisado` del proyecto de Roboflow (privado): las 520 de Victor, devueltas a 9:16, más 342 fotos y fotogramas nuevos del campus. Pre-etiquetadas con FireDetectorV1 y YOLO-World (`armar_completo.py`) y **revisadas a mano** |
| Etiquetas | 265 pulsadores, 220 BIE, 140 letreros de equipamiento, 118 detectores de humo, 113 luces, 75 obstáculos, 43 letreros de salida, 43 puertas de salida, 42 extintores |
| Partición (`preparar_v3.py`) | **Prueba:** dos lugares completos que el modelo no ve («Piso Ing» y «Planta baja», 48 imágenes, las 9 clases). **Validación:** «Biblioteca» completa más el último 15 % de cada video o lugar (120). **Entrenamiento:** el resto (628) |
| Entrenamiento | imgsz 512, lote 8, sin AMP; se detuvo solo en la época 69 de 100 (27 minutos en una GTX 1650) |
| Exportación | `yolo export format=onnx imgsz=512 opset=12 simplify=True dynamic=False` (42,6 MB), entrada con barras |

**Prueba en lugares nunca vistos** (48 imágenes, 69 objetos), mAP50 general 0,73:

| Clase | Recall | mAP50 |
|---|---|---|
| Detector de humo | 3/3 | 1,00 |
| Extintor | 4/6 | 0,95 |
| Pulsador | 0,85 | 0,81 |
| Luz de emergencia | 0,58 | 0,75 |
| Puerta de salida | 2/3 | 0,69 |
| Gabinete BIE | 0,58 | 0,63 |
| Obstáculo | 0,71 | 0,61 |
| Letrero de salida | 3/17 | 0,28 |

En validación (escenas parecidas a las de entrenamiento) el mAP50 es 0,95: la diferencia muestra que el modelo generaliza solo a medias a escenas nuevas. El punto más débil es el **letrero de salida**: tiene pocos ejemplos variados, casi todos de los mismos videos. Faltan fotos de letreros en otros lugares.

**Contra V2 en esa misma prueba**, en las tres clases que tienen en común (luces, BIE, pulsadores), con OpenCV como en la app: V2 encontró 4 de 29 (precisión 0,36); V3, 19 de 29 (precisión 0,76). La diferencia viene de los datos: V2 solo vio 7 videos de un piso; V3, fotos de varios lugares del campus.

## FireDetectorV2 (anterior)

| | |
|---|---|
| Arquitectura | YOLOv8s (11,1 millones de parámetros), preentrenado en COCO |
| Clases | `Emergency Lights`, `Manguera de Incendio`, `Pulsador De Emerencia` (las mismas de V1) |
| Datos | Las 520 imágenes etiquetadas de Victor (Roboflow SetEmergencias v1), fotogramas de 7 videos del piso de Ingeniería |
| Preparación | Imágenes devueltas a su proporción real 9:16 (Roboflow las había estirado a 512x512). Entrada del modelo de 512x512 **con barras** (`ENTRADA_CON_BARRAS = true`) |
| Partición | Por bloques de tiempo dentro de cada video: 75 % entrenamiento, 12,5 % validación, 12,5 % prueba. No se separó por video entero porque cada video tiene casi una sola clase (todas las luces son de un mismo video) |
| Entrenamiento | 100 épocas, imgsz 512, lote 8, sin AMP (en la GTX 1650 la precisión mixta da NaN), 28 minutos en una GTX 1650 |
| Exportación | `yolo export format=onnx imgsz=512 opset=12 simplify=True dynamic=False` (42,6 MB) |

**Validación (65 imágenes):** precisión 0,99, recall 0,94, mAP50 0,94. Por clase, mAP50: luces 1,00, mangueras 1,00, pulsadores 0,81.

**Comparación con V1 en la partición de prueba** (63 imágenes, 49 equipos), con OpenCV como en la app (`entrenamiento/comparar_modelos.py`):

| | Recall | Precisión | Tiempo por foto (CPU de PC) | Tamaño |
|---|---|---|---|---|
| FireDetectorV1 (YOLOv8m, estirado) | 0,96 | 0,98 | 181 ms | 103 MB |
| FireDetectorV2 (YOLOv8s, con barras) | 0,92 | 1,00 | 82 ms | 43 MB |

V1 probablemente vio esas imágenes al entrenar (Victor separó al azar dentro de los mismos videos), así que la comparación favorece a V1. En 370 fotos del campus sin etiquetar, los dos detectan una cantidad parecida y se equivocan en los mismos casos: llaman pulsador o BIE al gabinete del extintor y a su letrero, porque no existe la clase `Extintor`.

**Limitaciones conocidas:**

- Solo 3 clases: no hay extintor, salida ni obstáculo.
- Los datos son de un solo piso y 7 videos; la validación honesta (lugares que el modelo no vio) queda pendiente hasta etiquetar las fotos nuevas.

## Cómo se reentrena

Los scripts están en `entrenamiento/`. Necesitan Ultralytics (solo en la PC de entrenamiento, nunca en la app):

1. `preparar_v3.py <export_roboflow> <salida>`: arma la partición por lugares y convierte los polígonos en rectángulos. (`preparar_v2base.py` era el equivalente para el export original de Victor.)
2. `yolo detect train model=yolov8s.pt data=<salida>/data.yaml imgsz=512 epochs=100 batch=8 amp=False`
3. `yolo export model=<best.pt> format=onnx imgsz=512 opset=12 simplify=True dynamic=False`
4. `comparar_modelos.py <salida> <modelo_viejo.onnx> <modelo_nuevo.onnx>`: compara con el modelo anterior.
5. Copiar el `.onnx` a `assets/modelo/` **con un nombre nuevo** (`copiarAsset` no sobrescribe) y actualizar `RUTA_MODELO`, `etiquetas.txt` y `ClaseDeteccion`.

`armar_completo.py` armó el dataset pre-etiquetado con YOLO-World (clases nuevas `Extintor`, `Letrero Salida`, `Puerta Salida`, `Obstaculo`) que se revisó en Roboflow para FireDetectorV3. `Letrero de equipamiento` y `Detector de humo` se agregaron a mano durante la revisión (YOLO-World no reconoce detectores de humo).
