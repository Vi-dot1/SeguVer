# Proyecto Final de la Asignatura

**Sistema Móvil de Auditoría de Seguridad Contra Incendios y Evacuación** Fecha de Entrega: 04/12/2026 y 11/12/2026 · Equipo: 2 integrantes

Universidad Nororiental Privada "Gran Mariscal de Ayacucho" · 2-2026 Docente: Ing. Yelenia Boada · Asignatura: Desarrollo de Aplicaciones Móviles · Sección: 3D1

## 1. Planteamiento del Problema

En las edificaciones universitarias, industriales y comerciales, la presencia de equipos de protección contra incendios y evacuación (extintores, mangueras, alarmas, luces de emergencia y salidas) no garantiza su operatividad. Los fallos más críticos en una inspección real no son solo la ausencia del equipo, sino su obstrucción física, ubicación fuera de norma, falta de señalización o inoperatividad funcional.

Un sistema de visión artificial convencional solo es capaz de clasificar lo que ve en un fotograma, pero es incapaz de deducir lo que falta en una pared vacía o determinar si un acceso cumple con las condiciones geométricas de despeje.

El objetivo de esta aplicación móvil nativa (Android) que ud debe implementar es el diseño y desarrollo de una aplicación móvil nativa (Android) que funcione 100% sin conexión a internet y que combine técnicas de visión por computador, procesamiento clásico de imágenes, sensores del dispositivo y estructuras de datos para auditar, detectar ausencias y validar el estado operativo de los sistemas de seguridad de un área real, en este caso será en el campus universitario.

## 2. Alcance Funcional

La aplicación debe ser capaz de inspeccionar y validar cinco categorías de seguridad, evaluando tanto su presencia como sus condiciones de cumplimiento (en el apartado 6 anexos, están las imágenes de referencia):

a) **Extintores:** Verificar presencia en su punto asignado, existencia de señalización superior y ausencia de obstrucciones en su radio de acceso.

b) **Mangueras contra incendios (Gabinetes BIE):** Detectar el gabinete, validar que no esté bloqueado y verificar visualmente si la puerta está cerrada/íntegra o abierta/vacía.

c) **Alarmas contra incendios (Pulsadores manuales / difusores):** Identificar el dispositivo en el punto de control y verificar que sea visible y accesible.

d) **Luces de emergencia:** Detectar la luminaria y determinar mediante análisis de intensidad lumínica/color si su indicador piloto de carga está operativo o apagado.

e) **Salidas de emergencia:** Identificar el letrero de evacuación y la puerta, validando que el recorrido frontal esté libre de obstáculos (cajas, mobiliario, vehículos o cerraduras visibles).

## 3. Restricciones Técnicas y Reglas de Diseño

Para garantizar el rigor de ingeniería y el desarrollo de pensamiento crítico, el proyecto está sujeto a las siguientes restricciones obligatorias:

- **Cero dependencias de la nube:** Todo el procesamiento, inferencia, análisis de imagen y almacenamiento debe ejecutarse localmente en el teléfono. Queda prohibido el uso de APIs externas de visión o modelos de lenguaje (LLMs) en tiempo de ejecución.
- **Lógica de Ausencia mediante Estructuras de Datos:** Dado que una red neuronal no puede detectar la "nada", el equipo debe diseñar un modelo de Inventario Esperado vs. Inventario Detectado vinculado a puntos de control físicos (mediante códigos QR o etiquetas NFC ubicados en el edificio). La detección de ausencia debe resolverse mediante algoritmos propios de conciliación y estructuras de datos eficientes.
- **Procesamiento Clásico Obligatorio:** Al menos dos (2) de las siguientes validaciones deben implementarse exclusivamente mediante algoritmos matemáticos, geometría computacional o procesamiento clásico de matrices de píxeles (ej. OpenCV / C++ NDK / manipulación de bitmaps):

  a) **Cálculo de obstrucción:** Mediante relación espacial, distancia euclidiana o intersección de áreas (IoU) entre el equipo/salida y objetos obstaculizadores.

  b) **Estado de luz piloto:** Análisis de canales de color (HSV/LAB) e histogramas de luminosidad sobre la región de interés (ROI) de la luz de emergencia.

  c) **Validación de altura de instalación:** Estimación geométrica usando los sensores inerciales del teléfono (acelerómetro/giroscopio) y la proyección en cámara para verificar si un extintor está colgado o tirado en el suelo.
