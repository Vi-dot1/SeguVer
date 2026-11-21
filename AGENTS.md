# Guía de trabajo: SeguVer

Estas reglas valen para las personas y para los agentes de IA. Claude Code las lee a través de `CLAUDE.md`, que importa este archivo.

SeguVer es una app Android nativa (Kotlin) que audita equipos contra incendios y de evacuación **100 % sin conexión**. El enunciado del proyecto ([`docs/enunciado.md`](docs/enunciado.md)) define el alcance; la base de datos está descrita en [`docs/base-de-datos.md`](docs/base-de-datos.md).

---

## 1. Cómo trabajar

- **Investigar antes de cambiar.** Si se pregunta por qué pasa algo, leer el código y responder con `ruta:línea`. No cambiar nada hasta que se pida.
- **Comparar antes de elegir.** Al proponer opciones, decir qué da cada una, qué cuesta y qué tan difícil es deshacerla, y recomendar una.
- **Leer, no adivinar.** Un resultado de búsqueda es una pista; solo leer el código es evidencia.
- **Reutilizar antes de escribir.** Antes de crear una función, clase o utilidad, buscar si ya existe una y extenderla.
- **Terminar lo que se empieza.** Nada de código a medias, `// ... resto del código ...` ni `TODO` sin explicar qué falta.
- **Demostrarlo.** Ejecutar la verificación de la sección 6 antes de decir que un cambio funciona, y citar su resultado.
- **Que ambos lo entiendan.** En la defensa cada integrante debe poder explicar y modificar en vivo cualquier parte del código. Se prefiere el código simple y explícito sobre el ingenioso; un agente explica en su respuesta qué cambió y por qué.
- **Pedir permiso antes de actuar fuera de la máquina.** Un agente hace `push`, abre o fusiona un PR, o comenta en GitHub solo cuando se le pide.

### Idioma

- Español en documentación, comentarios, textos de la interfaz, commits y PRs.
- Los nombres del dominio van en español, igual que el esquema (`PuntoControl`, `inventarioEsperado`, `conciliar()`). Lo propio de Android y Kotlin conserva su nombre en inglés (`Activity`, `ViewModel`, `onCreate`, `Dao`). No mezclar idiomas dentro de un mismo nombre (`getPuntos` → `obtenerPuntos`).

---

## 2. Restricciones del enunciado (no negociables)

1. **Cero red.** Nada de APIs en la nube, LLMs ni servicios externos en tiempo de ejecución. El `AndroidManifest.xml` **no declara el permiso `INTERNET`**; si una librería lo agrega por fusión del manifiesto, se elimina con `tools:node="remove"` o se descarta la librería. La app debe funcionar en modo avión.
2. **La ausencia se resuelve con datos, no con el modelo.** La detección de equipos faltantes es la conciliación entre `inventario_esperado` y las detecciones de la inspección (ver `docs/base-de-datos.md`). Es código propio, no una salida del modelo.
3. **Procesamiento clásico sin cajas negras.** Al menos dos de las tres validaciones (obstrucción por IoU / distancia, luz piloto por HSV / LAB e histogramas, altura por sensores + proyección) se resuelven exclusivamente con matemáticas, geometría o procesamiento de píxeles, sin redes neuronales. El enunciado permite OpenCV, C++ NDK o manipulación directa de bitmaps. La regla de decisión (qué se mide, contra qué umbral y por qué) es nuestra y debe poder explicarse línea a línea en la defensa.
4. **Trazabilidad normativa.** Todo hallazgo tiene un `ReglaHallazgo` con descripción, norma y criticidad. No se crea un hallazgo sin regla.

---

## 3. Arquitectura

**MVVM** (Model-View-ViewModel), el patrón que recomienda Android, sin capas de más:

```
View (Jetpack Compose)        →  observa el estado y envía acciones
  ↓ ↑
ViewModel                     →  guarda el estado de la pantalla (StateFlow); sobrevive a la rotación
  ↓ ↑
Model                         →  repositorios (Room + archivos) y lógica pura (conciliacion, procesamiento)
```

