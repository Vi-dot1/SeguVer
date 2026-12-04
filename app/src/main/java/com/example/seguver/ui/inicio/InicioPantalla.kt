package com.example.seguver.ui.inicio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.seguver.datos.Auditoria
import com.example.seguver.datos.ResultadoInspeccion
import com.example.seguver.ui.Colores
import com.example.seguver.ui.Etiqueta
import com.example.seguver.ui.Seccion
import com.example.seguver.ui.Tarjeta
import com.example.seguver.ui.fecha
import com.example.seguver.ui.hora

@Composable
fun InicioPantalla(
    onAbrirAuditoria: (Long) -> Unit,
    onEscanear: (auditoriaId: Long) -> Unit,
    onProbarModelo: () -> Unit,
    viewModel: InicioViewModel = viewModel(factory = InicioViewModel.Factory),
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().background(Colores.Fondo)) {
        Encabezado(onProbarModelo)
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Lo primero que se ve: escanear el QR del punto sin pasar antes por la pantalla de la auditoría.
            item { BotonEscanear(enCurso = estado.enCurso != null, onClick = { viewModel.abrirOCrear(onEscanear) }) }
            val enCurso = estado.enCurso
            if (enCurso != null) {
                item { Seccion("En curso") }
                item { TarjetaEnCurso(enCurso, onClick = { onAbrirAuditoria(enCurso.id) }) }
            }
            if (estado.cerradas.isNotEmpty()) {
                item { Seccion("Cerradas", Modifier.padding(top = 8.dp)) }
                items(estado.cerradas, key = { it.id }) { TarjetaCerrada(it) }
            }
            if (enCurso == null && estado.cerradas.isEmpty()) {
                item { Text("No hay auditorías. Escanea un QR o empieza una con el botón de abajo.", color = Colores.TextoSecundario) }
            }
        }
        Column(Modifier.background(Color.White).navigationBarsPadding().padding(20.dp)) {
            OutlinedButton(
                onClick = { viewModel.abrirOCrear(onAbrirAuditoria) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text(if (estado.enCurso == null) "Nueva auditoría" else "Continuar auditoría", fontSize = 16.sp)
            }
        }
    }
}

/** El botón grande de arriba. Si no hay auditoría en curso, abrirOCrear crea una y el punto escaneado se suma a ella. */
@Composable
private fun BotonEscanear(enCurso: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Escanear QR", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(
                if (enCurso) "El punto se suma a la auditoría en curso" else "Empieza una auditoría con este punto",
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
private fun Encabezado(onProbarModelo: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Color.White).statusBarsPadding().padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("SeguVer", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text("Auditoría contra incendios · sin conexión", fontSize = 14.sp, color = Colores.TextoSecundario)
        }
        // La pantalla de prueba queda como herramienta para revisar el modelo y los umbrales.
        TextButton(onClick = onProbarModelo) { Text("Probar modelo") }
    }
}

@Composable
private fun TarjetaEnCurso(auditoria: Auditoria, onClick: () -> Unit) {
    Tarjeta(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Auditoría ${fecha(auditoria.inicio)}", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Etiqueta("EN CURSO", Color(0xFFDBEAFE), Color(0xFF1E3A8A))
        }
        Text("Desde las ${hora(auditoria.inicio)} · ${auditoria.puntos.size} puntos revisados", fontSize = 14.sp, color = Colores.TextoSecundario)
    }
}

@Composable
private fun TarjetaCerrada(auditoria: Auditoria) {
    val conformes = auditoria.cuantos(ResultadoInspeccion.CONFORME)
    Tarjeta(Modifier.fillMaxWidth()) {
        Text("Auditoría ${fecha(auditoria.inicio)}", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Text(
            "${auditoria.puntos.size} puntos · $conformes conformes · ${auditoria.puntos.size - conformes} con hallazgos",
            fontSize = 13.sp,
            color = Colores.TextoSecundario,
        )
    }
}
