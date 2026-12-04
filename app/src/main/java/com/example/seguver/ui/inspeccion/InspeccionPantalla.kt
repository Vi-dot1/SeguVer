package com.example.seguver.ui.inspeccion

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageProxy
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.seguver.procesamiento.Alejamiento
import com.example.seguver.ui.BarraSuperior
import com.example.seguver.ui.Colores
import com.example.seguver.ui.Etiqueta
import com.example.seguver.ui.camara.CapaDetecciones
import com.example.seguver.ui.camara.ConPermisoCamara
import com.example.seguver.ui.camara.EnCamaraAhora
import com.example.seguver.ui.camara.VistaCamara
import com.example.seguver.ui.colores
import com.example.seguver.ui.nombre
import com.example.seguver.ui.texto
import kotlin.math.roundToInt

/** La inspección de un punto: la cámara con los recuadros en vivo y, al terminar, el resultado del punto. */
@Composable
fun InspeccionPantalla(
    onVolver: () -> Unit,
    onGuardado: () -> Unit,
    viewModel: InspeccionViewModel = viewModel(factory = InspeccionViewModel.Factory),
) {
    val cargado by viewModel.estado.collectAsStateWithLifecycle()
    val errorCarga by viewModel.errorCarga.collectAsStateWithLifecycle()
    val estado = cargado ?: return Cargando(errorCarga, onVolver)
    var confirmarSalida by remember { mutableStateOf(false) }
    // Aquí y no dentro de Camara: Camara sale de la pantalla al ver el resultado, y al volver preguntaba otra vez.
    var permisoPasosPedido by rememberSaveable { mutableStateOf(false) }
    val salir = { if (estado.capturas.isEmpty()) onVolver() else confirmarSalida = true }

    LaunchedEffect(estado.guardado) {
        if (estado.guardado) onGuardado()
    }
    BackHandler(enabled = estado.viendoResultado) { viewModel.volverACamara() }
    BackHandler(enabled = !estado.viendoResultado && estado.capturas.isNotEmpty()) { confirmarSalida = true }

    if (estado.viendoResultado) {
        ResultadoPuntoPantalla(estado, onTomarOtra = viewModel::volverACamara, onGuardar = viewModel::guardar)
    } else {
        Camara(
            estado,
            onImagen = viewModel::analizar,
            onCapturar = viewModel::capturar,
            onTerminar = viewModel::verResultado,
            onVolver = salir,
            pedirPermisoPasos = !permisoPasosPedido,
            onPermisoPasosPedido = { permisoPasosPedido = true },
            onPermisoPasos = viewModel::iniciarSeguimiento,
        )
    }
    if (confirmarSalida) {
        AlertDialog(
            onDismissRequest = { confirmarSalida = false },
            title = { Text("¿Salir sin guardar?") },
            text = { Text("Se descartará el resultado de las ${estado.capturas.size} fotos de este punto.") },
            confirmButton = { TextButton(onClick = { confirmarSalida = false; onVolver() }) { Text("Salir") } },
            dismissButton = { TextButton(onClick = { confirmarSalida = false }) { Text("Seguir inspeccionando") } },
        )
    }
}

@Composable
private fun Camara(
    estado: EstadoInspeccion,
    onImagen: (ImageProxy) -> Unit,
    onCapturar: () -> Unit,
    onTerminar: () -> Unit,
    onVolver: () -> Unit,
    pedirPermisoPasos: Boolean,
    onPermisoPasosPedido: () -> Unit,
    onPermisoPasos: () -> Unit,
) {
    val fotos = estado.capturas.size
    Scaffold(
        topBar = {
            BarraSuperior("${estado.punto.codigo} · ${estado.punto.nombre}", "$fotos fotos tomadas", onVolver, oscura = true)
        },
        containerColor = Colores.Oscuro,
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp).clip(RoundedCornerShape(16.dp)).background(Color.Black)) {
                ConPermisoCamara {
                    // Después del de cámara: dos pedidos de permiso a la vez hacen que Android muestre solo uno.
                    PedirPermisoPasos(pedirPermisoPasos, onPermisoPasosPedido, onPermisoPasos)
                    VistaCamara(onImagen, Modifier.fillMaxSize())
                    estado.cuadro?.let { CapaDetecciones(it.foto.width, it.foto.height, it.elementos, Modifier.fillMaxSize()) }
                }
                val aviso = estado.error ?: if (!estado.modeloListo) "Cargando modelo…" else null
                if (aviso != null) {
                    Text(aviso, color = Color.White, modifier = Modifier.align(Alignment.TopCenter).background(Color(0xAA000000)).padding(8.dp))
                }
                avisoAlejamiento(estado)?.let {
                    Text(
                        it,
                        color = Color.Black,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp)
                            .background(Color(0xFFFFC53D), RoundedCornerShape(8.dp)).padding(10.dp),
                    )
                }
            }
            PanelResultado(estado, onCapturar, onTerminar)
        }
    }
}

