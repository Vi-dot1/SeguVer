package com.example.seguver.ui.camara

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Paint
import android.graphics.Typeface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.UseCase
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.seguver.procesamiento.ElementoEvaluado
import com.example.seguver.procesamiento.Umbrales
import com.example.seguver.ui.nombre
import com.google.common.util.concurrent.ListenableFuture
import java.util.Locale
import java.util.concurrent.Executors

/** Pide el permiso de cámara la primera vez y muestra `contenido` solo cuando está concedido. */
@Composable
fun ConPermisoCamara(contenido: @Composable () -> Unit) {
    val context = LocalContext.current
    var hayPermiso by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val pedirPermiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hayPermiso = it }
    LaunchedEffect(Unit) {
        if (!hayPermiso) pedirPermiso.launch(Manifest.permission.CAMERA)
    }
    if (hayPermiso) {
        contenido()
        return
    }
    Column(
        Modifier.fillMaxSize().background(Color.Black).padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("SeguVer necesita la cámara para detectar los equipos.", color = Color.White, textAlign = TextAlign.Center)
        Button(onClick = { pedirPermiso.launch(Manifest.permission.CAMERA) }, modifier = Modifier.padding(top = 16.dp)) {
            Text("Dar permiso")
        }
    }
}

/**
 * Vista previa de CameraX y análisis de cada cuadro en un hilo propio.
 *
 * analisisGrande: pide cuadros de 1280×960 en vez de los 640×480 que CameraX da por defecto. Lo usa el escáner:
 * nuestros QR llevan ~200 caracteres (módulos chicos) y a 640×480 solo se leían ocupando más del 60 % del ancho.
 *
 * La inspección no lo necesita: el modelo achica todo a 512 y un cuadro más grande solo agregaría lag.
 */
@Composable
fun VistaCamara(onImagen: (ImageProxy) -> Unit, modifier: Modifier = Modifier, analisisGrande: Boolean = false) {

    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current

    // Hilo para analisis de imagenes
    val hiloAnalisis = remember { Executors.newSingleThreadExecutor() }

    // Los casos de uso de ESTA vista. Al salir se desconectan solo estos: con unbindAll(), al pasar de «Escanear»
    // a la inspección la pantalla vieja se cerraba después de que la nueva conectara su cámara y la apagaba.
    val casos = remember { mutableListOf<UseCase>() }

    DisposableEffect(Unit) {
        onDispose {
            val futuro = ProcessCameraProvider.getInstance(context)
            futuro.addListener({
                futuro.get().unbind(*casos.toTypedArray())
                hiloAnalisis.shutdown()
            }, ContextCompat.getMainExecutor(context))
        }
    }

    // Un View, el cual se le asigna un feed de la camara
    AndroidView(
        factory = { ctx ->
            // Nota: FIT_CENTER muestra el cuadro entero, igual que la foto congelada:
            // así los recuadros calzan en ambos modos.
            val vista: PreviewView = PreviewView(ctx).apply { scaleType = PreviewView.ScaleType.FIT_CENTER }

            // Obtiene acceso a la camara,
            // se devuelve como un futuro para evitar bloqueos
            val futuro:ListenableFuture<ProcessCameraProvider> = ProcessCameraProvider.getInstance(ctx)
            futuro.addListener( {

                // Crea un ResolutionSelector, usado para establecer la resolucion de la camara
                // Nota: se usa 4:3 en la vista previa y en el análisis, para que los recuadros coincidan.
                val formato = ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .build()

                // Preview, donde mandaremos el feed de imagen de la camara
                val vistaPrevia = Preview.Builder().setResolutionSelector(formato).build()
                vistaPrevia.setSurfaceProvider(vista.surfaceProvider) //


                // TODO: Revisar mejor Strategy Pattern
                // Cambia el resolution selector del analisis si se analizan imagenes de mayor tamaño
                val formatoAnalisis = if (!analisisGrande) formato else ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            TAMANO_ANALISIS_QR,
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                        )
                    )
                    .build()

                // Analizador de imagen, crea un feed de imagenes para poder procesarlas
                // en esto se usan todos los componentes definidos arriba como configuraciones
                val analisis = ImageAnalysis.Builder()
                    .setResolutionSelector(formatoAnalisis)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .build()
                // le pasamos el hilo de ejecucion y la funcion para analizar (onImage)
                analisis.setAnalyzer(hiloAnalisis, onImagen)


                // La pantalla que abre se queda con la cámara
                // aunque la anterior todavía no se haya cerrado.
                val proveedor = futuro.get()
                proveedor.unbindAll()
                proveedor.bindToLifecycle(
                    owner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    vistaPrevia, analisis
                )
                casos += listOf(vistaPrevia, analisis)
            },
                ContextCompat.getMainExecutor(ctx))
            vista
        },
        modifier = modifier,
    )
}

/**
 * Dibuja cada detección escalada igual que la imagen debajo (encajada y centrada). anchoFoto y altoFoto son
 * los de la foto original, porque los recuadros están en sus píxeles aunque se muestre una miniatura.
 */
