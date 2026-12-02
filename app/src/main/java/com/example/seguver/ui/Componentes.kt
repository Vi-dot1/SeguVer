package com.example.seguver.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Barra superior con flecha de volver, título y una línea de detalle. oscura: para las pantallas de cámara. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BarraSuperior(titulo: String, detalle: String?, onVolver: () -> Unit, oscura: Boolean = false) {
    val texto = if (oscura) Color.White else Colores.Texto
    TopAppBar(
        title = {
            Column {
                Text(titulo, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = texto)
                if (detalle != null) {
                    Text(detalle, fontSize = 13.sp, color = if (oscura) Color(0xFF9CA3AF) else Colores.TextoSecundario)
                }
            }
        },
        navigationIcon = {
            IconButton(onClick = onVolver) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = texto)
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = if (oscura) Colores.Oscuro else Color.White),
    )
}

/** Tarjeta blanca con borde. Con onClick se puede tocar. */
@Composable
fun Tarjeta(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, contenido: @Composable ColumnScope.() -> Unit) {
    val forma = RoundedCornerShape(14.dp)
    val colores = CardDefaults.cardColors(containerColor = Color.White)
    val borde = BorderStroke(1.dp, Colores.Borde)
    val relleno: @Composable ColumnScope.() -> Unit = {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = contenido)
    }
    if (onClick == null) {
        Card(modifier, shape = forma, colors = colores, border = borde, content = relleno)
    } else {
        Card(onClick, modifier, shape = forma, colors = colores, border = borde, content = relleno)
    }
}

/** Título de sección en mayúsculas ("EN CURSO", "HALLAZGOS"). */
@Composable
fun Seccion(titulo: String, modifier: Modifier = Modifier) {
    Text(
        titulo.uppercase(),
        modifier = modifier,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
        color = Colores.TextoSecundario,
    )
}

/** Etiqueta con fondo redondeado: el resultado ("NO CONFORME") o la criticidad ("ALTA"). Siempre con texto, nunca solo color. */
@Composable
fun Etiqueta(texto: String, fondo: Color, color: Color) {
    Text(
        texto,
        modifier = Modifier.background(fondo, RoundedCornerShape(999.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = color,
    )
}
