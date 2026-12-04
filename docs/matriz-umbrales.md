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
| `PROP_ESPERADA_BIE_VERTICAL` / `PROP_ESPERADA_BIE_HORIZONTAL` | 0.55 / 1.63 | El campus tiene **dos formatos** de gabinete BIE: vertical (manguera enrollada, 164 de 220 etiquetados) y horizontal (manguera plegada, 56). Son las medianas de cada grupo; la regla compara contra el formato que mejor calza. Antes había un único valor, 1.23, medido en 1 foto de un gabinete horizontal: en las pruebas del 01-12 marcaba "obstruidos" a **todos** los BIE verticales, y sobre los 220 etiquetados daba 78 % de falsos "obstruido"; con los dos formatos, 14 % (fotos muy de costado, fotogramas girados o gabinetes de verdad tapados). | Etiquetas de `Manguera de Incendio` del dataset v3; fotos del 01-12 |
| `PROP_ESPERADA_EXTINTOR` | 0.48 | Mediana de `ancho/alto` (en píxeles) de los 42 gabinetes de extintor etiquetados a mano en el dataset v3; la mitad central está entre 0.44 y 0.53 (mínimo 0.15, máximo 0.71, por fotos de lado o tapadas). | Etiquetas de `Extintor` del dataset `v3-9clases-revisado` |
| `PROP_ESPERADA_PULSADOR` | 0.66 | Mediana de `ancho/alto` (en píxeles) de los 269 pulsadores etiquetados en el dataset v4; la mitad central está entre 0.56 y 0.74. Aplicada a esas mismas etiquetas (pulsadores sin tapar), la regla da 7 % de falsos "obstruido" (el extintor da 4 %). No se agregaron la luz de emergencia (12 %) ni los letreros (32–42 %, porque tienen formas muy distintas). | Etiquetas de `Pulsador De Emerencia` del dataset v4 |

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
| `SENAL_DENTRO_MAX` | 0.25 | **Provisional**. En las puertas de emergencia del campus el letrero va pegado a la parte superior de la puerta, dentro de su recuadro; se acepta si su centro cae en el 25 % superior del equipo. | Fotos del 01-12 (puertas de salida) |

## Luz piloto (HSV)

En OpenCV, H va de 0 a 179 y S, V de 0 a 255.

| Constante | Valor | Justificación | Capturas de prueba |
|---|---|---|---|
| `PILOTO_HSV_MIN` / `PILOTO_HSV_MAX` | (40, 80, 150) – (85, 255, 255) | Rango de un piloto verde. En la foto real el centro del LED sale casi blanco (S ≈ 7) y queda afuera; lo que cae en el rango es el halo verde. El botón verde oscuro "PRUEBA" (V ≈ 81) queda afuera por `V ≥ 150`. Falta probar un piloto rojo o ámbar (luz cargando). | `luz_piloto_encendido.jpg` (03-12) |
| `PILOTO_FRACCION_MIN` | 0.001 | El piloto es un punto: es la fracción del recuadro, no del panel. Encendido: 0.0064 / 0.0064 / 0.0061 dentro del recuadro del modelo con la luz al 50 / 35 / 25 % de la foto (la fracción no cambia con la distancia porque el halo y el recuadro se achican juntos). Apagado: 0.0 en las 119 luces del dataset v4. 0.001 queda 6 veces por debajo del encendido. Antes era 0.05 y ninguna luz encendida podía pasarlo (ver bitácora, caso 1). | `luz_piloto_encendido.jpg` (03-12); dataset v4, clase Emergency Lights |

Una luz cuyo recuadro no tiene al menos `PILOTO_FRACCION_MIN` de píxeles en el rango del piloto queda **apagada**
(`LuzPiloto.estaEncendida`). Es la opción por defecto a propósito: "no se ve el piloto" se trata como incumplimiento
(`LUZ_PILOTO_APAGADO`) y no como conforme. Hay una sola foto de un piloto encendido: el umbral se revisa cuando haya más.

## Gabinete BIE vacío (propuesto, todavía no está en `Umbrales.kt`)

Un BIE sin manguera deja ver el fondo rojo del gabinete; la manguera (crema o blanca, según la luz) lo tapa.
Se mide la **fracción de píxeles rojos** en el 60 % central del recuadro del BIE (así queda afuera el marco rojo).
Rojo en HSV de OpenCV: H 0–10 o 170–179, S ≥ 120, V ≥ 70. La regla sería `fraccionRoja ≥ umbral → BIE_VACIO`.

| Constante propuesta | Valor | Justificación | Capturas de prueba |
|---|---|---|---|
| `BIE_FRACCION_ROJA_MIN` | 0.5 | Medido el 03-12 sobre los 228 recortes de `Manguera de Incendio` del dataset v3.1: los **4 vacíos** dan 0.96–1.00 y los **224 con manguera** dan mediana 0.07 y **máximo 0.20**. 0.5 queda en medio del hueco entre los dos grupos. Se descartó medir el color crema de la manguera: con poca luz muchas mangueras dan casi 0. | Recortes de BIE del dataset v3.1; vacíos: `cafetin_y_afuera_de_el_img_20261126_120747_794`, `_120751_598`, `video_vid_20261126_120801_0001`, `_0002` (un solo gabinete, el del cafetín) |

Límite: los 4 vacíos son **el mismo gabinete**, sin vidrio. Un BIE vacío con el vidrio cerrado y mucho reflejo podría
dar menos rojo; probar con el teléfono antes de confiar en el valor.

## Aviso de alejamiento del punto (PDR)

El PDR de Victor (`PDRTracker/Tracker.kt`) toma como origen el lugar donde empieza la inspección. Cuenta los pasos con
el sensor de pasos de Android (`TYPE_STEP_DETECTOR`), estima el largo de cada uno con el modelo de Weinberg
(`0.5 × (aMax − aMin)^¼`, acotado entre 0.6 y 1.2 m; constantes en el propio `Tracker`), los suma en la dirección de la
brújula (`TYPE_ROTATION_VECTOR`) y mide el cambio de altura con el barómetro. `procesamiento/Alejamiento.kt` decide con
estos dos umbrales. Es solo un aviso en pantalla: no bloquea la captura ni cambia el resultado. Los valores del documento
del proyecto (paso fijo de 0.72 m, banda 9.5–11 del acelerómetro, 750 ms por paso) ya no se usan: el sensor de pasos de
Android los reemplaza.

| Constante | Valor | Justificación | Capturas de prueba |
|---|---|---|---|
| `PDR_DISTANCIA_MAX` | 8 m | Para encuadrar los equipos de un punto se camina 2–3 m; 8 m deja margen para el error acumulado del PDR (estimación, no medida). Hay que comprobarlo en el campus caminando de un punto al vecino. **Provisional: sin medir.** | — |
| `PDR_ALTURA_MAX` | 2 m | Un piso del campus mide ~3 m; el barómetro oscila ~0.5 m con el teléfono quieto. **Provisional: sin medir.** | — |
