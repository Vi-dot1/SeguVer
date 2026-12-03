package com.example.seguver.ui.inspeccion

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.seguver.conciliacion.Hallazgo
import com.example.seguver.datos.CapturaGuardada
import com.example.seguver.ui.BarraSuperior
import com.example.seguver.ui.Colores
import com.example.seguver.ui.Etiqueta
import com.example.seguver.ui.Seccion
import com.example.seguver.ui.Tarjeta
import com.example.seguver.ui.camara.CapaDetecciones
import com.example.seguver.ui.color
import com.example.seguver.ui.colores
import com.example.seguver.ui.nombre
import com.example.seguver.ui.texto

/** El resultado del punto antes de guardarlo: cada hallazgo con su norma y evidencia, y los equipos que pasaron. */
@Composable
fun ResultadoPuntoPantalla(estado: EstadoInspeccion, onTomarOtra: () -> Unit, onGuardar: () -> Unit) {
    val conciliacion = estado.conciliacion ?: return
    val conHallazgos = estado.filas.filter { it.hallazgos.isNotEmpty() }
    val verificados = estado.filas.filter { it.hallazgos.isEmpty() }
    Scaffold(
        topBar = {
            BarraSuperior("${estado.punto.codigo} · ${estado.punto.nombre}", "${estado.capturas.size} fotos", onTomarOtra)
        },
        bottomBar = { Botones(onTomarOtra, onGuardar, estado.guardando, estado.errorGuardado) },
        containerColor = Colores.Fondo,
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = padding.calculateTopPadding() + 16.dp, bottom = padding.calculateBottomPadding() + 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                val c = conciliacion.resultado.colores()
                Column(Modifier.fillMaxWidth().background(c.fondo, RoundedCornerShape(14.dp)).padding(16.dp)) {
                    Text(conciliacion.resultado.texto(), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = c.texto)
                    Text("${conciliacion.hallazgos.size} hallazgos", fontSize = 13.sp, color = c.texto)
                }
            }
            if (conHallazgos.isNotEmpty()) item { Seccion("Hallazgos", Modifier.padding(top = 4.dp)) }
            for (fila in conHallazgos) {
                items(fila.hallazgos) { h ->
                    val captura = estado.capturas.find { it.id == h.capturaId }
                    TarjetaHallazgo(h, fila, captura, captura?.let { estado.miniaturas[it.id] })
                }
            }
            if (verificados.isNotEmpty()) item { Seccion("Equipos verificados", Modifier.padding(top = 4.dp)) }
            items(verificados) { fila ->
                val captura = estado.capturas.find { it.id == fila.capturaId }
                Tarjeta(Modifier.fillMaxWidth()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (captura != null) Miniatura(captura, estado.miniaturas[captura.id])
                        Column {
                            Text("${fila.equipo.categoria.nombre()} · ${fila.detectados} de ${fila.equipo.cantidad}", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text("Sin hallazgos", fontSize = 13.sp, color = Color(0xFF0B5D2E))
                            if (captura != null) Text("Foto ${captura.id} de ${estado.capturas.size}", fontSize = 12.sp, color = Colores.TextoSecundario)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TarjetaHallazgo(h: Hallazgo, fila: FilaEquipo, captura: CapturaGuardada?, miniatura: Bitmap?) {
    Tarjeta(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(h.regla.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Etiqueta(h.regla.criticidad.name, h.regla.criticidad.color(), Color.White)
        }
        Text(h.regla.descripcion, fontSize = 14.sp)
        Text("Norma: ${h.regla.norma} · Esperado ${fila.equipo.cantidad}, detectado ${fila.detectados}", fontSize = 13.sp, color = Colores.TextoSecundario)
        if (captura == null) {
            Text("Sin foto de evidencia: no se puede fotografiar algo que no está.", fontSize = 12.sp, color = Colores.TextoSecundario)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Miniatura(captura, miniatura)
                Text("Evidencia: foto ${captura.id}", fontSize = 12.sp, color = Colores.TextoSecundario)
            }
        }
    }
}

/** La foto achicada con los recuadros sin etiquetas: a este tamaño el texto no se leería. */
@Composable
private fun Miniatura(captura: CapturaGuardada, bitmap: Bitmap?) {
    Box(Modifier.size(84.dp).clip(RoundedCornerShape(10.dp)).background(Colores.SinImagen)) {
        if (bitmap == null) return@Box
        Image(bitmap.asImageBitmap(), contentDescription = "Foto ${captura.id}", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        CapaDetecciones(captura.ancho, captura.alto, captura.elementos, Modifier.fillMaxSize(), conEtiquetas = false)
    }
}

@Composable
private fun Botones(onTomarOtra: () -> Unit, onGuardar: () -> Unit, guardando: Boolean, error: String?) {
    Column(Modifier.background(Color.White).navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 14.dp)) {
        if (error != null) {
            Text(error, fontSize = 13.sp, color = Color(0xFF9B1C12), modifier = Modifier.padding(bottom = 10.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onTomarOtra, modifier = Modifier.weight(1f).heightIn(min = 52.dp), shape = RoundedCornerShape(14.dp)) {
                Text("Tomar otra foto", fontSize = 15.sp, color = Colores.Texto)
            }
            Button(onClick = onGuardar, enabled = !guardando, modifier = Modifier.weight(1f).heightIn(min = 52.dp), shape = RoundedCornerShape(14.dp)) {
                Text(if (guardando) "Guardando…" else "Guardar punto", fontSize = 15.sp)
            }
        }
    }
}
