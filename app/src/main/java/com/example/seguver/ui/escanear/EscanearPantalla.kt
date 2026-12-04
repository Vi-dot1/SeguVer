package com.example.seguver.ui.escanear

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.seguver.datos.PuntoControl
import com.example.seguver.datos.ResultadoInspeccion
import com.example.seguver.datos.bd.MetodoAcceso
import com.example.seguver.ui.BarraSuperior
import com.example.seguver.ui.Colores
import com.example.seguver.ui.Etiqueta
import com.example.seguver.ui.Seccion
import com.example.seguver.ui.Tarjeta
import com.example.seguver.ui.auditoria.AuditoriaViewModel
import com.example.seguver.ui.camara.ConPermisoCamara
import com.example.seguver.ui.camara.VistaCamara
import com.example.seguver.ui.colores
import com.example.seguver.ui.texto

/**
 * Arriba la cámara lee el QR del punto; abajo, los puntos ya guardados (para elegir uno sin escanear)
 * y el botón para crear una zona nueva con su QR.
 */
@Composable
fun EscanearPantalla(
    onVolver: () -> Unit,
    onPuntoElegido: (auditoriaId: Long, codigo: String, metodo: MetodoAcceso) -> Unit,
    onNuevaZona: (auditoriaId: Long) -> Unit,
    auditoriaViewModel: AuditoriaViewModel = viewModel(factory = AuditoriaViewModel.Factory),
    viewModel: EscanearViewModel = viewModel(factory = EscanearViewModel.Factory),
) {
    val auditoria by auditoriaViewModel.auditoria.collectAsStateWithLifecycle()
    val puntos by viewModel.puntos.collectAsStateWithLifecycle()
    val leido by viewModel.leido.collectAsStateWithLifecycle()
    val aviso by viewModel.aviso.collectAsStateWithLifecycle()
    val conflicto by viewModel.conflicto.collectAsStateWithLifecycle()
    val auditoriaId = auditoriaViewModel.auditoriaId

    LaunchedEffect(leido) {
        val codigo = leido ?: return@LaunchedEffect
        viewModel.navegado()
        onPuntoElegido(auditoriaId, codigo, MetodoAcceso.QR)
    }

    conflicto?.let {
        AvisoQrDistinto(it, onUsarQr = viewModel::usarQr, onUsarGuardado = viewModel::usarGuardado, onCancelar = viewModel::cancelarConflicto)
    }

    Scaffold(
        topBar = { BarraSuperior("Escanear punto", "Apunta la cámara al QR del punto de control", onVolver) },
        containerColor = Colores.Fondo,
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
            Box(Modifier.fillMaxWidth().height(280.dp).background(Color.Black), contentAlignment = Alignment.Center) {
                ConPermisoCamara { VistaCamara(onImagen = viewModel::analizar, modifier = Modifier.fillMaxSize()) }
            }
            aviso?.let {
                Text(it, Modifier.padding(horizontal = 20.dp, vertical = 8.dp), fontSize = 14.sp, color = Color(0xFFB42318))
            }
            LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = padding.calculateBottomPadding() + 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    OutlinedButton(
                        onClick = { onNuevaZona(auditoriaId) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) { Text("Nueva zona y su QR") }
                }
                item { Seccion("Puntos guardados · ${puntos.size}") }
                if (puntos.isEmpty()) {
                    item { Text("Todavía no hay puntos: escanea un QR o crea una zona nueva.", color = Colores.TextoSecundario, fontSize = 14.sp) }
                }
                items(puntos, key = { it.codigo }) { punto ->
                    val anterior = auditoria?.puntos?.find { it.codigo == punto.codigo }?.resultado
                    TarjetaPunto(punto, anterior, onClick = { onPuntoElegido(auditoriaId, punto.codigo, MetodoAcceso.CODIGO) })
                }
            }
        }
    }
}

/**
 * El QR escaneado no dice lo mismo que el punto guardado: puede ser un QR viejo que quedó pegado después de editar
 * la zona, o uno nuevo que todavía no se cargó. Se muestran las dos versiones y el auditor decide cuál vale.
 */
@Composable
private fun AvisoQrDistinto(conflicto: Conflicto, onUsarQr: () -> Unit, onUsarGuardado: () -> Unit, onCancelar: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("El QR de ${conflicto.qr.codigo} no coincide con lo guardado") },
        text = {
            Column {
                Text("Este QR dice:", fontWeight = FontWeight.SemiBold)
                Text(resumen(conflicto.qr), Modifier.padding(bottom = 8.dp))
                Text("En la app está guardado:", fontWeight = FontWeight.SemiBold)
                Text(resumen(conflicto.guardado), Modifier.padding(bottom = 8.dp))
                Text("Si editaste la zona hace poco, este QR puede ser el viejo: usa lo guardado y reemplaza el QR impreso.")
            }
        },
        confirmButton = { TextButton(onClick = onUsarGuardado) { Text("Usar lo guardado") } },
        dismissButton = { TextButton(onClick = onUsarQr) { Text("Actualizar con el QR") } },
    )
}

private fun resumen(punto: PuntoControl): String =
    "${punto.nombre} · ${punto.ubicacion}\n" + punto.equipos.joinToString("\n") { "• ${it.texto()}" }

/** anterior: el resultado si el punto ya se inspeccionó en esta auditoría. */
@Composable
private fun TarjetaPunto(punto: PuntoControl, anterior: ResultadoInspeccion?, onClick: () -> Unit) {
    Tarjeta(Modifier.fillMaxWidth(), onClick = onClick) {
        Text("${punto.codigo} · ${punto.nombre}", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text("${punto.ubicacion} · se espera:", fontSize = 13.sp, color = Colores.TextoSecundario)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (equipo in punto.equipos) {
                Etiqueta(equipo.texto(), Color(0xFFF3F4F6), Colores.Texto)
            }
        }
        if (anterior != null) {
            val c = anterior.colores()
            Text("Ya inspeccionado: ${anterior.texto()}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = c.texto)
        }
    }
}
