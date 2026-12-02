package com.example.seguver.ui.escanear

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.seguver.datos.PuntoControl
import com.example.seguver.datos.PuntosDemo
import com.example.seguver.datos.ResultadoInspeccion
import com.example.seguver.ui.BarraSuperior
import com.example.seguver.ui.Colores
import com.example.seguver.ui.Etiqueta
import com.example.seguver.ui.Tarjeta
import com.example.seguver.ui.auditoria.AuditoriaViewModel
import com.example.seguver.ui.colores
import com.example.seguver.ui.texto

/**
 * Reemplaza al escaneo del QR mientras no esté `leerPunto`: muestra los puntos de ejemplo y lo que se espera en cada uno.
 * Cuando esté el lector, esta pantalla muestra la cámara y el punto sale del QR.
 */
@Composable
fun ElegirPuntoPantalla(
    onVolver: () -> Unit,
    onPuntoElegido: (auditoriaId: Long, codigo: String) -> Unit,
    viewModel: AuditoriaViewModel = viewModel(factory = AuditoriaViewModel.Factory),
) {
    val auditoria by viewModel.auditoria.collectAsStateWithLifecycle()
    Scaffold(
        topBar = { BarraSuperior("Elegir punto de control", "La lectura del QR todavía no está conectada", onVolver) },
        containerColor = Colores.Fondo,
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = padding.calculateTopPadding() + 16.dp, bottom = padding.calculateBottomPadding() + 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(PuntosDemo.lista, key = { it.codigo }) { punto ->
                val anterior = auditoria?.puntos?.find { it.punto.codigo == punto.codigo }?.conciliacion?.resultado
                TarjetaPunto(punto, anterior, onClick = { onPuntoElegido(viewModel.auditoriaId, punto.codigo) })
            }
        }
    }
}

/** anterior: el resultado si el punto ya se inspeccionó en esta auditoría. */
@Composable
private fun TarjetaPunto(punto: PuntoControl, anterior: ResultadoInspeccion?, onClick: () -> Unit) {
    Tarjeta(Modifier.fillMaxWidth(), onClick = onClick) {
        Text("${punto.codigo} · ${punto.nombre}", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text("Se espera en este punto:", fontSize = 13.sp, color = Colores.TextoSecundario)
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
