# Base de datos local (Room / SQLite)

Diagrama editable: [`base-de-datos.drawio`](base-de-datos.drawio).

## Diagrama de relaciones

```mermaid
erDiagram
    zona ||--o{ punto_control : "agrupa"
    punto_control ||--o{ inventario_esperado : "debe tener"
    punto_control ||--o{ foto_referencia : "se ve como"
    inventario_esperado |o--o{ foto_referencia : "se ve como"
    punto_control ||--o{ inspeccion_punto : "se revisa en"
    auditoria ||--o{ inspeccion_punto : "incluye"
    inspeccion_punto ||--o{ captura : "registra"
    captura ||--o{ deteccion : "contiene"
    inspeccion_punto ||--o{ hallazgo : "genera"
    inventario_esperado ||--o{ hallazgo : "incumple"
    inventario_esperado |o--o{ deteccion : "conciliacion"
    captura |o--o{ hallazgo : "evidencia"

    zona {
        INTEGER id PK
        TEXT nombre
    }
    punto_control {
        INTEGER id PK
        TEXT codigo_qr UK
        INTEGER zona_id FK
        TEXT nombre
        TEXT descripcion_ubicacion
    }
    foto_referencia {
        INTEGER id PK
        INTEGER punto_id FK
        INTEGER inventario_esperado_id FK "null = foto general del punto"
        TEXT ruta "relativa a assets/"
        TEXT angulo "frontal, lateral..."
        TEXT descripcion
    }
    inventario_esperado {
        INTEGER id PK
        INTEGER punto_id FK "UK(punto_id, categoria)"
        TEXT categoria "enum Categoria"
        INTEGER cantidad
        REAL altura_min_m
        REAL altura_max_m
        INTEGER requiere_senalizacion "bool"
    }
    auditoria {
        INTEGER id PK
        INTEGER inicio "epoch ms"
        INTEGER fin "epoch ms, null si en curso"
        TEXT inspector
        TEXT estado "EN_CURSO | CERRADA"
        TEXT ruta_pdf "null hasta generar"
    }
    inspeccion_punto {
        INTEGER id PK
        INTEGER auditoria_id FK "UK(auditoria_id, punto_id)"
        INTEGER punto_id FK
        INTEGER fecha_hora "epoch ms"
        TEXT resultado "CONFORME | PARCIAL | NO_CONFORME"
    }
    captura {
        INTEGER id PK
        INTEGER inspeccion_id FK
        TEXT ruta_imagen "relativa a filesDir"
        TEXT ruta_anotada "relativa a filesDir"
        REAL pitch
        REAL roll
        INTEGER fecha_hora "epoch ms"
    }
    deteccion {
        INTEGER id PK
        INTEGER captura_id FK
        TEXT clase "enum ClaseDeteccion"
        REAL confianza
        REAL x1 "bbox normalizado 0..1"
        REAL y1
        REAL x2
        REAL y2
        INTEGER inventario_esperado_id FK "null si no es inventario"
    }
    hallazgo {
        INTEGER id PK
        INTEGER inspeccion_id FK "UK(inspeccion_id, inventario_esperado_id, regla_codigo)"
        INTEGER inventario_esperado_id FK
        TEXT regla_codigo "enum ReglaHallazgo"
        REAL valor_medido "IoU, V de HSV, altura..."
        REAL umbral_aplicado
        INTEGER captura_evidencia_id FK "null si AUSENTE"
    }
```

## Notas

- **Dos ejes.** `punto_control` (qué debe haber y dónde, fijo) y `auditoria` (cuándo se revisó). `inspeccion_punto` es el cruce de ambos y de ella cuelga todo lo observado.
- **Inventario esperado vs. detectado.** `inventario_esperado` se carga desde `assets/seed/catalogo.json` (ver «Carga del catálogo»); `deteccion` es el inventario detectado (más obstáculos y señalización). Cómo se comparan está en «Conciliación».
- **Sin duplicados.** La restricción única de `hallazgo` garantiza un solo hallazgo por equipo y tipo en cada inspección, aunque se tomen varias fotos.
- **El punto debe coincidir.** `foto_referencia`, `deteccion` y `hallazgo` llegan al punto por dos caminos (su `punto_id` o su inspección, y su `inventario_esperado_id`), y la base no impide que apunten a puntos distintos. Lo garantiza el código: la carga del catálogo rechaza una foto cuyo `inventario_esperado` es de otro punto, y la conciliación solo enlaza detecciones y hallazgos con el inventario del punto inspeccionado. Ambos casos llevan su test.
- **Fuera de la base.** `Categoria`, `ClaseDeteccion` y `ReglaHallazgo` son `enum` de Kotlin; la base guarda su `.name` como TEXT (nunca el ordinal). Las imágenes viven en disco y la base guarda rutas relativas.

