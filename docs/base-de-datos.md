# Base de datos local (Room / SQLite)

Son las 8 tablas del informe de la Fase 2 (Figura 1). Código: `datos/bd/` (entidades, DAO y `SeguVerBD`) y
`datos/AuditoriaRepositorio.kt`. Esquema exportado: `app/schemas/com.example.seguver.datos.bd.SeguVerBD/1.json`.

## Diagrama de relaciones

```mermaid
erDiagram
    ubicacion ||--o{ punto_control : "contiene"
    ubicacion |o--o{ auditoria : "se audita en"
    punto_control ||--o{ inventario_esperado : "define"
    punto_control ||--o{ inspeccion_punto : "se evalúa en"
    auditoria ||--o{ inspeccion_punto : "comprende"
    inspeccion_punto ||--o{ captura_evidencia : "registra"
    captura_evidencia ||--o{ deteccion_modelo : "contiene"
    inspeccion_punto ||--o{ hallazgo : "consolida"
    inventario_esperado ||--o{ hallazgo : "incumple"
    captura_evidencia |o--o{ hallazgo : "evidencia"

    ubicacion {
        INTEGER id PK
        TEXT nombre UK
        INTEGER fecha_creacion "epoch ms"
    }
    punto_control {
        INTEGER id PK
        INTEGER ubicacion_id FK
        TEXT codigo UK "el del QR, también código de contingencia"
        TEXT zona_especifica "nombre del punto"
    }
    inventario_esperado {
        INTEGER id PK
        INTEGER punto_control_id FK "UK(punto_control_id, categoria)"
        TEXT categoria "enum Categoria"
        INTEGER cantidad_esperada
        INTEGER requiere_senalizacion "bool"
    }
    auditoria {
        INTEGER id PK
        INTEGER ubicacion_id FK "null hasta el primer punto"
        TEXT auditor_nombre
        INTEGER fecha_inicio "epoch ms"
        INTEGER fecha_fin "epoch ms, null si en curso"
        TEXT estado "EN_CURSO | CERRADA"
    }
    inspeccion_punto {
        INTEGER id PK
        INTEGER auditoria_id FK "UK(auditoria_id, punto_control_id)"
        INTEGER punto_control_id FK
        INTEGER inicio_inspeccion "epoch ms"
        INTEGER cierre_inspeccion "epoch ms"
        TEXT metodo_acceso "QR | CODIGO"
        TEXT resultado_derivado "CONFORME | PARCIAL | NO_CONFORME"
    }
    captura_evidencia {
        INTEGER id PK
        INTEGER inspeccion_id FK
        TEXT ruta_archivo_local "relativa a filesDir"
        INTEGER ancho "px"
        INTEGER alto "px"
        INTEGER timestamp_captura "epoch ms"
    }
    deteccion_modelo {
        INTEGER id PK
        INTEGER captura_id FK
        TEXT clase_deteccion "enum ClaseDeteccion"
        REAL confianza_score
        REAL bbox_x_min "px de la foto"
        REAL bbox_y_min
        REAL bbox_x_max
        REAL bbox_y_max
        REAL desviacion_tl "visibilidad por proporción, null si no aplica"
        INTEGER obstruido "bool"
        REAL fraccion_piloto "null si no es luz"
        INTEGER piloto_encendido "bool, null si no es luz"
        INTEGER senalizado "bool, null si no aplica"
    }
    hallazgo {
        INTEGER id PK
        INTEGER inspeccion_id FK "UK(inspeccion_id, inventario_id, regla)"
        INTEGER inventario_id FK
        TEXT regla "enum ReglaHallazgo"
        INTEGER captura_evidencia_id FK "null si es una ausencia"
    }
```

## Notas

- **Dos grupos.** *Catálogo* (`ubicacion`, `punto_control`, `inventario_esperado`): qué debe haber en cada punto.
  *Operación* (`auditoria` y lo que cuelga de ella): lo que se observó en cada auditoría.
- **El catálogo se arma con los QR.** No hay datos precargados: al guardar la inspección de un punto, su ubicación,
  el punto y su inventario (que vienen en el JSON del QR) se insertan o se actualizan por clave natural
  (`ubicacion.nombre`, `punto_control.codigo`, `(punto, categoria)`). Así conservan su `id` y las auditorías
  anteriores siguen apuntando a ellos. Una categoría que desaparece del QR no se borra, porque tiene historial.
- **Guardar un punto es una transacción** (`AuditoriaRepositorio.guardarPunto`): catálogo, inspección, capturas,
  detecciones y hallazgos se escriben juntos o no se escribe nada.
- **Repetir un punto lo reemplaza.** Se borra la inspección anterior de ese punto en esa auditoría; por `CASCADE`
  se borran también sus capturas, detecciones y hallazgos, y la app borra sus fotos del disco.
