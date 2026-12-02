package com.example.seguver.ui.auditoria

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.seguver.datos.Auditoria
import com.example.seguver.datos.InspeccionPunto
import com.example.seguver.datos.ResultadoInspeccion
import com.example.seguver.ui.BarraSuperior
import com.example.seguver.ui.Colores
import com.example.seguver.ui.Seccion
import com.example.seguver.ui.Tarjeta
import com.example.seguver.ui.colores
import com.example.seguver.ui.fecha
import com.example.seguver.ui.hora
import com.example.seguver.ui.texto

@Composable
fun AuditoriaPantalla(
    onVolver: () -> Unit,
    onElegirPunto: (Long) -> Unit,
    viewModel: AuditoriaViewModel = viewModel(factory = AuditoriaViewModel.Factory),
) {
    val auditoria by viewModel.auditoria.collectAsStateWithLifecycle()
    var confirmarCierre by remember { mutableStateOf(false) }
    val actual = auditoria
    Scaffold(
        topBar = {
            BarraSuperior(
                titulo = actual?.let { "Auditoría ${fecha(it.inicio)}" } ?: "Auditoría",
                detalle = actual?.let { "${it.puntos.size} puntos revisados · desde las ${hora(it.inicio)}" },
                onVolver = onVolver,
            )
        },
        bottomBar = {
            if (actual != null && !actual.cerrada) {
                Botones(onElegirPunto = { onElegirPunto(actual.id) }, onCerrar = { confirmarCierre = true })
            }
        },
        containerColor = Colores.Fondo,
    ) { padding ->
        if (actual == null) return@Scaffold
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = padding.calculateTopPadding() + 16.dp, bottom = padding.calculateBottomPadding() + 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { Contadores(actual) }
            item { Seccion("Puntos revisados", Modifier.padding(top = 8.dp)) }
            items(actual.puntos.sortedByDescending { it.hora }, key = { it.punto.codigo }) { TarjetaPunto(it) }
            item {
                val texto = when {
                    actual.cerrada -> "Auditoría cerrada: ya no se pueden agregar puntos."
                    actual.puntos.isEmpty() -> "Todavía no hay puntos. Elige el primero con el botón de abajo."
                    else -> "Volver a inspeccionar un punto reemplaza su resultado."
                }
                Text(texto, fontSize = 13.sp, color = Colores.TextoSecundario, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
    if (confirmarCierre) {
        AlertDialog(
            onDismissRequest = { confirmarCierre = false },
            title = { Text("¿Cerrar la auditoría?") },
            text = { Text("Después de cerrarla ya no se podrán agregar ni repetir puntos.") },
            confirmButton = {
                TextButton(onClick = { viewModel.cerrar(); confirmarCierre = false }) { Text("Cerrar auditoría") }
            },
            dismissButton = { TextButton(onClick = { confirmarCierre = false }) { Text("Seguir revisando") } },
        )
    }
}

@Composable
private fun Contadores(auditoria: Auditoria) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (resultado in ResultadoInspeccion.entries) {
            val c = resultado.colores()
            Column(
                Modifier.weight(1f).background(c.fondo, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text("${auditoria.cuantos(resultado)}", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = c.texto)
                Text(resultado.texto().lowercase().replaceFirstChar { it.uppercase() }, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = c.texto)
            }
        }
    }
}

@Composable
private fun TarjetaPunto(inspeccion: InspeccionPunto) {
    val resultado = inspeccion.conciliacion.resultado
    val c = resultado.colores()
    val hallazgos = inspeccion.conciliacion.hallazgos
    val detalle = if (hallazgos.isEmpty()) "Sin hallazgos" else hallazgos.joinToString(", ") { it.regla.name }
    Tarjeta(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(12.dp).background(c.fuerte, CircleShape))
            Column(Modifier.weight(1f)) {
                Text("${inspeccion.punto.codigo} · ${inspeccion.punto.nombre}", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text("$detalle · ${hora(inspeccion.hora)}", fontSize = 13.sp, color = Colores.TextoSecundario)
            }
            Text(resultado.texto(), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = c.texto)
        }
    }
}

@Composable
private fun Botones(onElegirPunto: () -> Unit, onCerrar: () -> Unit) {
    Column(
        Modifier.background(Color.White).navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Button(onClick = onElegirPunto, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(14.dp)) {
            Text("Inspeccionar punto", fontSize = 16.sp)
        }
        OutlinedButton(onClick = onCerrar, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(14.dp)) {
            Text("Cerrar auditoría", fontSize = 15.sp, color = Colores.Texto)
        }
    }
}