- **La View no decide nada.** Los `@Composable` solo dibujan el estado y pasan los eventos (escanear QR, capturar) al `ViewModel`. Nada de lógica ni de acceso a Room dentro de un composable o de la `Activity`.
- **El `ViewModel` no conoce la View.** No guarda referencias a `Activity`, `View` ni `Context` de actividad. Expone el estado con `StateFlow` y lanza el trabajo en `viewModelScope`.
- **Dos repositorios, no uno por tabla.** `CatalogoRepositorio` (carga y lectura del catálogo) y `AuditoriaRepositorio` (auditorías, capturas y la transacción de conciliación). Los repositorios orquestan; las decisiones viven en `conciliacion` y `procesamiento`.
- **Sin framework de inyección de dependencias.** La base de datos y los repositorios se crean una vez en una clase `Application` y los `ViewModel` los reciben con un `ViewModelProvider.Factory`. Hilt agrega anotaciones y generación de código que habría que explicar en la defensa sin aportar nada a esta escala.
- **Interfaz con Jetpack Compose**, en toda la app, sin layouts XML. Una sola `Activity` aloja la navegación entre pantallas. Los composables leen el estado con `collectAsStateWithLifecycle()` y reciben los eventos como lambdas (`onCapturar: () -> Unit`), lo que los mantiene sin estado propio y fáciles de previsualizar con `@Preview`. La vista de la cámara (CameraX `PreviewView`) se inserta con `AndroidView`.

Paquetes bajo `com.example.seguver`:

| Paquete | Contenido |
|---|---|
| `datos` | Room: entidades, DAOs, `TypeConverter`s, base de datos y carga del catálogo desde `assets/seed/` |
| `deteccion` | Carga del modelo TFLite y conversión de su salida a `Deteccion`; extracción de datos de la imagen (recorte de ROI, conversión a HSV/LAB, histogramas), con OpenCV si se usa |
| `procesamiento` | Algoritmos clásicos: obstrucción, luz piloto, altura |
| `conciliacion` | Inventario esperado vs. detectado → resultado de la inspección y hallazgos |
| `reporte` | Generación del PDF con las fotos anotadas |
| `ui` | Pantallas y `ViewModel`s |

- **`procesamiento` y `conciliacion` son Kotlin puro**: reciben datos (recuadros, arreglos de píxeles, lecturas) y devuelven un resultado, sin depender de `Context`, la cámara, Room ni OpenCV. Así se prueban con tests unitarios en la JVM y se pueden cambiar en vivo sin riesgo. OpenCV usa librerías nativas que no cargan en un test de JVM (`UnsatisfiedLinkError`), así que sus llamadas viven en `deteccion`: ahí se extraen los valores (píxeles en HSV, histograma) y `procesamiento` solo decide con ellos.
- **Umbrales en un solo lugar.** Todo valor límite (confianza mínima, IoU de obstrucción, rangos HSV, tolerancias de altura) vive en `procesamiento/Umbrales.kt`, con un comentario que diga de dónde salió el valor (la fila de la matriz de umbrales). Nunca un número suelto dentro de un algoritmo: en la defensa se pedirá cambiar un umbral, y tiene que estar en un único sitio.

---

## 4. Base de datos (Room)

- **El esquema documentado es `docs/base-de-datos.md` y `docs/base-de-datos.drawio`.** Un cambio en las entidades actualiza ambos en el mismo commit.
- **Enums por nombre.** `Categoria`, `ClaseDeteccion`, `ReglaHallazgo` y los estados se guardan con `.name` como TEXT, nunca con el ordinal.
- **`ClaseDeteccion` es copia exacta de `dataset/data.yaml`.** Si cambian las clases del dataset, cambia el enum en el mismo commit, y viceversa. La salida del modelo se convierte por nombre (`labels.txt` → `valueOf`); una etiqueta desconocida se descarta.
- **Rutas relativas.** La base guarda rutas relativas a `assets/` (referencias) o a `filesDir` (capturas), nunca absolutas, y nunca imágenes como BLOB.
- **Esquema exportado.** Room exporta el esquema a `app/schemas/` (`exportSchema = true`) y esa carpeta se versiona. Si cambia el esquema después de que exista una versión instalada para pruebas, se sube `version` y se escribe la `Migration`; no usar `fallbackToDestructiveMigration` fuera de desarrollo, porque borra las auditorías.

