# Modelo de detección

La app usa `app/src/main/assets/modelo/FireDetectorV2.onnx` con el módulo DNN de OpenCV (`deteccion/DetectorYolo.kt`). Las clases, en orden, están en `assets/modelo/etiquetas.txt` y en el enum `ClaseDeteccion`.

## FireDetectorV2 (actual)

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

1. `preparar_v2base.py <export_roboflow> <salida>`: devuelve las imágenes a 9:16 y arma la partición.
2. `yolo detect train model=yolov8s.pt data=<salida>/data.yaml imgsz=512 epochs=100 batch=8 amp=False`
3. `yolo export model=<best.pt> format=onnx imgsz=512 opset=12 simplify=True dynamic=False`
4. `comparar_modelos.py <salida> <modelo_viejo.onnx> <modelo_nuevo.onnx>`: compara con el modelo anterior.
5. Copiar el `.onnx` a `assets/modelo/` **con un nombre nuevo** (`copiarAsset` no sobrescribe) y actualizar `RUTA_MODELO`, `etiquetas.txt` y `ClaseDeteccion`.

`armar_completo.py` arma el dataset de 7 clases (con `Extintor`, `Letrero Salida`, `Puerta Salida`, `Obstaculo`) pre-etiquetado con YOLO-World, para revisarlo en Roboflow antes de entrenar FireDetectorV3.
