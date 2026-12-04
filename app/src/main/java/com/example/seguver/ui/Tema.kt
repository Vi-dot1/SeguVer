package com.example.seguver.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.seguver.datos.Criticidad
import com.example.seguver.datos.ResultadoInspeccion

/** Colores del diseño de pantallas (Pantallas SeguVer). */
object Colores {
    val Fondo = Color(0xFFF5F6F8)
    val Azul = Color(0xFF1D4ED8)
    val Borde = Color(0xFFE5E7EB)
    val Texto = Color(0xFF111827)
    val TextoSecundario = Color(0xFF4B5563)
    val Oscuro = Color(0xFF0B0F14)
    val SinImagen = Color(0xFF374151)
}

/** fondo y texto para etiquetas y bandas; fuerte para el punto de color y los íconos. */
data class ColoresEstado(val fondo: Color, val texto: Color, val fuerte: Color)

fun ResultadoInspeccion.colores(): ColoresEstado = when (this) {
    ResultadoInspeccion.CONFORME -> ColoresEstado(Color(0xFFE3F4EA), Color(0xFF0B5D2E), Color(0xFF138A47))
    ResultadoInspeccion.PARCIAL -> ColoresEstado(Color(0xFFFFF1D6), Color(0xFF7A4B00), Color(0xFFD99A00))
    ResultadoInspeccion.NO_CONFORME -> ColoresEstado(Color(0xFFFDE7E5), Color(0xFF9B1C12), Color(0xFFB42318))
}

fun Criticidad.color(): Color = when (this) {
    Criticidad.CRITICA, Criticidad.ALTA -> Color(0xFFB42318)
    Criticidad.MEDIA -> Color(0xFFB45309)
    Criticidad.BAJA -> Color(0xFF4B5563)
}

/**
 * Siempre en claro: los colores de estado se eligieron para leerse sobre fondo claro, también al sol.
 * Las pantallas de cámara usan su propio fondo oscuro.
 */
@Composable
fun SeguVerTema(contenido: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Colores.Azul,
            background = Colores.Fondo,
            surface = Color.White,
            onSurface = Colores.Texto,
            onBackground = Colores.Texto,
        ),
        content = contenido,
    )
}
