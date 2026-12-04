package com.example.seguver.procesamiento

import kotlin.math.abs

/** Dónde está el auditor respecto del lugar donde empezó la inspección del punto, según el PDR. */
enum class Alejamiento { EN_EL_PUNTO, LEJOS, OTRO_PISO }

/**
 * distanciaM: metros caminados en línea recta desde el inicio (pasos × largo de paso, en la dirección de la brújula).
 * cambioAlturaM: metros que subió (+) o bajó (−) según el barómetro.
 * El piso se revisa primero: subir una escalera recorre pocos metros en planta, pero ya es otro punto seguro.
 * Solo sirve para avisar: el PDR acumula error con cada paso, así que nunca bloquea la inspección.
 */
fun alejamiento(distanciaM: Float, cambioAlturaM: Float): Alejamiento = when {
    abs(cambioAlturaM) > Umbrales.PDR_ALTURA_MAX -> Alejamiento.OTRO_PISO
    distanciaM > Umbrales.PDR_DISTANCIA_MAX -> Alejamiento.LEJOS
    else -> Alejamiento.EN_EL_PUNTO
}
