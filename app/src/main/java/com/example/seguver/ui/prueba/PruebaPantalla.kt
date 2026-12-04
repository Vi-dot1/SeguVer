package com.example.seguver.ui.prueba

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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.seguver.conciliacion.ResultadoConciliacion
import com.example.seguver.datos.ResultadoInspeccion
import com.example.seguver.ui.camara.CapaDetecciones
import com.example.seguver.ui.camara.ConPermisoCamara
import com.example.seguver.ui.camara.EnCamaraAhora
import com.example.seguver.ui.camara.VistaCamara

/**
 * Pantalla para probar el modelo y el procesamiento con la cámara: dibuja lo que detecta y los
 * números de cada validación. Congelar detiene el análisis y muestra la última foto analizada.
 */
@Composable
fun PruebaPantalla(viewModel: PruebaViewModel = viewModel(factory = PruebaViewModel.Factory)) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).background(Color.Black)) {
            ConPermisoCamara {
                // La cámara queda siempre montada; al congelar, la foto analizada se dibuja encima.
                VistaCamara(onImagen = viewModel::analizar, modifier = Modifier.fillMaxSize())
                val cuadro = estado.resultado?.cuadro
                if (estado.congelado && cuadro != null) {
                    Image(
                        bitmap = cuadro.foto.asImageBitmap(),
                        contentDescription = "Última foto analizada",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().background(Color.Black),
                    )
                }
                if (cuadro != null) {
                    CapaDetecciones(cuadro.foto.width, cuadro.foto.height, cuadro.elementos, Modifier.fillMaxSize())
                }
                PanelEstado(
                    estado = estado,
                    onCongelar = viewModel::alternarCongelado,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}

@Composable
private fun PanelEstado(estado: EstadoPrueba, onCongelar: () -> Unit, modifier: Modifier) {
    val texto = when {
        estado.error != null -> estado.error
        !estado.modeloListo -> "Cargando modelo…"
        estado.resultado == null -> "Apunta a un equipo"
        else -> "${estado.resultado.cuadro.elementos.size} detecciones · ${estado.resultado.cuadro.msInferencia} ms por foto"
    }
    Column(modifier.fillMaxWidth().background(Color(0xCC000000)).padding(12.dp)) {
        estado.resultado?.let {
            EnCamaraAhora(it.cuadro.elementos, Color.White, Modifier.padding(bottom = 8.dp))
            ConciliacionPrueba(it.conciliacion)
        }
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
