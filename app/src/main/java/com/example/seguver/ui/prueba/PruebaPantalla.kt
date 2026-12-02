package com.example.seguver.ui.prueba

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
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.seguver.conciliacion.ResultadoConciliacion
import com.example.seguver.datos.ResultadoInspeccion
import com.example.seguver.procesamiento.ElementoEvaluado
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Pantalla para probar el modelo y el procesamiento con la cámara: dibuja lo que detecta y los
 * números de cada validación. Congelar detiene el análisis y muestra la última foto analizada.
 */
@Composable
fun PruebaPantalla(viewModel: PruebaViewModel = viewModel(factory = PruebaViewModel.Factory)) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var hayPermiso by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context,
                Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val pedirPermiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hayPermiso = it }
    LaunchedEffect(Unit) {
        if (!hayPermiso) pedirPermiso.launch(Manifest.permission.CAMERA)
    }

    Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).background(Color.Black)) {
            if (!hayPermiso) {
                SinPermiso(onPedir = { pedirPermiso.launch(Manifest.permission.CAMERA) })
                return@Box
            }
            // La cámara queda siempre montada; al congelar, la foto analizada se dibuja encima.
            VistaCamara(onImagen = viewModel::analizar)
            val resultado = estado.resultado
            if (estado.congelado && resultado != null) {
                Image(
                    bitmap = resultado.foto.asImageBitmap(),
                    contentDescription = "Última foto analizada",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().background(Color.Black),
                )
            }
            if (resultado != null) {
                CapaDetecciones(resultado, Modifier.fillMaxSize())
            }
            PanelEstado(
                estado = estado,
                onCongelar = viewModel::alternarCongelado,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun SinPermiso(onPedir: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("SeguVer necesita la cámara para detectar los equipos.", color = Color.White)
        Button(onClick = onPedir, modifier = Modifier.padding(top = 16.dp)) { Text("Dar permiso") }
    }
}

/** Vista previa de CameraX y análisis de cada cuadro en un hilo propio. */
@Composable
private fun VistaCamara(onImagen: (ImageProxy) -> Unit) {
    val context = LocalContext.current
    val dueno = LocalLifecycleOwner.current
    val hiloAnalisis = remember { Executors.newSingleThreadExecutor() }
    DisposableEffect(Unit) {
        onDispose {
            val futuro = ProcessCameraProvider.getInstance(context)
            futuro.addListener({
                futuro.get().unbindAll()
                hiloAnalisis.shutdown()
            }, ContextCompat.getMainExecutor(context))
        }
    }
    AndroidView(
        factory = { ctx ->
            // FIT_CENTER muestra el cuadro entero, igual que la foto congelada: así los recuadros calzan en ambos modos.
            val vista = PreviewView(ctx).apply { scaleType = PreviewView.ScaleType.FIT_CENTER }
            val futuro = ProcessCameraProvider.getInstance(ctx)
            futuro.addListener({
                // Mismo formato 4:3 en la vista previa y en el análisis, para que los recuadros coincidan.
                val formato = ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .build()
                val vistaPrevia = Preview.Builder().setResolutionSelector(formato).build()
                vistaPrevia.setSurfaceProvider(vista.surfaceProvider)
                val analisis = ImageAnalysis.Builder()
                    .setResolutionSelector(formato)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .build()
                analisis.setAnalyzer(hiloAnalisis, onImagen)
                val proveedor = futuro.get()
                proveedor.unbindAll()
                proveedor.bindToLifecycle(dueno, CameraSelector.DEFAULT_BACK_CAMERA, vistaPrevia, analisis)
            }, ContextCompat.getMainExecutor(ctx))
            vista
        },
        modifier = Modifier.fillMaxSize(),
    )
}

/** Dibuja cada detección sobre la imagen, escalada igual que la vista previa (encajada y centrada). */
@Composable
private fun CapaDetecciones(resultado: ResultadoPrueba, modifier: Modifier) {
    Canvas(modifier) {
        val foto = resultado.foto
        val escala = minOf(size.width / foto.width, size.height / foto.height)
        val dx = (size.width - foto.width * escala) / 2
        val dy = (size.height - foto.height * escala) / 2
        val pincel = Paint().apply {
            textSize = 14.sp.toPx()
            typeface = Typeface.DEFAULT_BOLD
            isAntiAlias = true
        }
        for (elemento in resultado.elementos) {
            val r = elemento.deteccion.recuadro
            val esquina = Offset(dx + r.x1.toFloat() * escala, dy + r.y1.toFloat() * escala)
            val color = colorDe(elemento)
            drawRect(
                color = color,
                topLeft = esquina,
                size = Size(r.ancho.toFloat() * escala, r.alto.toFloat() * escala),
                style = Stroke(width = 3.dp.toPx()),
            )
            pincel.color = color.toArgb()
            pincel.setShadowLayer(4f, 0f, 0f, android.graphics.Color.BLACK)
            drawContext.canvas.nativeCanvas.drawText(etiquetaDe(elemento), esquina.x, esquina.y - 6.dp.toPx(), pincel)
        }
    }
}

/** Rojo: algún incumplimiento. Verde: equipo que pasa. Amarillo: se muestra pero no se evalúa (obstáculos, letreros). */
private fun colorDe(e: ElementoEvaluado): Color = when {
    e.obstruido || e.pilotoEncendido == false || e.senalizado == false -> Color(0xFFFF5252)
    e.deteccion.clase.categoria != null -> Color(0xFF69F0AE)
    else -> Color(0xFFFFD740)
}

/** Ejemplos: "EXTINTOR 0.92 · vis 0.88 · LIBRE · con señal", "LUZ_EMERGENCIA 0.81 · LIBRE · piloto 0.07 ENCENDIDO". */
private fun etiquetaDe(e: ElementoEvaluado): String {
    val partes = mutableListOf("${e.deteccion.clase.name} ${dos(e.deteccion.confianza.toDouble())}")
    e.visibilidad?.let { partes += "vis ${dos(it)}" }
    if (e.deteccion.clase.categoria != null) partes += if (e.obstruido) "OBSTRUIDO" else "LIBRE"
    e.fraccionPiloto?.let { partes += "piloto ${dos(it)} ${if (e.pilotoEncendido == true) "ENCENDIDO" else "APAGADO"}" }
    e.senalizado?.let { partes += if (it) "con señal" else "SIN SEÑAL" }
    return partes.joinToString(" · ")
}

private fun dos(valor: Double) = String.format(Locale.US, "%.2f", valor)

@Composable
private fun PanelEstado(estado: EstadoPrueba, onCongelar: () -> Unit, modifier: Modifier) {
    val texto = when {
        estado.error != null -> estado.error
        !estado.modeloListo -> "Cargando modelo…"
        estado.resultado == null -> "Apunta a un equipo"
        else -> "${estado.resultado.elementos.size} detecciones · ${estado.resultado.msInferencia} ms por foto"
    }
    Column(modifier.fillMaxWidth().background(Color(0xCC000000)).padding(12.dp)) {
        estado.resultado?.let { ConciliacionPrueba(it.conciliacion) }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(texto, color = Color.White, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Button(onClick = onCongelar, enabled = estado.resultado != null) {
                Text(if (estado.congelado) "Seguir" else "Congelar")
            }
        }
    }
}

/** Resultado del punto contra el inventario de prueba y un renglón por hallazgo, con su norma y criticidad. */
@Composable
private fun ConciliacionPrueba(conciliacion: ResultadoConciliacion) {
    val color = when (conciliacion.resultado) {
        ResultadoInspeccion.CONFORME -> Color(0xFF69F0AE)
        ResultadoInspeccion.PARCIAL -> Color(0xFFFFD740)
        ResultadoInspeccion.NO_CONFORME -> Color(0xFFFF5252)
    }
    Text(conciliacion.resultado.name, color = color, style = MaterialTheme.typography.titleMedium)
    for (h in conciliacion.hallazgos) {
        Text(
            "${h.regla.name} · ${h.regla.criticidad} · ${h.regla.norma}",
            color = Color.White,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