---

## 5. Cámara, memoria y rendimiento

- Cerrar cada `ImageProxy` de CameraX en cuanto se termina de usar, incluso en caso de error.
- La inferencia y el procesamiento corren fuera del hilo principal. El hilo principal solo dibuja.
- Liberar los `Bitmap` intermedios grandes y no guardar fotos en memoria más tiempo del necesario: se escriben a disco y se guarda la ruta.
- Room nunca se consulta desde el hilo principal.

---

## 6. Verificación

Antes de decir que un cambio funciona, de hacer commit o de abrir un PR:

```bash
./gradlew test lint assembleDebug
```

y confirmar que termina con `BUILD SUCCESSFUL`. Un cambio que solo toca `docs/` o archivos `.md` no la necesita. Un cambio en `procesamiento` o `conciliacion` va con su test unitario; un cambio que toca la cámara o los sensores se prueba además en un teléfono real, en modo avión.

---

## 7. Rigor experimental (Fase 2)

- **Bitácora de fallos.** Cuando una prueba en el campus da un falso positivo o falso negativo y se corrige en el código, se registra en `docs/bitacora-fallos.md`: captura, qué pasó, causa raíz, qué se cambió (con `ruta:línea` o el commit). El enunciado exige al menos 5 casos; se documentan al momento, no al final.
- **Matriz de umbrales.** Un cambio en `Umbrales.kt` actualiza su justificación en `docs/matriz-umbrales.md`: valor, cómo se obtuvo y con qué capturas se probó.
- **Dataset.** Las fotos se capturan en el campus. `dataset/manifest.csv` registra cada imagen con su punto de control y sus condiciones (iluminación, ángulo, oclusión).

---

## 8. Git

- **Ramas** cortas desde `master`: `<tipo>/<descripcion>`, por ejemplo `feat/conciliacion-ausencias` o `fix/umbral-hsv-piloto`. Tipos: `feat`, `fix`, `refactor`, `test`, `docs`, `chore`.
- **Todo cambio llega a `master` por PR.** Nunca se hace push ni merge directo a `master`: se sube la rama, se abre un PR hacia `master` y lo revisa y fusiona el otro integrante. Así ambos conocen todo el código, que es lo que evalúa la defensa. Nunca `push --force` sobre una rama que use el otro.
- **PR** con título igual a un commit (imperativo, 50 caracteres o menos) y una descripción que diga qué cambia, por qué y cómo se verificó (el resultado de la sección 6, o "solo docs").
- **Commits** en español, en imperativo, de 50 caracteres o menos y sin prefijo: `Agrega conciliación de inventario`, `Corrige rango HSV del piloto`. Nada de `cambios`, `fix` o `wip`. Añadir los archivos por nombre.
- **Sin atribución de IA.** Ni `Co-Authored-By` de una herramienta de IA ni pies tipo "Generated with" en commits o PRs; si una herramienta los agrega por defecto, se quitan.
- **Sin secretos ni datos personales** en commits y archivos versionados. Si el dataset supera ~100 MB, usar Git LFS en lugar de commitear las imágenes directamente.

---

## 9. Legibilidad del código

- **Comentar poco y bien.** Primero un buen nombre, un retorno temprano o una condición más simple. Un comentario se justifica solo cuando explica algo que el código no puede decir: una restricción oculta, el origen de un umbral, la fórmula detrás de un cálculo geométrico o un caso que sorprendería al lector.
  - *Prohibido*: `// incrementa el contador` sobre `contador++`.
  - *Correcto*: `// Umbral elegido con 40 capturas del pasillo P1: por debajo de 0.25 las sillas al costado daban falsos positivos.`
- **Condiciones planas.** No anidar dos `if` que producen el mismo resultado; combinarlos con `&&` o usar un retorno temprano.
- **Funciones cortas y con un propósito.** Si un integrante no puede explicar una función en la defensa, hay que partirla o simplificarla.