## Fotos de referencia: por qué van en su propia tabla

Una foto de referencia muestra cómo debe verse un punto de control o uno de sus equipos cuando está en regla. Se usa en la pantalla de inspección (para que el inspector encuadre igual) y en el PDF, junto a la foto anotada de la auditoría.

Se separan de `punto_control` porque la relación es **uno a muchos**:

1. **Varios ángulos por punto.** Un mismo punto se fotografía de frente, de lado o desde lejos. Una columna en `punto_control` solo admite una foto; repetir columnas (`foto_1`, `foto_2`, …) fija un máximo arbitrario y deja columnas vacías.
2. **Fotos de un equipo concreto.** Un punto puede tener un extintor y una alarma. `inventario_esperado_id` permite asociar la foto a uno de ellos (null = vista general del punto), y así el PDF compara cada hallazgo con la referencia del equipo afectado. Esto no se podría expresar con una columna en `punto_control`.
3. **Datos propios de cada foto.** `angulo` y `descripcion` pertenecen a la foto, no al punto.

Los archivos viven en `app/src/main/assets/referencias/` y la tabla guarda la ruta relativa. Pueden ser fotos escogidas del dataset de la Fase 1; `dataset/manifest.csv` las marca con `es_referencia` para mantener la trazabilidad, pero la app nunca lee la carpeta `dataset/`.

## Conciliación

Se ejecuta después de cada captura de un punto, sobre **todas** las capturas de su `inspeccion_punto`.

1. **Cuántos se detectaron.** Para cada fila de `inventario_esperado` del punto, lo detectado es el **máximo de detecciones de esa categoría en una sola captura** (detecciones cuya `clase.categoria` coincide y con confianza ≥ el umbral). No se suman capturas: tres fotos del mismo extintor son un extintor, no tres.
2. **Hallazgos de inventario.** Detectados = 0 → hallazgo `*_AUSENTE` (sin captura de evidencia). 0 < detectados < `cantidad` → hallazgo `*_INCOMPLETO` (evidencia: la captura con más detecciones). Detectados ≥ `cantidad` → ninguno.
3. **Hallazgos de condición.** Sobre las detecciones de inventario se aplican las validaciones (obstrucción, señalización, altura, piloto, puerta del BIE, cerradura). Cada regla que falla crea su hallazgo con `valor_medido`, `umbral_aplicado` y la captura que lo evidencia.
4. **Se recalcula, no se acumula.** En una misma transacción se borran los hallazgos de la inspección y se insertan los nuevos. Así, si una foto posterior encuentra el extintor que la anterior no vio, el `*_AUSENTE` desaparece. La restricción única sigue impidiendo duplicados dentro de un mismo cálculo.
5. **Resultado.** Se deriva de los hallazgos (ver «Estados»).

## Estados

| Tabla | Campo | Valores | Significado |
|---|---|---|---|
| `foto_referencia` | — | sin estado | Es catálogo de solo lectura: viene en el APK y no cambia durante una auditoría. Lo único que la distingue es su alcance: **general** (`inventario_esperado_id` null) o **de equipo** (con valor). Cómo se actualiza: «Carga del catálogo». |
| `auditoria` | `estado` | `EN_CURSO` | Se están revisando puntos; `fin` y `ruta_pdf` son null. |
| | | `CERRADA` | El inspector la terminó; se rellenan `fin` y `ruta_pdf` y ya no admite inspecciones nuevas. |
| `inspeccion_punto` | `resultado` | `CONFORME` | La inspección no tiene hallazgos. |
| | | `PARCIAL` | Todos sus hallazgos son de tipo `INCOMPLETO`: falta parte del inventario y nada más falla. |
| | | `NO_CONFORME` | Tiene al menos un hallazgo de tipo `AUSENCIA` o `CONDICION`. |

`resultado` nunca se escribe a mano: se recalcula junto con los hallazgos tras cada captura (paso 4 de «Conciliación»).

## Carga del catálogo

`zona`, `punto_control`, `inventario_esperado` y `foto_referencia` se cargan desde `assets/seed/catalogo.json`, que lleva un campo `version` (entero).

