package com.example.seguver.procesamiento

import com.example.seguver.deteccion.MedidaColor

object LuzPiloto {
    fun estaEncendida(medida: MedidaColor): Boolean =
        medida.fraccionEnRango >= Umbrales.PILOTO_FRACCION_MIN
}
