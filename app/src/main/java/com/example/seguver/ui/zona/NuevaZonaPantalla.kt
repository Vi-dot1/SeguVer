package com.example.seguver.ui.zona

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.seguver.datos.Categoria
import com.example.seguver.ui.BarraSuperior
import com.example.seguver.ui.Colores
import com.example.seguver.ui.Seccion
import com.example.seguver.ui.Tarjeta
import com.example.seguver.ui.nombre
import com.example.seguver.ui.texto
import java.io.File

/** Crea un punto de control nuevo (lo que debe haber en él) y genera el QR para pegarlo en la pared. */
@Composable
fun NuevaZonaPantalla(
    onVolver: () -> Unit,
    onInspeccionar: (codigo: String) -> Unit,
    viewModel: NuevaZonaViewModel = viewModel(factory = NuevaZonaViewModel.Factory),
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val punto = estado.punto
    Scaffold(
        topBar = { BarraSuperior("Nueva zona", if (punto == null) "Qué equipos debe haber en el punto" else "QR listo para imprimir", onVolver) },
        containerColor = Colores.Fondo,
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val qr = estado.qr
            val archivo = estado.archivo
            if (punto != null && qr != null && archivo != null) {
                val context = LocalContext.current
                Image(qr.asImageBitmap(), contentDescription = "QR de ${punto.codigo}", modifier = Modifier.fillMaxWidth())
                Text(punto.equipos.joinToString(" · ") { it.texto() }, color = Colores.TextoSecundario, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Button(onClick = { onInspeccionar(punto.codigo) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(14.dp)) {
                    Text("Inspeccionar este punto ahora", fontSize = 16.sp)
                }
                OutlinedButton(onClick = { compartirQr(context, archivo) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(14.dp)) {
                    Text("Compartir o imprimir el QR")
                }
                TextButton(onClick = onVolver, modifier = Modifier.fillMaxWidth()) { Text("Volver a los puntos") }
            } else {
                Formulario(estado, viewModel)
            }
        }
    }
}

@Composable
private fun Formulario(estado: EstadoZona, viewModel: NuevaZonaViewModel) {
    OutlinedTextField(
        estado.codigo, viewModel::cambiarCodigo, Modifier.fillMaxWidth(),
        label = { Text("Código (ej. PB-03)") }, singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
    )
    OutlinedTextField(estado.nombre, viewModel::cambiarNombre, Modifier.fillMaxWidth(), label = { Text("Nombre de la zona") }, singleLine = true)
    OutlinedTextField(estado.ubicacion, viewModel::cambiarUbicacion, Modifier.fillMaxWidth(), label = { Text("Ubicación o edificio (opcional)") }, singleLine = true)
    Seccion("Equipos que debe haber")
    Tarjeta(Modifier.fillMaxWidth()) {
        for (categoria in Categoria.entries) {
            FilaCategoria(
                categoria,
                cantidad = estado.cantidades[categoria] ?: 0,
                conLetrero = if (categoria in CATEGORIAS_CON_LETRERO) categoria in estado.conLetrero else null,
                onCambiar = { viewModel.cambiarCantidad(categoria, it) },
                onLetrero = { viewModel.alternarLetrero(categoria) },
            )
        }
    }
    estado.error?.let { Text(it, color = Color(0xFFB42318), fontSize = 14.sp) }
    Button(
        onClick = viewModel::guardar, enabled = !estado.guardando,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(14.dp),
    ) { Text(if (estado.guardando) "Guardando…" else "Guardar y generar QR", fontSize = 16.sp) }
    Text("Si el código ya existe, la zona se actualiza con estos datos.", fontSize = 13.sp, color = Colores.TextoSecundario)
}

/** conLetrero: null en las categorías sin regla de señalización (no se muestra la casilla). */
@Composable
private fun FilaCategoria(categoria: Categoria, cantidad: Int, conLetrero: Boolean?, onCambiar: (Int) -> Unit, onLetrero: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(categoria.nombre(), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            if (conLetrero != null && cantidad > 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(conLetrero, onCheckedChange = { onLetrero() })
                    Text("debe tener letrero", fontSize = 13.sp, color = Colores.TextoSecundario)
                }
            }
        }
        TextButton(onClick = { onCambiar(-1) }, enabled = cantidad > 0) { Text("−", fontSize = 22.sp) }
        Text("$cantidad", Modifier.width(28.dp), fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        TextButton(onClick = { onCambiar(1) }) { Text("+", fontSize = 22.sp) }
    }
}

/** Abre el menú de compartir de Android con el PNG del QR (imprimir, guardar en la galería, enviar). */
private fun compartirQr(context: Context, archivo: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.archivos", archivo)
    val compartir = Intent(Intent.ACTION_SEND).setType("image/png")
        .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(compartir, "Compartir QR"))
}