- **Trazabilidad Normativa:** Cada alerta generada debe indicar el hallazgo, su nivel de criticidad y el criterio técnico incumplido (basado en normas como COVENIN 1040 / 810 o NFPA 10 / 101).

## 4. Fases y Entregables Obligatorios

### Fase 1: Levantamiento de Campo y Dataset Propio

- Para la realización de este proyecto se seleccionaron los sectores reales de la institución (piso de aulas de Ingeniería P1, los dos (02) laboratorios de computación, oficina de Coordinación de Pasantías, comedor, Control de Estudios, Cafetín y la biblioteca) se debe levantar un plano lógico con al menos 10 puntos de control.
- Crear un dataset fotográfico propio capturado en el lugar con variaciones reales de iluminación, ángulos y oclusiones simuladas. (No se aceptarán proyectos entrenados únicamente con imágenes descargadas de internet).

### Fase 2: Documento de Decisiones de Ingeniería

- Justificación escrita de la arquitectura de software, estructura de la base de datos local y algoritmos seleccionados.
- **Matriz de Umbrales:** Explicación matemática y experimental de por qué se eligieron ciertos valores límite (ej. umbral de confianza, porcentaje de solapamiento para declarar obstrucción, rangos HSV para detectar luz encendida).
- **Bitácora de Fallos (Mínimo 5 casos):** Documentación con capturas reales de situaciones donde el sistema falló durante las pruebas (falsos positivos o negativos), análisis de la causa raíz y explicación de cómo se corrigió en el código.

**Nota: La documentación de la Fase 1 y Fase 2 debe entregarse el 27-11-2026, sin prórroga.**

### Fase 3: Prototipo Funcional y Reporte Automático

- Aplicación instalable (APK) funcional en modo avión.
- Generación automática de un informe de auditoría en formato (PDF) con evidencia fotográfica anotada (recuadros de detección y zonas de obstrucción), fecha, hora y resumen de cumplimiento por zona.

**Nota: Entrega de la Fase 3 debe entregarse el 04-12-2026, sin prórroga.**

## 5. Rúbrica de Evaluación y Defensa Oral

La evaluación será individual dentro del equipo. Si un integrante no puede explicar o modificar una sección del código que se le asigne durante la defensa, su calificación individual se verá penalizada independientemente del funcionamiento general de la app. Para que un equipo pueda ser evaluado deben estar los dos (02) integrantes presentes. Equipo que se anuncie y no acuda al llamado (pierde la evaluación automáticamente). El tiempo de defensa será de 8 min, por equipo, si se cumple el tiempo y los estudiantes o el estudiante no mostró o no dio respuesta pasará el siguiente equipo en la lista. El orden de selección de los equipos será dado el mismo día de la defensa.

| Criterio de Evaluación | Ponderación | Indicadores de Logro |
| --- | --- | --- |
| Arquitectura y Lógica de Conciliación de Ausencias | 1,5 | El sistema detecta con precisión equipos faltantes cruzando el inventario esperado del nodo contra lo detectado en tiempo real, manejando estados parciales y sin duplicar hallazgos. |
| Algoritmos Propios de Procesamiento Clásico | 2,5 | Implementación limpia y justificada (sin cajas negras) de las reglas de obstrucción geométrica, análisis de luminosidad o validación por sensores. |
| Rigor Experimental (Bitácora y Dataset Real) | 1,5 | Evidencia verificable de pruebas en el campus, dataset propio bien etiquetado y análisis profundo de errores reales y ajustes de umbrales. |
| Calidad Técnica y Operación Offline | 1,5 | Fluidez de la app (FPS estables), manejo adecuado de memoria/cámara, persistencia local robusta y generación correcta del reporte de hallazgos. |
| Defensa Técnica y Prueba en Vivo | 3,0 | Capacidad de cada estudiante para justificar decisiones técnicas y modificar en vivo una regla o umbral en el código ante un cambio de escenario impuesto por el docente. |

## 6. Anexos (imágenes de referencias)

- Figura 1. Gabinete BIE
- Figura 2. Gabinete BIE
- Figura 3. Pulsador de emergencia
- Figura 4. Luces de emergencia
- Figura 5. Pulsador de emergencia