@Composable
fun CapaDetecciones(
    anchoFoto: Int,
    altoFoto: Int,
    elementos: List<ElementoEvaluado>,
    modifier: Modifier = Modifier,
    conEtiquetas: Boolean = true,
) {
    Canvas(modifier) {
        val escala = minOf(size.width / anchoFoto, size.height / altoFoto)
        val dx = (size.width - anchoFoto * escala) / 2
        val dy = (size.height - altoFoto * escala) / 2
        val pincel = Paint().apply {
            textSize = 14.sp.toPx()
            typeface = Typeface.DEFAULT_BOLD
            isAntiAlias = true
        }
        for (elemento in elementos) {
            val r = elemento.deteccion.recuadro
            val esquina = Offset(dx + r.x1.toFloat() * escala, dy + r.y1.toFloat() * escala)
            val color = colorDe(elemento)
            drawRect(
                color = color,
                topLeft = esquina,
                size = Size(r.ancho.toFloat() * escala, r.alto.toFloat() * escala),
                style = Stroke(width = 3.dp.toPx()),
            )
            if (!conEtiquetas) continue
            pincel.color = color.toArgb()
            pincel.setShadowLayer(4f, 0f, 0f, android.graphics.Color.BLACK)
            drawContext.canvas.nativeCanvas.drawText(etiquetaDe(elemento), esquina.x, esquina.y - 6.dp.toPx(), pincel)
        }
    }
}

/**
 * Lo mismo que dicen las etiquetas de los recuadros, pero en una lista legible debajo de la cámara:
 * un renglón por equipo, con cada medida al lado del umbral contra el que se comparó.
 */
@Composable
fun EnCamaraAhora(elementos: List<ElementoEvaluado>, colorTexto: Color, modifier: Modifier = Modifier) {
    val equipos = elementos.filter { it.deteccion.clase.categoria != null }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("En cámara ahora", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colorTexto.copy(alpha = 0.7f))
        if (equipos.isEmpty()) Text("Ningún equipo a la vista", fontSize = 13.sp, color = colorTexto)
        for (e in equipos) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Canvas(Modifier.size(10.dp)) { drawCircle(colorDe(e)) }
                Text(detalleDe(e), fontSize = 13.sp, color = colorTexto)
            }
        }
    }
}

/** Ejemplo: "Luz de emergencia 81 % · Libre · Piloto ENCENDIDO (0.006 ≥ 0.001)". */
private fun detalleDe(e: ElementoEvaluado): String {
    val categoria = checkNotNull(e.deteccion.clase.categoria)
    val partes = mutableListOf("${categoria.nombre()} ${(e.deteccion.confianza * 100).toInt()} %")
    val vis = e.visibilidad?.let { " (vis ${dos(it)}, mín ${dos(Umbrales.VISIBILIDAD_MIN)})" } ?: ""
    partes += (if (e.obstruido) "OBSTRUIDO" else "Libre") + vis
    if (e.fraccionPiloto != null) partes += "Piloto ${textoPiloto(e)}"
    e.senalizado?.let { partes += if (it) "Con señal" else "SIN SEÑAL" }
    return partes.joinToString(" · ")
}

// Tres decimales: el piloto encendido mide ~0.006 y con dos decimales no se distinguía del apagado (0.00).
private fun textoPiloto(e: ElementoEvaluado): String {
    val fraccion = e.fraccionPiloto ?: return ""
    val encendido = e.pilotoEncendido == true
    val signo = if (encendido) "≥" else "<"
    return "${if (encendido) "ENCENDIDO" else "APAGADO"} (${tres(fraccion)} $signo ${tres(Umbrales.PILOTO_FRACCION_MIN)})"
}

/** Rojo: algún incumplimiento. Verde: equipo que pasa. Amarillo: se muestra pero no se evalúa (obstáculos, letreros). */
private fun colorDe(e: ElementoEvaluado): Color = when {
    e.incumple -> Color(0xFFFF5252)
    e.deteccion.clase.categoria != null -> Color(0xFF69F0AE)
    else -> Color(0xFFFFD740)
}

/** Ejemplos: "EXTINTOR 0.92 · vis 0.88 · LIBRE · con señal", "LUZ_EMERGENCIA 0.81 · LIBRE · piloto ENCENDIDO (0.006 ≥ 0.001)". */
private fun etiquetaDe(e: ElementoEvaluado): String {
    val partes = mutableListOf("${e.deteccion.clase.name} ${dos(e.deteccion.confianza.toDouble())}")
    e.visibilidad?.let { partes += "vis ${dos(it)}" }
    if (e.deteccion.clase.categoria != null) partes += if (e.obstruido) "OBSTRUIDO" else "LIBRE"
    if (e.fraccionPiloto != null) partes += "piloto ${textoPiloto(e)}"
    e.senalizado?.let { partes += if (it) "con señal" else "SIN SEÑAL" }
    return partes.joinToString(" · ")
}

private fun dos(valor: Double) = String.format(Locale.US, "%.2f", valor)

private fun tres(valor: Double) = String.format(Locale.US, "%.3f", valor)

private val TAMANO_ANALISIS_QR = android.util.Size(1280, 960)
