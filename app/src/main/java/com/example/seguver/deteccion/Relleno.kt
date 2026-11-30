package com.example.seguver.deteccion

import kotlin.math.roundToInt

/**
 * Cómo encajar la foto en el cuadrado de entrada del modelo sin deformarla: se achica hasta que su
 * lado mayor mide `lado` y lo que sobra se rellena con barras, como en el entrenamiento de Ultralytics.
 * Estirar la foto en vez de rellenar hacía perder detecciones (manguera de lejos: 0.10 estirada, 0.77 con barras).
 */
data class Relleno(val escala: Double, val anchoEscalado: Int, val altoEscalado: Int, val dx: Int, val dy: Int) {

    /** Pasa una coordenada x de la entrada (lado x lado) a la foto original. */
    fun xAFoto(x: Double): Double = (x - dx) / escala

    /** Pasa una coordenada y de la entrada (lado x lado) a la foto original. */
    fun yAFoto(y: Double): Double = (y - dy) / escala

    companion object {
        fun para(ancho: Int, alto: Int, lado: Int): Relleno {
            val escala = lado.toDouble() / maxOf(ancho, alto)
            val anchoEscalado = (ancho * escala).roundToInt()
            val altoEscalado = (alto * escala).roundToInt()
            // La foto queda centrada: la mitad del sobrante a cada lado.
            return Relleno(escala, anchoEscalado, altoEscalado, (lado - anchoEscalado) / 2, (lado - altoEscalado) / 2)
        }
    }
}