- Al abrir la app se compara `version` con la última cargada (guardada en `SharedPreferences`). Si es mayor, se vuelve a cargar el catálogo en una transacción y se guarda la nueva versión. Hay que subir `version` cada vez que se edita el JSON.
- La recarga **actualiza por clave natural** y no borra: `zona` por `nombre`, `punto_control` por `codigo_qr` e `inventario_esperado` por `(punto, categoria)`. Así conservan su `id` y las auditorías anteriores siguen apuntando a ellos.
- `foto_referencia` no la referencia ninguna otra tabla, así que se borra y se vuelve a insertar completa.
- Quitar un punto o una categoría del JSON no los borra de la base, porque tienen historial. Si hace falta eliminarlos durante el desarrollo, se desinstala la app.

## Clases de detección (`ClaseDeteccion`) vs. categorías (`Categoria`)

Son dos enums distintos a propósito:

- **`Categoria`** son las 5 categorías de seguridad del enunciado. La usa `inventario_esperado` («en este punto debe haber 1 extintor»).
- **`ClaseDeteccion`** son las etiquetas que reconoce el modelo, y son más que las 5 categorías: el modelo también tiene que ver la señalización, la cerradura de una salida y los obstáculos, aunque no sean inventario.

La propiedad `categoria` las une. La conciliación solo cuenta las detecciones cuya `clase.categoria` coincide con la fila esperada; las clases con `categoria = null` no son inventario, pero las usan las reglas (señalización, cerradura y las de `esObstaculo = true` para la obstrucción).

**Clases del modelo actual** (`assets/modelo/FireDetectorV4.onnx`, YOLOv8s; ver `docs/modelo.md`). Roboflow ordena las clases alfabéticamente por su nombre en el dataset:

| Índice | Etiqueta en `data.yaml` | `ClaseDeteccion` | Categoría | Para qué se usa |
|---|---|---|---|---|
| 0 | `Detector de humo` | `DETECTOR_HUMO` | — | No es inventario del enunciado; se detecta para que no se confunda con otras clases |
| 1 | `Emergency Lights` | `LUZ_EMERGENCIA` | Luz de emergencia | Presencia; el estado del piloto se calcula con HSV sobre la ROI |
| 2 | `Extintor` | `EXTINTOR` | Extintor | Presencia (el gabinete con el extintor adentro) |
| 3 | `Letrero Salida` | `LETRERO_SALIDA` | — | Señalización de la salida |
| 4 | `Letrero de equipamiento` | `SENAL_EQUIPO` | — | Señalización superior de un equipo («EXTINTOR», «ALARMA CONTRA INCENDIO»…) |
| 5 | `Manguera de Incendio` | `BIE` | BIE | Presencia y obstrucción por proporción del gabinete |
| 6 | `Obstaculo` | `OBSTACULO` (`esObstaculo = true`) | — | Obstrucción por intersección de áreas |
| 7 | `Puerta Salida` | `PUERTA_SALIDA` | Salida | Presencia de la salida |
| 8 | `Pulsador De Emerencia` | `PULSADOR` | Alarma | Presencia |

**Todavía sin clase:** la cerradura o candado de una salida, y el estado abierto/vacío de un gabinete (se piensa resolver por color sobre la ROI, como el piloto).

Por qué un enum y no texto libre:

- **Seguridad de tipos.** Una etiqueta mal escrita no compila, y `when (clase)` obliga a tratar todas las clases.
- **Etiquetas desconocidas.** `assets/modelo/etiquetas.txt` traduce el índice de la salida del modelo al nombre del enum (línea 0 = clase 0). Si una línea no coincide con ningún valor del enum, esa detección se descarta en lugar de guardar un valor inválido.
- **Se guarda por nombre.** El `TypeConverter` de Room usa `.name`, nunca el ordinal, para que añadir una clase no cambie el significado de las detecciones ya guardadas.

**El enum y `etiquetas.txt` deben seguir las clases del modelo**, en el orden de su `data.yaml`. Si cambia el modelo, cambian los tres en el mismo commit.

## Enums

