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
        TEXT pdf_path "null hasta generar"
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
        INTEGER timestamp "epoch ms"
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
- **Inventario esperado vs. detectado.** `inventario_esperado` se precarga desde `assets/seed/catalogo.json`; `deteccion` es el inventario detectado (más obstáculos y señalización). La conciliación cuenta, por cada fila esperada, las detecciones cuya `clase.categoria` coincide: 0 de N → hallazgo `AUSENTE`; menos de N → `PARCIAL`.
- **Sin duplicados.** La restricción única de `hallazgo` garantiza un solo hallazgo por equipo y tipo en cada inspección, aunque se tomen varias fotos.
- **Fuera de la base.** `Categoria`, `ClaseDeteccion` y `ReglaHallazgo` son `enum` de Kotlin; la base guarda su `.name` como TEXT (nunca el ordinal). Las imágenes viven en disco y la base guarda rutas relativas.

## Fotos de referencia: por qué van en su propia tabla

Una foto de referencia muestra cómo debe verse un punto de control o uno de sus equipos cuando está en regla. Se usa en la pantalla de inspección (para que el inspector encuadre igual) y en el PDF, junto a la foto anotada de la auditoría.

Se separan de `punto_control` porque la relación es **uno a muchos**:

1. **Varios ángulos por punto.** Un mismo punto se fotografía de frente, de lado o desde lejos. Una columna en `punto_control` solo admite una foto; repetir columnas (`foto_1`, `foto_2`, …) fija un máximo arbitrario y deja columnas vacías.
2. **Fotos de un equipo concreto.** Un punto puede tener un extintor y una alarma. `inventario_esperado_id` permite asociar la foto a uno de ellos (null = vista general del punto), y así el PDF compara cada hallazgo con la referencia del equipo afectado. Esto no se podría expresar con una columna en `punto_control`.
3. **Datos propios de cada foto.** `angulo` y `descripcion` pertenecen a la foto, no al punto.

Los archivos viven en `app/src/main/assets/referencias/` y la tabla guarda la ruta relativa. Pueden ser fotos escogidas del dataset de la Fase 1; `dataset/manifest.csv` las marca con `es_referencia` para mantener la trazabilidad, pero la app nunca lee la carpeta `dataset/`.

## Estados

| Tabla | Campo | Valores | Significado |
|---|---|---|---|
| `foto_referencia` | — | sin estado | Es catálogo de solo lectura: viene en el APK y no cambia durante una auditoría. Si un punto cambia (p. ej. se reubica el extintor), se reemplaza la foto en `assets/` y el catálogo en la siguiente versión. Lo único que la distingue es su alcance: **general** (`inventario_esperado_id` null) o **de equipo** (con valor). |
| `auditoria` | `estado` | `EN_CURSO` | Se están revisando puntos; `fin` y `pdf_path` son null. |
| | | `CERRADA` | El inspector la terminó; se rellenan `fin` y `pdf_path` y ya no admite inspecciones nuevas. |
| `inspeccion_punto` | `resultado` | `CONFORME` | Todo el inventario esperado está presente y ninguna regla falla. |
| | | `PARCIAL` | Falta parte del inventario (se detectó menos de `cantidad`) y nada más falla. |
| | | `NO_CONFORME` | Falta por completo algún equipo o hay al menos un hallazgo (obstrucción, altura, piloto apagado…). |

`resultado` se recalcula tras cada captura del punto, porque una foto nueva puede encontrar un equipo que la anterior no vio.

## Clases de detección (`ClaseDeteccion`) vs. categorías (`Categoria`)

Son dos enums distintos a propósito:

- **`Categoria`** son las 5 categorías de seguridad del enunciado. La usa `inventario_esperado` («en este punto debe haber 1 extintor»).
- **`ClaseDeteccion`** son las etiquetas que reconoce el modelo, y son más que las 5 categorías: el modelo también tiene que ver la señalización, la cerradura de una salida y los obstáculos, aunque no sean inventario.

La propiedad `categoria` las une. La conciliación solo cuenta las detecciones cuya `clase.categoria` coincide con la fila esperada; las clases con `categoria = null` no son inventario, pero las usan las reglas: `SENAL_EXTINTOR` y `LETRERO_SALIDA` para la señalización, `CERRADURA` para la salida y las de `esObstaculo = true` para el IoU de obstrucción.

Las clases salen del alcance funcional del enunciado:

| Clase | Categoría | Para qué se usa |
|---|---|---|
| `EXTINTOR` | Extintor | Presencia y altura de instalación |
| `SENAL_EXTINTOR` | — | Señalización superior del extintor |
| `BIE_CERRADO` / `BIE_ABIERTO` | BIE | La clase ya indica si la puerta está cerrada/íntegra o abierta/vacía |
| `PULSADOR` / `DIFUSOR` | Alarma | Presencia y visibilidad |
| `LUZ_EMERGENCIA` | Luz de emergencia | Presencia; el estado del piloto se calcula con HSV sobre la ROI, no es una clase |
| `PUERTA_SALIDA` | Salida | Presencia de la salida |
| `LETRERO_SALIDA` | — | Señalización de evacuación |
| `CERRADURA` | — | Cerradura o candado visible en la salida |
| `CAJA` / `MOBILIARIO` / `VEHICULO` | — (obstáculo) | Cálculo de obstrucción |

Por qué un enum y no texto libre:

- **Seguridad de tipos.** Una etiqueta mal escrita no compila, y `when (clase)` obliga a tratar todas las clases.
- **Etiquetas desconocidas.** La salida del modelo se convierte por nombre (`labels.txt` → `ClaseDeteccion.valueOf`). Si el modelo devuelve una etiqueta que no está en el enum, la detección se descarta en lugar de guardar un valor inválido.
- **Se guarda por nombre.** El `TypeConverter` de Room usa `.name`, nunca el ordinal, para que añadir una clase no cambie el significado de las detecciones ya guardadas.

**El enum debe ser una copia exacta de las clases de `dataset/data.yaml`.** Si no se etiquetan los obstáculos por tipo, `CAJA`, `MOBILIARIO` y `VEHICULO` se fusionan en un único `OBSTACULO`.

## Enums

```kotlin
enum class Categoria { EXTINTOR, BIE, ALARMA, LUZ_EMERGENCIA, SALIDA }

// Debe coincidir con las clases etiquetadas en dataset/data.yaml.
// La salida del modelo se convierte por nombre (labels.txt -> valueOf), no por índice.
enum class ClaseDeteccion(val categoria: Categoria?, val esObstaculo: Boolean = false) {
    EXTINTOR(Categoria.EXTINTOR),
    SENAL_EXTINTOR(null),             // señalización superior del extintor
    BIE_CERRADO(Categoria.BIE),       // puerta cerrada / íntegra
    BIE_ABIERTO(Categoria.BIE),       // puerta abierta / vacío
    PULSADOR(Categoria.ALARMA),
    DIFUSOR(Categoria.ALARMA),
    LUZ_EMERGENCIA(Categoria.LUZ_EMERGENCIA), // piloto: HSV sobre la ROI, no es clase
    LETRERO_SALIDA(null),             // señalización de la salida
    PUERTA_SALIDA(Categoria.SALIDA),
    CERRADURA(null),                  // candado/cerradura visible en la salida
    CAJA(null, esObstaculo = true),
    MOBILIARIO(null, esObstaculo = true),
    VEHICULO(null, esObstaculo = true),
}
```