/** Esperado contra detectado con las fotos tomadas hasta ahora. */
@Composable
private fun PanelResultado(estado: EstadoInspeccion, onCapturar: () -> Unit, onTerminar: () -> Unit) {
    Column(
        Modifier.padding(top = 12.dp, start = 12.dp, end = 12.dp)
            .background(Color.White, RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
            .navigationBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val conciliacion = estado.conciliacion
        Row(verticalAlignment = Alignment.CenterVertically) {
            val titulo = if (conciliacion == null) "Toma la primera foto del punto" else "Resultado con las ${estado.capturas.size} fotos"
            Text(titulo, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Colores.TextoSecundario, modifier = Modifier.weight(1f))
            if (conciliacion != null) {
                val c = conciliacion.resultado.colores()
                Etiqueta(conciliacion.resultado.texto(), c.fondo, c.texto)
            }
        }
        if (conciliacion == null) {
            for (equipo in estado.punto.equipos) Text("Se espera: ${equipo.texto()}", fontSize = 14.sp)
        }
        for (fila in estado.filas) FilaEsperado(fila)
        estado.cuadro?.let {
            EnCamaraAhora(it.elementos, Colores.Texto, Modifier.fillMaxWidth().background(Colores.Fondo, RoundedCornerShape(10.dp)).padding(10.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
            Button(
                onClick = onCapturar,
                enabled = estado.cuadro != null && !estado.capturando,
                modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                shape = RoundedCornerShape(14.dp),
            ) { Text("Capturar", fontSize = 16.sp) }
            OutlinedButton(
                onClick = onTerminar,
                enabled = conciliacion != null,
                modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                shape = RoundedCornerShape(14.dp),
            ) { Text("Terminar punto", fontSize = 15.sp) }
        }
    }
}

/** "✓ Extintor · 1 de 1" o "✗ Pulsador · 0 de 1  ALARMA_AUSENTE": el ícono acompaña al texto, no lo reemplaza. */
@Composable
fun FilaEsperado(fila: FilaEquipo) {
    val ok = fila.hallazgos.isEmpty()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(if (ok) "✓" else "✗", fontWeight = FontWeight.Bold, color = if (ok) Color(0xFF138A47) else Color(0xFFB42318))
        Text("${fila.equipo.categoria.nombre()} · ${fila.detectados} de ${fila.equipo.cantidad}", fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(
            if (ok) "sin hallazgos" else fila.hallazgos.joinToString(", ") { it.regla.name },
            fontSize = 12.sp,
            fontWeight = if (ok) FontWeight.Normal else FontWeight.SemiBold,
            color = if (ok) Colores.TextoSecundario else Color(0xFF9B1C12),
        )
    }
}

/**
 * El texto del aviso del PDR, o null si sigue en el punto. No impide capturar: el PDR puede equivocarse por unos metros.
 * Qué hacer depende de si hay fotos: sin fotos «Terminar punto» está desactivado, así que se indica volver con ←.
 */
private fun avisoAlejamiento(estado: EstadoInspeccion): String? {
    val codigo = estado.punto.codigo
    val dondeEstas = when (estado.alejamiento) {
        Alejamiento.EN_EL_PUNTO -> return null
        Alejamiento.LEJOS -> "Te alejaste unos ${estado.distanciaM.roundToInt()} m de $codigo."
        Alejamiento.OTRO_PISO -> "Cambiaste de piso: ya no estás en $codigo."
    }
    val queHacer = if (estado.capturas.isEmpty()) {
        "Si estás en otro punto, vuelve con ← y escanea su QR."
    } else {
        "Si estás en otro punto, toca «Terminar punto» para guardar este y luego escanea el QR del nuevo."
    }
    return "$dondeEstas $queHacer"
}

/**
 * Pide el permiso de actividad física (sensor de pasos del PDR), solo si `pedir` (una vez por inspección).
 * Si se niega, la inspección sigue sin el aviso.
 */
@Composable
private fun PedirPermisoPasos(pedir: Boolean, onPedido: () -> Unit, onConcedido: () -> Unit) {
    val context = LocalContext.current
    val lanzador = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) onConcedido() }
    LaunchedEffect(Unit) {
        // Antes de Android 10 el sensor de pasos no necesitaba permiso.
        val concedido = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED
        if (concedido) {
            onConcedido()
        } else if (pedir) {
            onPedido()
            lanzador.launch(Manifest.permission.ACTIVITY_RECOGNITION)
        }
    }
}

/** Mientras se lee el punto del catálogo, o si no está (error ≠ null). */
@Composable
private fun Cargando(error: String?, onVolver: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Color.Black).padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(error ?: "Cargando el punto…", color = Color.White)
        if (error != null) Button(onClick = onVolver, modifier = Modifier.padding(top = 16.dp)) { Text("Volver") }
    }
}