```kotlin
enum class Categoria { EXTINTOR, BIE, ALARMA, LUZ_EMERGENCIA, SALIDA }

// Clases del modelo, en el orden de su data.yaml (ver «Clases del modelo actual»).
enum class ClaseDeteccion(val categoria: Categoria?, val esObstaculo: Boolean = false) {
    DETECTOR_HUMO(null),
    LUZ_EMERGENCIA(Categoria.LUZ_EMERGENCIA), // piloto: HSV sobre la ROI, no es clase
    EXTINTOR(Categoria.EXTINTOR),
    LETRERO_SALIDA(null),
    SENAL_EQUIPO(null),
    BIE(Categoria.BIE),
    OBSTACULO(null, esObstaculo = true),
    PUERTA_SALIDA(Categoria.SALIDA),
    PULSADOR(Categoria.ALARMA),
}

enum class EstadoAuditoria { EN_CURSO, CERRADA }

enum class ResultadoInspeccion { CONFORME, PARCIAL, NO_CONFORME }

enum class Criticidad { BAJA, MEDIA, ALTA, CRITICA }

// Decide el resultado de la inspección: solo INCOMPLETO → PARCIAL; AUSENCIA o CONDICION → NO_CONFORME.
enum class TipoHallazgo { AUSENCIA, INCOMPLETO, CONDICION }

enum class ReglaHallazgo(
    val categoria: Categoria,
    val tipoHallazgo: TipoHallazgo,
    val descripcion: String,
    val norma: String,
    val criticidad: Criticidad,
)
```

Reglas propuestas (una por cada validación del alcance funcional, más ausencia e incompleto por categoría):

| Código | Tipo | Descripción | Norma | Criticidad |
|---|---|---|---|---|
| `EXTINTOR_AUSENTE` | AUSENCIA | No hay extintor en su punto | COVENIN 1040 / NFPA 10 | ALTA |
| `EXTINTOR_INCOMPLETO` | INCOMPLETO | Hay menos extintores de los esperados | COVENIN 1040 / NFPA 10 | MEDIA |
| `EXTINTOR_OBSTRUIDO` | CONDICION | Acceso al extintor obstruido | COVENIN 1040 / NFPA 10 | ALTA |
| `EXTINTOR_SIN_SENAL` | CONDICION | Falta la señalización superior | COVENIN 1040 / NFPA 10 | MEDIA |
| `EXTINTOR_ALTURA_FUERA_NORMA` | CONDICION | Extintor en el suelo o fuera del rango de altura | COVENIN 1040 / NFPA 10 | MEDIA |
| `BIE_AUSENTE` | AUSENCIA | No hay gabinete BIE | NFPA 14 | ALTA |
| `BIE_INCOMPLETO` | INCOMPLETO | Hay menos gabinetes de los esperados | NFPA 14 | MEDIA |
| `BIE_OBSTRUIDO` | CONDICION | Gabinete bloqueado | NFPA 14 | ALTA |
| `BIE_ABIERTO` | CONDICION | Puerta abierta o gabinete vacío | NFPA 14 | ALTA |
| `ALARMA_AUSENTE` | AUSENCIA | No hay pulsador ni difusor | NFPA 72 | ALTA |
| `ALARMA_INCOMPLETO` | INCOMPLETO | Hay menos dispositivos de los esperados | NFPA 72 | MEDIA |
| `ALARMA_OBSTRUIDA` | CONDICION | Dispositivo no visible o no accesible | NFPA 72 | ALTA |
| `LUZ_AUSENTE` | AUSENCIA | No hay luz de emergencia | NFPA 101 | MEDIA |
| `LUZ_INCOMPLETO` | INCOMPLETO | Hay menos luminarias de las esperadas | NFPA 101 | BAJA |
| `LUZ_PILOTO_APAGADO` | CONDICION | Indicador piloto de carga apagado | NFPA 101 | MEDIA |
| `SALIDA_AUSENTE` | AUSENCIA | No se detecta la salida | COVENIN 810 / NFPA 101 | CRITICA |
| `SALIDA_INCOMPLETO` | INCOMPLETO | Hay menos salidas de las esperadas | COVENIN 810 / NFPA 101 | ALTA |
| `SALIDA_OBSTRUIDA` | CONDICION | Recorrido frontal con obstáculos | COVENIN 810 / NFPA 101 | CRITICA |
| `SALIDA_SIN_SENALIZACION` | CONDICION | Falta el letrero de evacuación | COVENIN 810 / NFPA 101 | ALTA |
| `SALIDA_CON_CERRADURA` | CONDICION | Cerradura o candado visible | COVENIN 810 / NFPA 101 | CRITICA |

Las normas son las familias que cita el enunciado; la criticidad es una propuesta para discutir. No se citan artículos para no dar referencias sin verificar; si se consultan las normas, se agrega un campo `articulo` al enum. Código: `datos/ReglaHallazgo.kt`; la conciliación que las usa está en `conciliacion/Conciliacion.kt`.
