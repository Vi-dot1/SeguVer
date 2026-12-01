# Matriz de umbrales

Cada valor de `app/src/main/java/com/example/seguver/procesamiento/Umbrales.kt` con su justificación. Un cambio en `Umbrales.kt` actualiza esta tabla en el mismo commit (`AGENTS.md` §7).

**Provisional** = valor de partida sin medir todavía; hay que reemplazarlo con capturas reales y anotar aquí cómo se obtuvo.

## Detección (YOLOv8)

| Constante | Valor | Justificación | Capturas de prueba |
|---|---|---|---|
| `CONFIANZA_MIN` | 0.5 | Con 50 % de seguridad mínima se detectan equipos en ángulos menos ideales; es el estándar habitual. | — |
| `NMS_IOU` | 0.45 | Dos recuadros de la misma clase con IoU mayor son el mismo objeto. Valor por defecto de Ultralytics. El NMS es por clase, para que un obstáculo no suprima al equipo que tapa. | — |
| `TAMANO_ENTRADA` | 512 | Debe ser igual al `imgsz` del entrenamiento (dataset de 512×512). Con 448×256 el modelo fallaba (ver bitácora). | — |

## Obstrucción por proporción

`Prop = ancho / alto` del recuadro. `TL = (Prop_esperado − Prop_obtenido) / Prop_esperado` se guarda en `deteccion_modelo.desviacion_tl`; su signo dice qué lado se tapó (positivo: falta ancho; negativo: falta alto). La decisión usa `visibilidad = min(Pobt, Pesp) / max(Pobt, Pesp)`, que queda entre 0 y 1 en ambas direcciones.

| Constante | Valor | Justificación | Capturas de prueba |
|---|---|---|---|
| `VISIBILIDAD_MIN` | 0.65 | Tolerancia geométrica: por debajo de 65 % visible el equipo se considera obstruido. | — |
| `PROP_ESPERADA_BIE` | 1.23 | **Provisional**. Proporción del recuadro que da el modelo sobre 1 foto frontal del gabinete (162 × 132 px). Medir como promedio en 10 o más fotos frontales. Ojo: una foto de lado dio 0.78 (visibilidad 0.64, justo bajo el umbral), así que el ángulo puede dar falsos "obstruido". | Foto del gabinete de frente (informe, anexo) |
| `PROP_ESPERADA_EXTINTOR` | 0.48 | Mediana de `ancho/alto` (en píxeles) de los 42 gabinetes de extintor etiquetados a mano en el dataset v3; la mitad central está entre 0.44 y 0.53 (mínimo 0.15, máximo 0.71, por fotos de lado o tapadas). | Etiquetas de `Extintor` del dataset `v3-9clases-revisado` |

## Obstrucción por intersección de áreas

`fraccionCubierta = intersección / área del equipo`: qué parte del equipo tapa un obstáculo detectado. Se prefiere al IoU (`intersección / unión`) porque el IoU mide cuánto se parecen dos recuadros: una caja grande que tapa entero un extintor chico da un IoU bajo (test `cajaGrandeTapaTodoAunqueIouSeaBajo`).

| Constante | Valor | Justificación | Capturas de prueba |
|---|---|---|---|
| `FRACCION_CUBIERTA_MAX` | 0.25 | **Provisional**. Elegir con capturas del campus de equipos libres y tapados. | — |

## Señalización superior

`Senalizacion.estaEncima`: la señal cuenta si su centro está por arriba del borde superior del equipo, a no más de `SENAL_DISTANCIA_MAX` alturas del equipo, y con su centro corrido no más de `SENAL_DESVIO_MAX` anchos del equipo. El extintor usa `SENAL_EQUIPO`; la puerta de salida, `LETRERO_SALIDA`.

| Constante | Valor | Justificación | Capturas de prueba |
|---|---|---|---|
| `SENAL_DISTANCIA_MAX` | 1.0 | **Provisional**. Los letreros del campus suelen estar justo encima del gabinete; una altura de margen cubre fotos en ángulo. Ajustar con fotos de equipos señalizados y sin señal. | — |
| `SENAL_DESVIO_MAX` | 0.5 | **Provisional**. Medio ancho del equipo: el letrero debe quedar sobre el equipo, no sobre el de al lado. | — |

## Luz piloto (HSV)

En OpenCV, H va de 0 a 179 y S, V de 0 a 255.

| Constante | Valor | Justificación | Capturas de prueba |
|---|---|---|---|
| `PILOTO_HSV_MIN` / `PILOTO_HSV_MAX` | (40, 80, 150) – (85, 255, 255) | **Provisional**, rango de un piloto verde. Ajustar con fotos del piloto encendido y apagado. | — |
| `PILOTO_FRACCION_MIN` | 0.05 | **Provisional**. Elegir entre la `fraccionEnRango` del grupo apagado y la del encendido (10–20 fotos de cada uno). | — |

## Detección de pasos (PDR)

Valores del documento del proyecto; se mueven a `Umbrales.kt` cuando se implemente el PDR.

| Parámetro | Valor | Justificación |
|---|---|---|
| Distancia de paso | 0.72 m | Generalización del paso de una persona (normalmente entre 0.62 y 0.82 m). |
| Rango de sensibilidad | 9.5 – 11 | Lo bastante alto para detectar movimiento y lo bastante bajo para no captar movimientos bruscos de la mano. |
| Tiempo por paso | 750 ms | El promedio es 0.6 s, pero en pruebas resultó más fiable 0.75 s. |