- **Sin duplicados.** La restricción única de `hallazgo` garantiza un solo hallazgo por equipo esperado y regla en
  cada inspección, aunque se tomen varias fotos.
- **Nada se copia de los enum.** La descripción, la norma y la criticidad de un hallazgo salen de `ReglaHallazgo`;
  la categoría y la cantidad esperada, de su fila de `inventario_esperado`. Los enum se guardan por nombre (TEXT),
  nunca por posición.
- **Las fotos viven en disco** (`filesDir/capturas/`) y la base guarda la ruta relativa, nunca la imagen.

### Diferencias con la Figura 1 del informe

| Informe | Implementado | Por qué |
|---|---|---|
| Claves `string` | `INTEGER` autoincremental | Es lo que genera Room y ocupa menos |
| `codigo_qr_hash` y `codigo_contingencia` | Un solo `codigo` | El código impreso en el QR (CE-01) sirve también para elegir el punto a mano |
| `hallazgo.categoria`, `cantidad_esperada`, `nivel_criticidad`, `descripcion_tecnica` | `inventario_id` y `regla` | Se obtienen de la fila de inventario y del enum; copiarlos permitiría que se contradigan |
| `captura_evidencia` sin tamaño | `ancho` y `alto` | Para dibujar los recuadros sobre la foto en la app y en el PDF |
| `deteccion_modelo` con `desviacion_tl` | Además `obstruido`, `fraccion_piloto`, `piloto_encendido`, `senalizado` | Guarda lo que midió cada validación, para poder explicar cada hallazgo |
| `ubicacion.direccion` | No está | Ningún QR la trae todavía |

## Conciliación

Se ejecuta después de cada captura de un punto, sobre **todas** las capturas de su `inspeccion_punto`.

1. **Cuántos se detectaron.** Para cada fila de `inventario_esperado` del punto, lo detectado es el **máximo de detecciones de esa categoría en una sola captura** (detecciones cuya `clase.categoria` coincide y con confianza ≥ el umbral). No se suman capturas: tres fotos del mismo extintor son un extintor, no tres.
2. **Hallazgos de inventario.** Detectados = 0 → hallazgo `*_AUSENTE` (sin captura de evidencia). 0 < detectados < `cantidad` → hallazgo `*_INCOMPLETO` (evidencia: la captura con más detecciones). Detectados ≥ `cantidad` → ninguno.
3. **Hallazgos de condición.** Sobre las detecciones de inventario se aplican las validaciones (obstrucción, señalización, altura, piloto, puerta del BIE, cerradura). Cada regla que falla crea su hallazgo con la captura que lo evidencia; lo medido queda en `deteccion_modelo`.
4. **Se recalcula, no se acumula.** La conciliación corre sobre todas las fotos tomadas hasta ese momento, y al guardar el punto se reemplaza su inspección completa. Así, si una foto posterior encuentra el extintor que la anterior no vio, el `*_AUSENTE` desaparece. La restricción única sigue impidiendo duplicados dentro de un mismo cálculo.
5. **Resultado.** Se deriva de los hallazgos (ver «Estados»).

## Estados

| Tabla | Campo | Valores | Significado |
|---|---|---|---|
| `auditoria` | `estado` | `EN_CURSO` | Se están revisando puntos; `fecha_fin` es null. |
| | | `CERRADA` | El inspector la terminó; se rellena `fecha_fin` y ya no admite inspecciones nuevas. |
| `inspeccion_punto` | `resultado_derivado` | `CONFORME` | La inspección no tiene hallazgos. |
| | | `PARCIAL` | Todos sus hallazgos son de tipo `INCOMPLETO`: falta parte del inventario y nada más falla. |
| | | `NO_CONFORME` | Tiene al menos un hallazgo de tipo `AUSENCIA` o `CONDICION`. |

`resultado` nunca se escribe a mano: sale de los hallazgos (`Conciliacion.resultado`).

## Clases de detección (`ClaseDeteccion`) vs. categorías (`Categoria`)

Son dos enums distintos a propósito:

- **`Categoria`** son las 5 categorías de seguridad del enunciado. La usa `inventario_esperado` («en este punto debe haber 1 extintor»).
- **`ClaseDeteccion`** son las etiquetas que reconoce el modelo, y son más que las 5 categorías: el modelo también tiene que ver la señalización, la cerradura de una salida y los obstáculos, aunque no sean inventario.

La propiedad `categoria` las une. La conciliación solo cuenta las detecciones cuya `clase.categoria` coincide con la fila esperada; las clases con `categoria = null` no son inventario, pero las usan las reglas (señalización, cerradura y las de `esObstaculo = true` para la obstrucción).

**Clases del modelo actual** (`assets/modelo/FireDetectorV5.onnx`, YOLOv8m; ver `docs/modelo.md`). Roboflow ordena las clases alfabéticamente por su nombre en el dataset:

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

enum class MetodoAcceso { QR, CODIGO }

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
