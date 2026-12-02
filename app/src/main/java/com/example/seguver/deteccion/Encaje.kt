package com.example.seguver.deteccion

import kotlin.math.roundToInt

/**
 * Cómo se encaja la foto en el cuadrado de entrada del modelo (lado x lado). Tiene que ser igual que en el entrenamiento:
 * - estirado: se deforma hasta llenar el cuadrado (Roboflow "Stretch"). Así se entrenó FireDetectorV1.
 * - con barras: se achica sin deformar y lo que sobra se rellena (Roboflow "Fit", lo normal en Ultralytics).
 * Con FireDetectorV1, estirar encontró 68 de 69 equipos etiquetados de su validación; con barras, 60.
 */
data class Encaje(
    val escalaX: Double,
    val escalaY: Double,
    val anchoEscalado: Int,
    val altoEscalado: Int,
    val dx: Int,
    val dy: Int,
) {

    /** Pasa una coordenada x de la entrada (lado x lado) a la foto original. */
    fun xAFoto(x: Double): Double = (x - dx) / escalaX

    /** Pasa una coordenada y de la entrada (lado x lado) a la foto original. */
    fun yAFoto(y: Double): Double = (y - dy) / escalaY

    companion object {
        fun estirado(ancho: Int, alto: Int, lado: Int): Encaje =
            Encaje(lado.toDouble() / ancho, lado.toDouble() / alto, lado, lado, 0, 0)

        fun conBarras(ancho: Int, alto: Int, lado: Int): Encaje {
            val escala = lado.toDouble() / maxOf(ancho, alto)
            val anchoEscalado = (ancho * escala).roundToInt()
            val altoEscalado = (alto * escala).roundToInt()
            // La foto queda centrada: la mitad del sobrante a cada lado.
            return Encaje(escala, escala, anchoEscalado, altoEscalado, (lado - anchoEscalado) / 2, (lado - altoEscalado) / 2)
        }
    }
}
