package com.example.seguver.ui

import com.example.seguver.conciliacion.EquipoEsperado
import com.example.seguver.datos.Categoria
import com.example.seguver.datos.ResultadoInspeccion
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun Categoria.nombre(): String = when (this) {
    Categoria.EXTINTOR -> "Extintor"
    Categoria.BIE -> "Gabinete BIE"
    Categoria.ALARMA -> "Pulsador"
    Categoria.LUZ_EMERGENCIA -> "Luz de emergencia"
    Categoria.SALIDA -> "Salida"
}

private fun Categoria.singular(): String = when (this) {
    Categoria.EXTINTOR -> "extintor"
    Categoria.BIE -> "gabinete BIE"
    Categoria.ALARMA -> "pulsador"
    Categoria.LUZ_EMERGENCIA -> "luz de emergencia"
    Categoria.SALIDA -> "salida"
}

private fun Categoria.plural(): String = when (this) {
    Categoria.EXTINTOR -> "extintores"
    Categoria.BIE -> "gabinetes BIE"
    Categoria.ALARMA -> "pulsadores"
    Categoria.LUZ_EMERGENCIA -> "luces de emergencia"
    Categoria.SALIDA -> "salidas"
}

/** Ejemplos: "1 extintor · con letrero", "2 pulsadores". */
fun EquipoEsperado.texto(): String {
    val nombre = if (cantidad == 1) categoria.singular() else categoria.plural()
    return "$cantidad $nombre" + if (requiereSenalizacion) " · con letrero" else ""
}

fun ResultadoInspeccion.texto(): String = name.replace('_', ' ')

private val ES = Locale.forLanguageTag("es")

fun fecha(ms: Long): String = SimpleDateFormat("dd/MM/yyyy", ES).format(Date(ms))

fun hora(ms: Long): String = SimpleDateFormat("HH:mm", ES).format(Date(ms))
